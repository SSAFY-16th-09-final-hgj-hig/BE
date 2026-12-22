package com.segwanbiseo.server.domain.auth.oauth.kakao;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "auth.kakao")
public record KakaoProperties(
    String clientId,  // REST API 키
    String clientSecret,
    String redirectUri,  // 카카오에 등록한 콜백 주소 (완전히 동일해야 함)
    @NotBlank String frontendUrl,  // 로그인 후 이동할 FE 주소 (오픈 리다이렉트 방지)
    @DefaultValue("https://kauth.kakao.com") String authBaseUrl,  // 로그인 화면, 토큰 교환
    @DefaultValue("https://kapi.kakao.com") String apiBaseUrl,  // 사용자 정보 조회
    @DefaultValue("3s") Duration connectTimeout,
    @DefaultValue("5s") Duration readTimeout
) {

    public boolean isConfigured() {  // 키가 없으면 카카오 로그인만 끄고 서버는 정상 실행
        return hasText(clientId) && hasText(clientSecret) && hasText(redirectUri);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    @Override
    public String toString() {  // 로그에 API 키가 찍히는 것 방지
        return "KakaoProperties[configured=" + isConfigured() + "]";
    }

}
