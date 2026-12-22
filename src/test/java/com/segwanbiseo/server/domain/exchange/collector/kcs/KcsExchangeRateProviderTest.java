package com.segwanbiseo.server.domain.exchange.collector.kcs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.segwanbiseo.server.domain.exchange.collector.FetchedRate;
import com.segwanbiseo.server.domain.exchange.collector.RateFetchException;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class KcsExchangeRateProviderTest {

    private static final String BASE_URL = "https://kcs.test/getRetrieveTrifFxrtInfo";
    // 공공데이터포털 Decoding 키처럼 +, /, = 가 섞인 값
    private static final String SERVICE_KEY = "ab+c/d==";

    private MockRestServiceServer server;
    private KcsExchangeRateProvider provider;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        KcsProperties properties = new KcsProperties(SERVICE_KEY, BASE_URL, Duration.ofSeconds(1),
            Duration.ofSeconds(1));
        provider = new KcsExchangeRateProvider(properties, builder.build());
    }

    private static String item(String country, String unitName, String rate, String currency, String imexTp) {
        return """
            <item><cntySgn>%s</cntySgn><mtryUtNm>%s</mtryUtNm><fxrt>%s</fxrt><currSgn>%s</currSgn>
            <aplyBgnDt>20261227</aplyBgnDt><imexTp>%s</imexTp></item>
            """.formatted(country, unitName, rate, currency, imexTp);
    }

    private static String success(String... items) {
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <response><header><resultCode>00</resultCode><resultMsg>정상서비스</resultMsg></header>
            <body><items>%s</items></body></response>
            """.formatted(String.join("", items));
    }

    private void respond(String xml) {
        server.expect(requestTo(Matchers.startsWith(BASE_URL)))
            .andRespond(withSuccess(xml, MediaType.APPLICATION_XML));
    }

    @Test
    void 기준일과_수입_구분과_인코딩한_인증키로_요청한다() {
        server.expect(method(HttpMethod.GET))
            .andExpect(requestTo(Matchers.startsWith(BASE_URL)))
            .andExpect(queryParam("serviceKey", "ab%2Bc%2Fd%3D%3D"))
            .andExpect(queryParam("aplyBgnDt", "20261229"))
            .andExpect(queryParam("weekFxrtTpcd", "2"))
            .andRespond(withSuccess(success(item("US", "US Dollar", "1450.5", "USD", "2")),
                MediaType.APPLICATION_XML));

        provider.fetch(LocalDate.of(2026, 12, 29));

        server.verify();
    }

    private void respondWithFile(String name) throws IOException {
        byte[] body = new ClassPathResource("exchange/" + name).getContentAsByteArray();
        // 실제 응답처럼 charset 없는 application/xml
        server.expect(requestTo(Matchers.startsWith(BASE_URL)))
            .andRespond(withSuccess(body, MediaType.APPLICATION_XML));
    }

    @Test
    void 실제_관세청_응답을_1단위당_원화_환율로_읽는다() throws IOException {
        // 2026-12-22 에 받은 실제 응답 (58개 통화, 원화 포함)
        respondWithFile("kcs-import-20261222.xml");

        List<FetchedRate> rates = provider.fetch(LocalDate.of(2026, 12, 22));

        assertThat(rates).hasSize(57)
            .allSatisfy(rate -> {
                assertThat(rate.quoteCurrency()).isEqualTo("KRW");
                assertThat(rate.validFrom()).isEqualTo(LocalDate.of(2026, 12, 20));
                assertThat(rate.validTo()).isEqualTo(LocalDate.of(2026, 12, 26));
            })
            .extracting(FetchedRate::baseCurrency).doesNotContain("KRW").contains("USD", "JPY", "EUR", "CNY");
        assertThat(rateOf(rates, "USD")).isEqualByComparingTo("1337.88");
        assertThat(rateOf(rates, "JPY")).isEqualByComparingTo("8.2709");
        assertThat(rateOf(rates, "IDR")).isEqualByComparingTo("0.0727");
        assertThat(rateOf(rates, "VND")).isEqualByComparingTo("0.0513");
    }

    private static BigDecimal rateOf(List<FetchedRate> rates, String currency) {
        return rates.stream().filter(rate -> rate.baseCurrency().equals(currency)).findFirst().orElseThrow().rate();
    }

    @Test
    void 아직_고시_전인_주는_빈_목록이다() throws IOException {
        respondWithFile("kcs-import-not-yet-published.xml");

        assertThat(provider.fetch(LocalDate.of(2026, 12, 27))).isEmpty();
    }

    @Test
    void 수입_환율을_원화_기준으로_읽고_적용개시일부터_7일간_유효하다() {
        respond(success(
            item("US", "US Dollar", "1,450.5", "USD", "2"),
            item("EU", "Euro", "1580.12", "EUR", "2")));

        List<FetchedRate> rates = provider.fetch(LocalDate.of(2026, 12, 29));

        assertThat(rates).extracting(FetchedRate::baseCurrency).containsExactly("USD", "EUR");
        FetchedRate usd = rates.getFirst();
        assertThat(usd.quoteCurrency()).isEqualTo("KRW");
        assertThat(usd.rate()).isEqualByComparingTo("1450.5");
        assertThat(usd.validFrom()).isEqualTo(LocalDate.of(2026, 12, 27));
        assertThat(usd.validTo()).isEqualTo(LocalDate.of(2027, 1, 2));
    }

    @Test
    void 수출_환율과_원화와_형식이_잘못된_항목은_건너뛴다() {
        respond(success(
            item("US", "US Dollar", "1449", "USD", "1"),
            item("KR", "Won", "1", "KRW", "2"),
            item("XX", "Broken", "abc", "XXX", "2"),
            item("YY", "Zero", "0", "YYY", "2"),
            item("ZZ", "Lower", "10", "usd", "2"),
            item("US", "US Dollar", "1450.5", "USD", "2")));

        List<FetchedRate> rates = provider.fetch(LocalDate.of(2026, 12, 29));

        assertThat(rates).singleElement().satisfies(rate -> {
            assertThat(rate.baseCurrency()).isEqualTo("USD");
            assertThat(rate.rate()).isEqualByComparingTo("1450.5");
        });
    }

    @Test
    void 관세청_결과코드가_정상이_아니면_다시_시도하지_않을_오류다() {
        respond("""
            <response><header><resultCode>99</resultCode><resultMsg>조회 오류</resultMsg></header></response>
            """);

        assertThatThrownBy(() -> provider.fetch(LocalDate.of(2026, 12, 29)))
            .isInstanceOfSatisfying(RateFetchException.class, e -> {
                assertThat(e.isRetryable()).isFalse();
                assertThat(e.getMessage()).contains("99", "조회 오류");
            });
    }

    @Test
    void 인증키_오류는_다시_시도하지_않고_일시적_서비스_오류는_다시_시도한다() {
        respond(gatewayError("30", "SERVICE_KEY_IS_NOT_REGISTERED_ERROR"));
        assertThatThrownBy(() -> provider.fetch(LocalDate.of(2026, 12, 29)))
            .isInstanceOfSatisfying(RateFetchException.class, e -> {
                assertThat(e.isRetryable()).isFalse();
                assertThat(e.getMessage()).contains("SERVICE_KEY_IS_NOT_REGISTERED_ERROR");
            });

        server.reset();
        respond(gatewayError("04", "HTTP_ERROR"));
        assertThatThrownBy(() -> provider.fetch(LocalDate.of(2026, 12, 29)))
            .isInstanceOfSatisfying(RateFetchException.class, e -> assertThat(e.isRetryable()).isTrue());
    }

    private static String gatewayError(String code, String message) {
        return """
            <OpenAPI_ServiceResponse><cmmMsgHeader><errMsg>SERVICE ERROR</errMsg>
            <returnAuthMsg>%s</returnAuthMsg><returnReasonCode>%s</returnReasonCode></cmmMsgHeader>
            </OpenAPI_ServiceResponse>
            """.formatted(message, code);
    }

    @Test
    void 서버_오류는_다시_시도하고_요청_오류는_다시_시도하지_않는다() {
        server.expect(requestTo(Matchers.startsWith(BASE_URL))).andRespond(withServerError());
        assertThatThrownBy(() -> provider.fetch(LocalDate.of(2026, 12, 29)))
            .isInstanceOfSatisfying(RateFetchException.class, e -> assertThat(e.isRetryable()).isTrue());

        server.reset();
        server.expect(requestTo(Matchers.startsWith(BASE_URL))).andRespond(withStatus(HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> provider.fetch(LocalDate.of(2026, 12, 29)))
            .isInstanceOfSatisfying(RateFetchException.class, e -> assertThat(e.isRetryable()).isFalse());
    }

    @Test
    void XML이_아니거나_외부_엔티티를_쓰는_응답은_거부한다() {
        respond("<html>점검 중</html");
        assertThatThrownBy(() -> provider.fetch(LocalDate.of(2026, 12, 29)))
            .isInstanceOfSatisfying(RateFetchException.class, e -> assertThat(e.isRetryable()).isFalse());

        server.reset();
        respond("""
            <?xml version="1.0"?>
            <!DOCTYPE r [<!ENTITY x SYSTEM "file:///etc/passwd">]>
            <response><header><resultCode>00</resultCode><resultMsg>&x;</resultMsg></header></response>
            """);
        assertThatThrownBy(() -> provider.fetch(LocalDate.of(2026, 12, 29)))
            .isInstanceOf(RateFetchException.class);
    }

    @Test
    void 인증키가_없으면_수집하지_않는다() {
        KcsProperties noKey = new KcsProperties(" ", BASE_URL, Duration.ofSeconds(1), Duration.ofSeconds(1));

        assertThat(new KcsExchangeRateProvider(noKey).isEnabled()).isFalse();
        assertThat(provider.isEnabled()).isTrue();
    }

}
