package com.segwanbiseo.server.domain.exchange.collector.kcs;

import com.segwanbiseo.server.domain.exchange.collector.FetchedRate;
import com.segwanbiseo.server.domain.exchange.collector.RateFetchException;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/**
 * 관세청 관세환율 XML 응답 해석.
 * 항목: cntySgn(국가), mtryUtNm(화폐단위명), fxrt(환율, 원), currSgn(통화), aplyBgnDt(적용개시일 yyyyMMdd), imexTp(1 수출, 2 수입)
 */
@Slf4j
final class KcsResponseParser {

    static final String IMPORT = "2";
    private static final String SUCCESS = "00";
    private static final String KRW = "KRW";
    private static final int RATE_SCALE = 8;
    private static final DateTimeFormatter DATE = DateTimeFormatter.BASIC_ISO_DATE;
    private static final Pattern CURRENCY = Pattern.compile("^[A-Z]{3}$");
    // 화폐단위명에 붙은 단위 (예: "Japanese Yen(100)", "100 Yen") -> 그 단위당 환율이므로 나눈다
    private static final Pattern UNIT_IN_PARENS = Pattern.compile("\\(\\s*(\\d+)\\s*\\)");
    private static final Pattern UNIT_PREFIX = Pattern.compile("^\\s*(\\d+)\\s+\\D");
    // 공공데이터포털 게이트웨이 오류 중 다시 시도할 만한 것 (일시적 서비스 오류)
    private static final Set<String> RETRYABLE_GATEWAY_CODES = Set.of("01", "04", "05");

    private KcsResponseParser() {
    }

    static List<FetchedRate> parse(byte[] body) {
        Document doc = read(body);
        String xml = new String(body, StandardCharsets.UTF_8);
        checkGatewayError(doc);
        String resultCode = text(doc.getDocumentElement(), "resultCode");
        if (resultCode == null) {
            throw new RateFetchException("관세청 응답 형식이 아닙니다: " + abbreviate(xml), false);
        }
        if (!SUCCESS.equals(resultCode)) {
            throw new RateFetchException(
                "관세청 오류 " + resultCode + ": " + text(doc.getDocumentElement(), "resultMsg"), false);
        }

        // 목록 요소 이름에 의존하지 않도록 통화부호를 가진 요소를 한 건으로 본다
        NodeList currencies = doc.getElementsByTagName("currSgn");
        List<FetchedRate> rates = new ArrayList<>();
        for (int i = 0; i < currencies.getLength(); i++) {
            Element item = (Element) currencies.item(i).getParentNode();
            toRate(item).ifPresent(rates::add);
        }
        return rates;
    }

    private static Optional<FetchedRate> toRate(Element item) {
        String currency = trim(text(item, "currSgn"));
        String imexTp = trim(text(item, "imexTp"));
        if (imexTp != null && !IMPORT.equals(imexTp)) {
            return Optional.empty();
        }
        if (currency == null || !CURRENCY.matcher(currency).matches() || KRW.equals(currency)) {
            log.warn("관세청 환율 항목을 건너뜀: 통화부호 {}", currency);
            return Optional.empty();
        }
        try {
            BigDecimal quoted = new BigDecimal(trim(text(item, "fxrt")).replace(",", ""));
            if (quoted.signum() <= 0) {
                log.warn("관세청 환율 항목을 건너뜀: {} 환율 {}", currency, quoted);
                return Optional.empty();
            }
            int unit = unitOf(text(item, "mtryUtNm"));
            BigDecimal rate = quoted.divide(BigDecimal.valueOf(unit), RATE_SCALE, RoundingMode.HALF_EVEN)
                .stripTrailingZeros();
            LocalDate validFrom = LocalDate.parse(trim(text(item, "aplyBgnDt")), DATE);
            // 관세청 과세환율은 주 단위 (일요일 ~ 토요일)
            return Optional.of(new FetchedRate(currency, KRW, rate, validFrom, validFrom.plusDays(6)));
        } catch (NullPointerException | NumberFormatException | DateTimeParseException e) {
            log.warn("관세청 환율 항목을 건너뜀: {} 값 형식 오류 ({})", currency, e.getMessage());
            return Optional.empty();
        }
    }

    static int unitOf(String unitName) {
        if (unitName == null) {
            return 1;
        }
        Matcher parens = UNIT_IN_PARENS.matcher(unitName);
        if (parens.find()) {
            return Integer.parseInt(parens.group(1));
        }
        Matcher prefix = UNIT_PREFIX.matcher(unitName);
        return prefix.find() ? Integer.parseInt(prefix.group(1)) : 1;
    }

    /**
     * 인증 키 오류·호출 한도 초과 등은 관세청이 아니라 공공데이터포털이 OpenAPI_ServiceResponse 로 응답한다
     */
    private static void checkGatewayError(Document doc) {
        String reasonCode = text(doc.getDocumentElement(), "returnReasonCode");
        if (reasonCode == null) {
            return;
        }
        String reason = text(doc.getDocumentElement(), "returnAuthMsg");
        throw new RateFetchException("공공데이터포털 오류 " + reasonCode + ": " + reason,
            RETRYABLE_GATEWAY_CODES.contains(reasonCode));
    }

    private static Document read(byte[] body) {
        if (body == null || body.length == 0) {
            throw new RateFetchException("관세청 응답이 비어 있습니다.", true);
        }
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            // 외부 엔티티를 읽지 않도록 막는다 (XXE)
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(null);
            return builder.parse(new InputSource(new ByteArrayInputStream(body)));
        } catch (Exception e) {
            throw new RateFetchException(
                "관세청 응답을 XML 로 읽을 수 없습니다: " + abbreviate(new String(body, StandardCharsets.UTF_8)), false, e);
        }
    }

    private static String text(Element parent, String tag) {
        NodeList nodes = parent.getElementsByTagName(tag);
        if (nodes.getLength() == 0) {
            return null;
        }
        Node node = nodes.item(0);
        return node.getTextContent();
    }

    private static String trim(String value) {
        return value == null ? null : value.strip();
    }

    private static String abbreviate(String text) {
        String flat = text.replaceAll("\\s+", " ");
        return flat.length() <= 200 ? flat : flat.substring(0, 200) + "...";
    }
}
