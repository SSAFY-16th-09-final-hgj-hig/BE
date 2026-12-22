package com.segwanbiseo.server.domain.auth;

import com.segwanbiseo.server.domain.auth.entity.RefreshToken;
import com.segwanbiseo.server.domain.auth.repository.RefreshTokenRepository;
import com.segwanbiseo.server.domain.auth.service.RefreshTokenGenerator;
import com.segwanbiseo.server.domain.auth.service.RefreshTokenService;
import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class TokenReissueApiTest {  // 실제 커밋과 롤백을 확인해야 하므로 @Transactional을 붙이지 않았음

    private static final String REISSUE_URL = "/api/v1/auth/reissue";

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
            .email("reissue@test.com")
            .passwordHash("hash")
            .nickname("테스터")
            .authProvider(AuthProvider.LOCAL)
            .build()
        );
    }

    @AfterEach
    void tearDown() {  // 롤백되지 않으므로 직접 정리하는 용도
        refreshTokenRepository.deleteAll();
        memberRepository.delete(member);
    }

    @Test
    void 재발급하면_두_토큰이_모두_바뀌고_새_토큰으로_접근할_수_있다() throws Exception {
        String oldToken = refreshTokenService.issue(member);

        MockHttpServletResponse response = reissue(oldToken)
            .andExpect(status().isOk())
            .andReturn().getResponse();

        assertThat(response.getCookie("refresh_token").getValue()).isNotEqualTo(oldToken);
        assertThat(isRevoked(oldToken)).isTrue();
        assertThat(isRevoked(response.getCookie("refresh_token").getValue())).isFalse();

        mockMvc.perform(get("/api/v1/boards").cookie(response.getCookie("access_token")))
            .andExpect(status().isOk());
    }

    @Test
    void 이미_사용한_토큰이_다시_오면_모든_기기의_토큰을_폐기한다() throws Exception {
        String usedToken = refreshTokenService.issue(member);
        String otherDeviceToken = refreshTokenService.issue(member);
        String newToken = reissue(usedToken).andReturn().getResponse().getCookie("refresh_token").getValue();

        expectInvalidToken(reissue(usedToken));

        assertThat(isRevoked(newToken)).isTrue();
        assertThat(isRevoked(otherDeviceToken)).isTrue();
    }

    @Test
    void 만료된_토큰이면_401을_반환한다() throws Exception {
        String token = refreshTokenGenerator.generate();
        refreshTokenRepository.save(RefreshToken.builder()
            .member(member)
            .tokenHash(refreshTokenGenerator.hash(token))
            .expiresAt(LocalDateTime.now().minusSeconds(1))
            .build());

        expectInvalidToken(reissue(token));
    }

    @Test
    void 쿠키가_없거나_모르는_토큰이면_401을_반환한다() throws Exception {
        expectInvalidToken(mockMvc.perform(post(REISSUE_URL)));
        expectInvalidToken(reissue("unknown-token"));
    }

    @Test
    void 같은_토큰으로_동시에_재발급하면_하나만_성공한다() throws Exception {
        String token = refreshTokenService.issue(member);
        CyclicBarrier barrier = new CyclicBarrier(2);  // 두 스레드가 모두 준비되면 동시에 시작
        Callable<Integer> request = () -> {
            barrier.await();
            return reissue(token).andReturn().getResponse().getStatus();
        };

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<Integer> first = executor.submit(request);
            Future<Integer> second = executor.submit(request);

            assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(200, 401);
        }
    }

    @Test
    void 탈퇴_유예_계정은_재발급할_수_없고_403을_반환한다() throws Exception {
        String token = refreshTokenService.issue(member);
        member.withdraw();
        memberRepository.save(member);  // 트랜잭션 밖이라 직접 저장해야 DB에 반영됨

        reissue(token)
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("AUTH_403"))
            .andExpect(header().doesNotExist("Set-Cookie"));  // 새 토큰을 주지 않음
    }

    private ResultActions reissue(String token) throws Exception {
        return mockMvc.perform(post(REISSUE_URL).cookie(new Cookie("refresh_token", token)));
    }

    private void expectInvalidToken(ResultActions result) throws Exception {  // 실패 이유와 상관없이 같은 응답 보냄
        result.andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("AUTH_401_1"))
            .andExpect(header().doesNotExist("Set-Cookie"));
    }

    private boolean isRevoked(String token) {
        return refreshTokenRepository.findByTokenHash(refreshTokenGenerator.hash(token)).orElseThrow().isRevoked();
    }

}
