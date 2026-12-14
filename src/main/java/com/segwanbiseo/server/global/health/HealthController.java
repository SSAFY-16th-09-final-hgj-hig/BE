package com.segwanbiseo.server.global.health;

import com.segwanbiseo.server.global.common.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "헬스 체크 API", description = "서버 상태 확인 관련 API")
@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    @Operation(summary = "서버 상태 확인 API")
    @SecurityRequirements
    @GetMapping
    public ApiResponse<HealthResponse> health() {
        return ApiResponse.success(HealthResponse.up());
    }
}
