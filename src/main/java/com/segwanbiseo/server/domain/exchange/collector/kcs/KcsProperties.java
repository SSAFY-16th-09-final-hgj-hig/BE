package com.segwanbiseo.server.domain.exchange.collector.kcs;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 관세청 관세환율정보 API (공공데이터포털 "관세청_관세환율정보(GW)")
 *
 * @param serviceKey 공공데이터포털 인증키 (Decoding 키). 비어 있으면 수집하지 않는다
 */
@ConfigurationProperties(prefix = "exchange.kcs")
public record KcsProperties(
    String serviceKey,
    @DefaultValue("https://apis.data.go.kr/1220000/retrieveTrifFxrtInfo/getRetrieveTrifFxrtInfo") String baseUrl,
    @DefaultValue("5s") Duration connectTimeout,
    @DefaultValue("10s") Duration readTimeout
) {

    public boolean hasServiceKey() {
        return serviceKey != null && !serviceKey.isBlank();
    }
}
