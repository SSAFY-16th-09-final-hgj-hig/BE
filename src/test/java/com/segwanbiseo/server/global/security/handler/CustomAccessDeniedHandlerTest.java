package com.segwanbiseo.server.global.security.handler;

import com.jayway.jsonpath.JsonPath;
import com.segwanbiseo.server.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class CustomAccessDeniedHandlerTest {  // hasRole 권한 규칙 생성 이전 단위 테스트용 (403 응답 책임만 검증)

    private final CustomAccessDeniedHandler handler = new CustomAccessDeniedHandler(JsonMapper.builder().build());

    @Test
    void 권한이_없으면_403과_공통_응답_형식을_반환한다() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/admin/members");
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.handle(request, response, new AccessDeniedException("Access Denied"));

        ErrorCode errorCode = ErrorCode.FORBIDDEN;
        String body = response.getContentAsString();

        assertThat(response.getStatus()).isEqualTo(errorCode.getHttpStatus().value());
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);

        assertThat(JsonPath.<Boolean>read(body, "$.isSuccess")).isFalse();
        assertThat(JsonPath.<String>read(body, "$.code")).isEqualTo(errorCode.getCode());
        assertThat(JsonPath.<String>read(body, "$.message")).isEqualTo(errorCode.getMessage());
    }

    @Test
    void 권한_거부_사유는_응답에_노출하지_않는다() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/admin/members");
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.handle(request, response, new AccessDeniedException("ROLE_ADMIN 권한 필요"));

        assertThat(response.getContentAsString()).doesNotContain("ROLE_ADMIN");
    }

}
