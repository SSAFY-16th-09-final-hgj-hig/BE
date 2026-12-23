package com.segwanbiseo.server.domain.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.segwanbiseo.server.domain.auth.exception.AuthErrorCode;
import com.segwanbiseo.server.domain.auth.oauth.kakao.KakaoClient;
import com.segwanbiseo.server.domain.auth.oauth.kakao.KakaoUser;
import com.segwanbiseo.server.domain.auth.repository.RefreshTokenRepository;
import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import com.segwanbiseo.server.global.exception.GeneralException;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
public class KakaoLoginApiTest {  // 동시 가입은 실제 커밋이 필요하므로 @Transactional을 붙이지 않고 직접 정리함

    private static final String LOGIN_URL = "/api/v1/auth/kakao/login";
    private static final String CALLBACK_URL = "/api/v1/auth/kakao/callback";
    private static final String FE_URL = "http://localhost:5173";
    private static final String KAKAO_ID = "9876543210";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @MockitoSpyBean
    private KakaoClient kakaoClient;  // 실제 카카오 서버를 부르지 않도록 fetchUser만 가짜로 대체함

    @AfterEach
    void tearDown() {
        memberRepository.findByAuthProviderAndProviderUserId(AuthProvider.KAKAO, KAKAO_ID).ifPresent(member -> {
            refreshTokenRepository.deleteAll(refreshTokenRepository.findAll().stream()
                .filter(token -> token.getMember().getId().equals(member.getId())).toList());
            memberRepository.delete(member);
        });
    }

    @Test
    void 로그인을_시작하면_state_쿠키를_받고_카카오로_이동한다() throws Exception {
        MvcResult result = mockMvc.perform(get(LOGIN_URL))
            .andExpect(status().isFound())
            .andExpect(header().string("Location", startsWith("https://kauth.kakao.com/oauth/authorize?")))
            .andExpect(cookie().httpOnly("oauth_state", true))
            .andReturn();

        String state = result.getResponse().getCookie("oauth_state").getValue();
        assertThat(result.getResponse().getHeader("Location")).endsWith("&state=" + state);
    }

    @Test
    void 첫_로그인이면_가입하고_발급된_쿠키로_내_정보를_조회한다() throws Exception {
        kakaoReturns("열두글자를넘는아주긴카카오닉네임");

        MvcResult result = callback("state", "state")
            .andExpect(redirectedUrl(FE_URL))
            .andExpect(cookie().maxAge("oauth_state", 0))
            .andExpect(cookie().httpOnly("access_token", true))
            .andExpect(cookie().httpOnly("refresh_token", true))
            .andReturn();

        mockMvc.perform(get("/api/v1/users/me").cookie(result.getResponse().getCookie("access_token")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.authProvider").value("KAKAO"))
            .andExpect(jsonPath("$.result.nickname").value("열두글자를넘는아주긴카카"));
    }

    @Test
    void 다시_로그인하면_새로_가입하지_않는다() throws Exception {
        kakaoReturns("테스트닉네임");
        callback("state", "state").andExpect(redirectedUrl(FE_URL));
        long memberCount = memberRepository.count();

        callback("state", "state").andExpect(redirectedUrl(FE_URL));

        assertThat(memberRepository.count()).isEqualTo(memberCount);
    }

    @Test
    void state가_다르거나_쿠키가_없으면_카카오를_호출하지_않고_거부한다() throws Exception {
        callback("my-state", "attacker-state")
            .andExpect(redirectedUrl(FE_URL + "/login?error=kakao_failed"))
            .andExpect(cookie().doesNotExist("access_token"));
        mockMvc.perform(get(CALLBACK_URL).param("code", "auth-code").param("state", "attacker-state"))
            .andExpect(redirectedUrl(FE_URL + "/login?error=kakao_failed"))
            .andExpect(cookie().doesNotExist("access_token"));

        verify(kakaoClient, never()).fetchUser(any());
    }

    @Test
    void 사용자가_동의를_취소하면_취소_코드로_이동한다() throws Exception {
        mockMvc.perform(get(CALLBACK_URL).cookie(new Cookie("oauth_state", "state"))
                .param("state", "state").param("error", "access_denied"))
            .andExpect(redirectedUrl(FE_URL + "/login?error=kakao_cancelled"));
    }

    @Test
    void 카카오_오류면_토큰_없이_로그인_화면으로_이동한다() throws Exception {
        doThrow(new GeneralException(AuthErrorCode.KAKAO_LOGIN_FAILED)).when(kakaoClient).fetchUser("auth-code");

        callback("state", "state")
            .andExpect(redirectedUrl(FE_URL + "/login?error=kakao_failed"))
            .andExpect(cookie().doesNotExist("access_token"));
    }

    @Test
    void 탈퇴_유예_회원에게는_토큰을_발급하지_않는다() throws Exception {
        Member member = Member.builder().nickname("탈퇴회원")
            .authProvider(AuthProvider.KAKAO).providerUserId(KAKAO_ID).build();
        member.withdraw();
        memberRepository.save(member);
        kakaoReturns("탈퇴회원");

        callback("state", "state")
            .andExpect(redirectedUrl(FE_URL + "/login?error=withdrawn_member"))
            .andExpect(cookie().doesNotExist("access_token"));
    }

    @Test
    void 같은_회원이_동시에_처음_로그인해도_한_번만_가입되고_모두_성공한다() throws Exception {
        int requests = 5;
        CyclicBarrier barrier = new CyclicBarrier(requests);
        kakaoReturns("테스트닉네임");
        long memberCount = memberRepository.count();

        try (ExecutorService executor = Executors.newFixedThreadPool(requests)) {
            List<Future<String>> results = IntStream.range(0, requests).mapToObj(i -> executor.submit(() -> {
                barrier.await();
                return callback("state", "state").andReturn().getResponse().getRedirectedUrl();
            })).toList();

            for (Future<String> result : results) {
                assertThat(result.get()).isEqualTo(FE_URL);
            }
        }

        assertThat(memberRepository.count()).isEqualTo(memberCount + 1);
    }

    private void kakaoReturns(String nickname) {
        doReturn(new KakaoUser(KAKAO_ID, nickname)).when(kakaoClient).fetchUser("auth-code");
    }

    private ResultActions callback(String cookieState, String requestState) throws Exception {
        return mockMvc.perform(get(CALLBACK_URL)
            .cookie(new Cookie("oauth_state", cookieState))
            .param("code", "auth-code")
            .param("state", requestState));
    }

}
