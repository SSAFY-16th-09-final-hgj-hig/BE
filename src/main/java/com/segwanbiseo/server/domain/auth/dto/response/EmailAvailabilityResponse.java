package com.segwanbiseo.server.domain.auth.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

public record EmailAvailabilityResponse (
    @Schema(description = "사용 가능 여부 (이미 가입된 이메일이면 false)", example = "true") boolean available
) {
}
