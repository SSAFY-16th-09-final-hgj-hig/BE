package com.segwanbiseo.server.global.security;

import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import com.segwanbiseo.server.global.exception.ErrorCode;
import com.segwanbiseo.server.global.security.jwt.JwtProvider;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecurityConfigTest {  // SecurityConfig의 기본 거부(deny by default) 정책 검증
    // 공개 경로가 아닌 곳에 인증 없이 들어오면 항상 401 + ApiResponse 형식으로 응답

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private MemberRepository memberRepository;

    private Member member;

    @BeforeEach
    void setUp() {  // 필터가 회원 상태를 확인하므로 실제 회원이 필요함
        member = memberRepository.save(Member.builder()
            .nickname("테스터")
            .authProvider(AuthProvider.LOCAL)
            .build());
    }

    @Test
    void 인증_없이_보호된_경로에_접근하면_401과_공통_응답_형식을_반환한다() throws Exception {
        expectUnauthorized(mockMvc.perform(get("/api/v1/boards")));
    }

    @Test
    void 인증_없이_POST_요청을_보내면_CSRF_403이_아니라_401을_반환한다() throws Exception {
        expectUnauthorized(mockMvc.perform(post("/api/v1/boards")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{}")));
    }

    @Test
    void 존재하지_않는_경로도_인증_없이는_404가_아니라_401을_반환한다() throws Exception {
        expectUnauthorized(mockMvc.perform(get("/api/v1/not-exists")));
    }

    @Test
    void 공개하지_않은_액추에이터_엔드포인트는_인증_없이_접근할_수_없다() throws Exception {
        expectUnauthorized(mockMvc.perform(get("/actuator/env")));
    }

    @Test
    void 인증_실패_응답에도_요청_추적_ID가_담긴다() throws Exception {
        mockMvc.perform(get("/api/v1/boards"))
            .andExpect(status().isUnauthorized())
            .andExpect(header().exists("X-Request-Id"));
    }

    @Test
    void 유효한_토큰이면_보호된_경로에_접근할_수_있다() throws Exception {
        String token = jwtProvider.createAccessToken(member.getId(), member.getRole());

        mockMvc.perform(get("/api/v1/boards")
                .cookie(new Cookie("access_token", token)))
            .andExpect(status().isOk());
    }

    @Test
    void 위조된_토큰이면_401을_반환한다() throws Exception {
        String token = jwtProvider.createAccessToken(member.getId(), member.getRole()) + "tampered";

        expectUnauthorized(mockMvc.perform(get("/api/v1/boards")
            .cookie(new Cookie("access_token", token))));
    }

    @Test
    void Authorization_헤더로_보낸_토큰은_인정하지_않는다() throws Exception {
        String token = jwtProvider.createAccessToken(member.getId(), member.getRole());

        expectUnauthorized(mockMvc.perform(get("/api/v1/boards")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)));
    }

    @Test
    void 다른_이름의_쿠키로_보낸_토큰은_인정하지_않는다() throws Exception {
        String token = jwtProvider.createAccessToken(member.getId(), member.getRole());

        expectUnauthorized(mockMvc.perform(get("/api/v1/boards")
            .cookie(new Cookie("refresh_token", token))));
    }

    @Test
    void 토큰이_없어도_공개_경로는_정상_응답한다() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
            .andExpect(status().isOk());
    }

    // 401 + ApiResponse 형식 공통 검증
    private void expectUnauthorized(ResultActions result) throws Exception {

        ErrorCode errorCode = ErrorCode.UNAUTHORIZED;

        result.andExpect(status().is(errorCode.getHttpStatus().value()))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.isSuccess").value(false))
            .andExpect(jsonPath("$.code").value(errorCode.getCode()))
            .andExpect(jsonPath("$.message").value(errorCode.getMessage()))
            .andExpect(jsonPath("$.result").doesNotExist());
    }

}
