package com.segwanbiseo.server.domain.member;

import com.segwanbiseo.server.domain.auth.oauth.kakao.KakaoClient;
import com.segwanbiseo.server.domain.auth.oauth.kakao.KakaoUser;
import com.segwanbiseo.server.domain.auth.repository.RefreshTokenRepository;
import com.segwanbiseo.server.domain.auth.service.RefreshTokenService;
import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import com.segwanbiseo.server.global.security.jwt.JwtProvider;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
public class WithdrawalApiTest {

    private static final String FE_URL = "http://localhost:5173";
    private static final String EMAIL = "withdraw@test.com";
    private static final String PASSWORD = "Passw0rd!";
    private static final String KAKAO_ID = "5555555555";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoSpyBean
    private KakaoClient kakaoClient;  // 실제 카카오 서버를 부르지 않도록 fetchUser만 가짜로 대체함

    private Member local;
    private Member kakao;

    @BeforeEach
    void setUp() {
        local = memberRepository.save(Member.builder()
            .email(EMAIL)
            .passwordHash(passwordEncoder.encode(PASSWORD))
            .nickname("테스터")
            .authProvider(AuthProvider.LOCAL)
            .build());

        kakao = memberRepository.save(Member.builder()
            .nickname("카카오회원")
            .authProvider(AuthProvider.KAKAO)
            .providerUserId(KAKAO_ID)
            .build());

        doReturn(new KakaoUser(KAKAO_ID, "카카오회원")).when(kakaoClient).fetchUser("auth-code");
    }

    @AfterEach
    void tearDown() {
        refreshTokenRepository.deleteAll();
        memberRepository.deleteAll();
    }

    @Test
    void 탈퇴하면_쿠키가_삭제되고_로그인과_재발급이_차단된다() throws Exception {
        String otherDeviceToken = refreshTokenService.issue(local);

        withdraw(local, "{\"password\":\"Passw0rd!\"}")
            .andExpect(status().isOk())
            .andExpect(cookie().maxAge("access_token", 0))
            .andExpect(cookie().maxAge("refresh_token", 0));

        login().andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("AUTH_403"));
        mockMvc.perform(post("/api/v1/auth/reissue").cookie(new Cookie("refresh_token", otherDeviceToken)))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void 탈퇴하면_이미_발급된_Access_Token도_바로_차단된다() throws Exception {
        Cookie otherDevice = accessToken(local);
        mockMvc.perform(get("/api/v1/users/me").cookie(otherDevice)).andExpect(status().isOk());

        withdraw(local, "{\"password\":\"Passw0rd!\"}").andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users/me").cookie(otherDevice))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("COMMON_401"));
    }

    @Test
    void 비밀번호가_틀리거나_없으면_400이고_탈퇴되지_않는다() throws Exception {
        for (String body : new String[]{"{\"password\":\"Wrong123!\"}", "{}", "{\"confirmText\":\"탈퇴합니다\"}"}) {
            withdraw(local, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MEMBER_400"));
        }

        login().andExpect(status().isOk());
    }

    @Test
    void 카카오_회원은_확인_문구가_맞아야_탈퇴된다() throws Exception {
        withdraw(kakao, "{\"confirmText\":\"탈퇴\"}")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("MEMBER_400_2"));
        assertThat(isWithdrawn(kakao)).isFalse();

        withdraw(kakao, "{\"confirmText\":\"탈퇴합니다\"}").andExpect(status().isOk());
        assertThat(isWithdrawn(kakao)).isTrue();
    }

    @Test
    void 로그인하지_않으면_탈퇴할_수_없다() throws Exception {
        mockMvc.perform(post("/api/v1/users/me/withdrawal")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"Passw0rd!\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void 철회하면_바로_로그인되고_다시_이용할_수_있다() throws Exception {
        withdrawnDaysAgo(local, 29);

        Cookie accessToken = cancel(PASSWORD)
            .andExpect(status().isOk())
            .andReturn().getResponse().getCookie("access_token");

        mockMvc.perform(get("/api/v1/users/me").cookie(accessToken)).andExpect(status().isOk());
        login().andExpect(status().isOk());
    }

    @Test
    void 철회할_수_없는_경우_이유에_맞는_오류를_반환한다() throws Exception {
        cancel(PASSWORD).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("AUTH_409_1"));

        withdrawnDaysAgo(local, 31);
        cancel("Wrong123!").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("AUTH_401"));
        cancel(PASSWORD).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("AUTH_403_1"));
        assertThat(isWithdrawn(local)).isTrue();
    }

    @Test
    void 카카오_회원은_일반_로그인으로는_복구되지_않고_철회로만_복구된다() throws Exception {
        withdrawnDaysAgo(kakao, 1);

        kakaoCallback("login-state").andExpect(redirectedUrl(FE_URL + "/login?error=withdrawn_member"));
        assertThat(isWithdrawn(kakao)).isTrue();

        String state = mockMvc.perform(get("/api/v1/auth/kakao/withdrawal/cancel"))
            .andExpect(status().isFound())
            .andReturn().getResponse().getCookie("oauth_state").getValue();
        kakaoCallback(state)
            .andExpect(redirectedUrl(FE_URL))
            .andExpect(cookie().httpOnly("access_token", true));
        assertThat(isWithdrawn(kakao)).isFalse();
    }

    @Test
    void 카카오_철회만_로그인_화면을_다시_거치게_한다() throws Exception {
        mockMvc.perform(get("/api/v1/auth/kakao/withdrawal/cancel"))
            .andExpect(status().isFound())
            .andExpect(header().string("Location", containsString("prompt=login")));
        mockMvc.perform(get("/api/v1/auth/kakao/login"))
            .andExpect(status().isFound())
            .andExpect(header().string("Location", not(containsString("prompt="))));
    }

    @Test
    void 카카오_철회도_30일이_지나면_거절된다() throws Exception {
        withdrawnDaysAgo(kakao, 31);

        kakaoCallback("cancel.state")
            .andExpect(redirectedUrl(FE_URL + "/login?error=withdrawal_cancel_expired"))
            .andExpect(cookie().doesNotExist("access_token"));
    }

    private ResultActions withdraw(Member member, String body) throws Exception {
        return mockMvc.perform(post("/api/v1/users/me/withdrawal")
            .cookie(accessToken(member))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
    }

    private ResultActions login() throws Exception {
        return postCredentials("/api/v1/auth/login", PASSWORD);
    }

    private ResultActions cancel(String password) throws Exception {
        return postCredentials("/api/v1/auth/withdrawal/cancel", password);
    }

    private ResultActions postCredentials(String url, String password) throws Exception {
        return mockMvc.perform(post(url)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(EMAIL, password)));
    }

    private ResultActions kakaoCallback(String state) throws Exception {
        return mockMvc.perform(get("/api/v1/auth/kakao/callback")
            .cookie(new Cookie("oauth_state", state))
            .param("state", state)
            .param("code", "auth-code"));
    }

    private Cookie accessToken(Member member) {  // 실제 JWT로 필터까지 확인
        return new Cookie("access_token", jwtProvider.createAccessToken(member.getId(), member.getRole()));
    }

    private void withdrawnDaysAgo(Member member, int days) {
        jdbcTemplate.update("update member set status = 'WITHDRAWN', withdrawn_at = ? where member_id = ?",
            LocalDateTime.now().minusDays(days), member.getId());
    }

    private boolean isWithdrawn(Member member) {
        return memberRepository.findById(member.getId()).orElseThrow().isWithdrawn();
    }

}
