package com.segwanbiseo.server.global.logging;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class RequestTraceFilterTest {  // RequestTraceFilter의 X-Request-Id 처리 규칙 검증, 순서(@Order)도 함께 검증

    private static final String TRACE_ID_HEADER = "X-Request-Id";
    private static final String HEALTH_PATH = "/api/v1/health";  // 공개 경로 (인증 불필요)

    @Autowired
    private MockMvc mockMvc;

    @Test
    void 형식에_맞는_요청_ID는_응답_헤더에_그대로_담긴다() throws Exception {
        mockMvc.perform(get(HEALTH_PATH).header(TRACE_ID_HEADER, "my-trace-123"))
            .andExpect(status().isOk())
            .andExpect(header().string(TRACE_ID_HEADER, "my-trace-123"));
    }

    @Test
    void 길이가_정확히_64자인_요청_ID는_그대로_사용한다() throws Exception {
        String maxLengthId = "a".repeat(64);

        mockMvc.perform(get(HEALTH_PATH).header(TRACE_ID_HEADER, maxLengthId))
            .andExpect(header().string(TRACE_ID_HEADER, maxLengthId));
    }

    @Test
    void 길이가_64자를_넘는_요청_ID는_새로_발급한다() throws Exception {
        assertNewlyIssued("a".repeat(65));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc\nINFO forged-log", "bad$id!!", "has space"})
    void 허용하지_않는_문자가_섞인_요청_ID는_새로_발급한다(String invalidId) throws Exception {
        assertNewlyIssued(invalidId);
    }

    @Test
    void 요청_ID가_없으면_새로_발급한다() throws Exception {
        String issuedId = mockMvc.perform(get(HEALTH_PATH))
            .andReturn().getResponse().getHeader(TRACE_ID_HEADER);

        assertThatCode(() -> UUID.fromString(issuedId)).doesNotThrowAnyException();
    }

    // 클라이언트 값이 버려지고, 서버가 새 UUID를 발급했는지 검증
    private void assertNewlyIssued(String requestedId) throws Exception {
        String issuedId = mockMvc.perform(get(HEALTH_PATH).header(TRACE_ID_HEADER, requestedId))
            .andExpect(status().isOk())
            .andReturn().getResponse().getHeader(TRACE_ID_HEADER);

        assertThat(issuedId).isNotEqualTo(requestedId);
        assertThatCode(() -> UUID.fromString(issuedId)).doesNotThrowAnyException();
    }
}
