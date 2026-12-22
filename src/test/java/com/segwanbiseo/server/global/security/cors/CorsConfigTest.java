package com.segwanbiseo.server.global.security.cors;

import com.segwanbiseo.server.domain.member.entity.Role;
import com.segwanbiseo.server.global.security.jwt.JwtProvider;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class CorsConfigTest {

    private static final String FRONTEND_ORIGIN = "http://localhost:5173";
    private static final String ATTACKER_ORIGIN = "https://attacker.example";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Test
    void 허용한_FE의_사전_요청은_인증_없이_통과한다() throws Exception {
        mockMvc.perform(options("/api/v1/boards")
                .header(HttpHeaders.ORIGIN, FRONTEND_ORIGIN)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, HttpHeaders.CONTENT_TYPE))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND_ORIGIN))
            .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));
    }

    @Test
    void 허용한_FE는_쿠키로_인증한_응답을_읽을_수_있다() throws Exception {
        mockMvc.perform(get("/api/v1/boards")
                .header(HttpHeaders.ORIGIN, FRONTEND_ORIGIN)
                .cookie(accessTokenCookie()))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND_ORIGIN))
            .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));
    }

    @Test
    void 다른_사이트의_폼_전송은_쿠키가_있어도_403으로_거부한다() throws Exception {  // CSRF 공격 재현
        mockMvc.perform(post("/api/v1/auth/logout")
                .header(HttpHeaders.ORIGIN, ATTACKER_ORIGIN)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .cookie(accessTokenCookie()))
            .andExpect(status().isForbidden())
            .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
            .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void 출처를_숨긴_요청도_403으로_거부한다() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout").header(HttpHeaders.ORIGIN, "null"))
            .andExpect(status().isForbidden());
    }

    private Cookie accessTokenCookie() {
        return new Cookie("access_token", jwtProvider.createAccessToken(1L, Role.ROLE_USER));
    }

}
