package com.ssafy.server.global.exception;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.server.global.common.response.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Import(GlobalExceptionHandlerTest.TestController.class)
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void 비즈니스_예외는_에러코드에_맞는_응답을_반환한다() throws Exception {
        mockMvc.perform(get("/test/general"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.isSuccess").value(false))
            .andExpect(jsonPath("$.code").value("COMMON_404"))
            .andExpect(jsonPath("$.message").value("요청한 리소스를 찾을 수 없습니다."));
    }

    @Test
    void RequestBody_검증_실패는_필드별_에러를_반환한다() throws Exception {
        mockMvc.perform(post("/test/valid")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("COMMON_400"))
            .andExpect(jsonPath("$.data[0].field").value("name"))
            .andExpect(jsonPath("$.data[0].message").value("이름은 필수입니다."));
    }

    @Test
    void 잘못된_JSON은_요청_본문_에러를_반환한다() throws Exception {
        mockMvc.perform(post("/test/valid")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{invalid"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("COMMON_400_1"));
    }

    @Test
    void 필수_파라미터_누락은_파라미터_에러를_반환한다() throws Exception {
        mockMvc.perform(get("/test/param"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("COMMON_400_2"));
    }

    @Test
    void 파라미터_타입_불일치는_타입_에러를_반환한다() throws Exception {
        mockMvc.perform(get("/test/param").param("id", "abc"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("COMMON_400_3"));
    }

    @Test
    void 지원하지_않는_메서드는_405를_반환한다() throws Exception {
        mockMvc.perform(post("/test/general"))
            .andExpect(status().isMethodNotAllowed())
            .andExpect(jsonPath("$.code").value("COMMON_405"));
    }

    @Test
    void 처리되지_않은_예외는_500을_반환한다() throws Exception {
        mockMvc.perform(get("/test/unhandled"))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.code").value("COMMON_500"));
    }

    @RestController
    static class TestController {

        @GetMapping("/test/general")
        ApiResponse<Void> general() {
            throw new GeneralException(ErrorCode.RESOURCE_NOT_FOUND);
        }

        @PostMapping("/test/valid")
        ApiResponse<Void> valid(@Valid @RequestBody TestRequest request) {
            return ApiResponse.success();
        }

        @GetMapping("/test/param")
        ApiResponse<Long> param(@RequestParam Long id) {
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
