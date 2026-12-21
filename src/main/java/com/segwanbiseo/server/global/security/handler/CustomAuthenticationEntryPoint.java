package com.segwanbiseo.server.global.security.handler;

import com.segwanbiseo.server.global.common.response.ApiResponse;
import com.segwanbiseo.server.global.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Slf4j
@Component
@RequiredArgsConstructor
public class CustomAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final JsonMapper jsonMapper;  // Spring Boot4 기본 Jackson3 매퍼

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException authException) throws IOException {
        // 파라미터에 authException은 실패 원인으로, 응답에는 노출하지 않는다. (공격자에게 힌트가 될 수 있음)
        // URI만 기록하고, 쿼리 스트링이나 Authorization 헤더는 토큰이 섞일 수 있어서 남기지 않는다.
        log.warn("Unauthorized: {} {}", request.getMethod(), request.getRequestURI());

        ErrorCode errorCode = ErrorCode.UNAUTHORIZED;  // 기존 공통 에러 코드 재사용 (COMMON_401)
        response.setStatus(errorCode.getHttpStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        jsonMapper.writeValue(response.getWriter(), ApiResponse.failure(errorCode));  // 실패 이유와 상관없이 같은 메시지로 응답 (공격자에게 힌트 주는 것을 방지)

    }
}
