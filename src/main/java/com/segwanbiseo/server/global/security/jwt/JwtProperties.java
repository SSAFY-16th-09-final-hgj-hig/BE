package com.segwanbiseo.server.global.security.jwt;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties (
    @NotBlank String secret,  // Base64 인코딩된 HMAC 키 (yaml에 직접 쓰지 않고, 환경변수로만 주입하기)
    @NotNull Duration accessTokenExpiration,  // 예시) 30m
    @NotNull Duration refreshTokenExpiration  // 예시) 14d
) {
}
