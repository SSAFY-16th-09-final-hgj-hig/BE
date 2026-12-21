package com.segwanbiseo.server.global.exception;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.segwanbiseo.server.global.common.response.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@WithMockUser  // 모든 테스트 메서드를 인증된 사용자(user, ROLE_USER)로 실행하기
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Import(GlobalExceptionHandlerTest.TestController.class)
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void 성공_응답에서_result가_null이면_생략된다() throws Exception {
        mockMvc.perform(get("/test/success"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isSuccess").value(true))
            .andExpect(jsonPath("$.code").value("COMMON_200"))
            .andExpect(jsonPath("$.result").doesNotExist());
    }

    @Test
    void 비즈니스_예외는_에러코드에_맞는_응답을_반환한다() throws Exception {
        mockMvc.perform(get("/test/general"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.isSuccess").value(false))
            .andExpect(jsonPath("$.code").value("COMMON_404"))
            .andExpect(jsonPath("$.message").value("요청한 리소스를 찾을 수 없습니다."))
            .andExpect(jsonPath("$.result").doesNotExist());
    }

    @Test
    void RequestBody_검증_실패는_필드별_에러를_반환한다() throws Exception {
        mockMvc.perform(post("/test/body")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("COMMON_400_1"))
            .andExpect(jsonPath("$.result[0].field").value("name"))
            .andExpect(jsonPath("$.result[0].message").value("이름은 필수입니다."));
    }

    @Test
    void 파라미터_검증_실패는_필드별_에러를_반환한다() throws Exception {
        mockMvc.perform(get("/test/param").param("id", "0"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("COMMON_400_1"))
            .andExpect(jsonPath("$.result[0].field").value("id"));
    }

    @Test
    void 잘못된_JSON은_요청_본문_에러를_반환한다() throws Exception {
        mockMvc.perform(post("/test/body")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{invalid"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("COMMON_400_2"));
    }

    @Test
    void 필수_파라미터_누락은_파라미터_에러를_반환한다() throws Exception {
        mockMvc.perform(get("/test/param"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("COMMON_400_3"));
    }

    @Test
    void 파라미터_타입_불일치는_타입_에러를_반환한다() throws Exception {
        mockMvc.perform(get("/test/param").param("id", "abc"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("COMMON_400_4"));
    }

    @Test
    void 존재하지_않는_경로는_404를_반환한다() throws Exception {
        mockMvc.perform(get("/test/not-exists"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("COMMON_404"));
    }

    @Test
    void 지원하지_않는_메서드는_405를_반환한다() throws Exception {
        mockMvc.perform(post("/test/general"))
            .andExpect(status().isMethodNotAllowed())
            .andExpect(jsonPath("$.code").value("COMMON_405"));
    }

    @Test
    void 지원하지_않는_Content_Type은_415를_반환한다() throws Exception {
        mockMvc.perform(post("/test/body")
                .contentType(MediaType.TEXT_PLAIN)
                .content("name"))
            .andExpect(status().isUnsupportedMediaType())
            .andExpect(jsonPath("$.code").value("COMMON_415"));
    }

    @Test
    void 처리되지_않은_예외는_500을_반환한다() throws Exception {
        mockMvc.perform(get("/test/unhandled"))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.code").value("COMMON_500"));
    }

    @RestController
    static class TestController {

        @GetMapping("/test/success")
        ApiResponse<Void> success() {
            return ApiResponse.success();
        }

        @GetMapping("/test/general")
        ApiResponse<Void> general() {
            throw new GeneralException(ErrorCode.RESOURCE_NOT_FOUND);
        }

        @PostMapping("/test/body")
        ApiResponse<Void> body(@Valid @RequestBody TestRequest request) {
            return ApiResponse.success();
        }

        @GetMapping("/test/param")
        ApiResponse<Long> param(@RequestParam @Min(1) Long id) {
            return ApiResponse.success(id);
        }

        @GetMapping("/test/unhandled")
        ApiResponse<Void> unhandled() {
            throw new IllegalStateException("boom");
        }
    }

    record TestRequest(@NotBlank(message = "이름은 필수입니다.") String name) {
    }
}
