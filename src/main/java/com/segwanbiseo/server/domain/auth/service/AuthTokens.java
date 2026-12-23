package com.segwanbiseo.server.domain.auth.service;

public record AuthTokens(String accessToken, String refreshToken) {

    @Override
    public String toString() {  // 로그에 토큰이 찍히는 것 방지
        return "AuthTokens[masked]";
    }

}
