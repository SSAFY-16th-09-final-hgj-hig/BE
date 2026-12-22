package com.segwanbiseo.server.domain.exchange.collector.kcs;

import com.segwanbiseo.server.domain.exchange.collector.ExchangeRateProvider;
import com.segwanbiseo.server.domain.exchange.collector.FetchedRate;
import com.segwanbiseo.server.domain.exchange.collector.RateFetchException;
import com.segwanbiseo.server.domain.exchange.entity.RateSource;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 관세청 주간 과세환율 (수입) 수집기. 기준일을 넣으면 그 날이 속한 주의 환율을 돌려준다.
 */
@Component
public class KcsExchangeRateProvider implements ExchangeRateProvider {

    private static final DateTimeFormatter DATE = DateTimeFormatter.BASIC_ISO_DATE;

    private final KcsProperties properties;
    private final RestClient restClient;

    @Autowired
    public KcsExchangeRateProvider(KcsProperties properties) {
        this(properties, RestClient.builder().requestFactory(requestFactory(properties)).build());
    }

    // 테스트에서 고정 응답 서버를 붙이기 위한 생성자
    KcsExchangeRateProvider(KcsProperties properties, RestClient restClient) {
        this.properties = properties;
        this.restClient = restClient;
    }

    private static JdkClientHttpRequestFactory requestFactory(KcsProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(properties.readTimeout());
        return factory;
    }

    @Override
    public RateSource source() {
        return RateSource.KCS;
    }

    @Override
    public boolean isEnabled() {
        return properties.hasServiceKey();
    }

    @Override
    public int periodDays() {
        return 7;
    }

    @Override
    public List<FetchedRate> fetch(LocalDate date) {
        byte[] body;
        try {
            // 문자열로 받으면 charset 이 없는 XML 응답을 ISO-8859-1 로 읽어 한글이 깨지므로, 바이트로 받아 XML 선언의 인코딩을 따른다
            body = restClient.get().uri(requestUri(date)).retrieve().body(byte[].class);
        } catch (ResourceAccessException e) {
            throw new RateFetchException("관세청 API 에 연결할 수 없습니다: " + e.getMessage(), true, e);
        } catch (RestClientResponseException e) {
            HttpStatusCode status = e.getStatusCode();
            boolean retryable = status.is5xxServerError() || status.value() == 429;
            throw new RateFetchException("관세청 API 응답 오류 " + status.value(), retryable, e);
        }
        return KcsResponseParser.parse(body);
    }

    /**
     * 인증키에 +, /, = 가 들어 있어 값 전체를 인코딩해야 한다 (encode 후 expand)
     */
    URI requestUri(LocalDate date) {
        return UriComponentsBuilder.fromUriString(properties.baseUrl())
            .queryParam("serviceKey", "{serviceKey}")
            .queryParam("aplyBgnDt", "{date}")
            .queryParam("weekFxrtTpcd", KcsResponseParser.IMPORT)
            .encode()
            .buildAndExpand(properties.serviceKey(), date.format(DATE))
            .toUri();
    }
}
