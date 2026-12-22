package com.segwanbiseo.server.domain.auth.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

public record TokenResponse(
    @Schema(description = "Access Token (Authorization 헤더에 Bearer로 전달)")
    String accessToken,

    @Schema(description = "토큰 타입", example = "Bearer")
    String tokenType
) {

    public static TokenResponse bearer(String accessToken) {
        return new TokenResponse(accessToken, "Bearer");
    }

    @Override
    public String toString() {
        return "TokenResponse[tokenType=" + tokenType + "]";
    }

}
