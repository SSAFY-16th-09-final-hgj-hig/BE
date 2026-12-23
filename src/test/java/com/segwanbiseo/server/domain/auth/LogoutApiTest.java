package com.segwanbiseo.server.domain.auth;

import com.segwanbiseo.server.domain.auth.repository.RefreshTokenRepository;
import com.segwanbiseo.server.domain.auth.service.RefreshTokenGenerator;
import com.segwanbiseo.server.domain.auth.service.RefreshTokenService;
import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LogoutApiTest {

    private static final String LOGOUT_URL = "/api/v1/auth/logout";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private RefreshTokenGenerator refreshTokenGenerator;

    @Autowired
    private RefreshTokenService refreshTokenService;

    private Member member;

    @BeforeEach
    void setUp() {
        member = memberRepository.save(Member.builder()
            .email("logout@test.com")
            .passwordHash("hash")
            .nickname("테스터")
            .authProvider(AuthProvider.LOCAL)
            .build()
        );
    }

    @Test
    void 로그아웃하면_이_기기의_토큰만_폐기하고_쿠키를_삭제한다() throws Exception {
        String token = refreshTokenService.issue(member);
        String otherDeviceToken = refreshTokenService.issue(member);

        expectCookiesExpired(mockMvc.perform(post(LOGOUT_URL).cookie(new Cookie("refresh_token", token))));

        assertThat(isRevoked(token)).isTrue();
        assertThat(isRevoked(otherDeviceToken)).isFalse();
    }

    @Test
    void 쿠키가_없거나_모르는_토큰이어도_쿠키를_삭제하고_성공한다() throws Exception {
        expectCookiesExpired(mockMvc.perform(post(LOGOUT_URL)));
        expectCookiesExpired(mockMvc.perform(post(LOGOUT_URL).cookie(new Cookie("refresh_token", "unknown-token"))));
    }

    private void expectCookiesExpired(ResultActions result) throws Exception {
        result.andExpect(status().isOk());

        assertThat(result.andReturn().getResponse().getHeaders(HttpHeaders.SET_COOKIE))
            .hasSize(2)
            .allSatisfy(cookie -> assertThat(cookie).contains("Max-Age=0"))
            .anySatisfy(cookie -> assertThat(cookie).startsWith("access_token=;").contains("Path=/;"))
            .anySatisfy(cookie -> assertThat(cookie).startsWith("refresh_token=;").contains("Path=/api/v1/auth;"));
    }

    private boolean isRevoked(String token) {
        return refreshTokenRepository.findByTokenHash(refreshTokenGenerator.hash(token)).orElseThrow().isRevoked();
    }

}
