package com.segwanbiseo.server.domain.member;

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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
public class WithdrawalApiTest {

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

    private ResultActions withdraw(Member member, String body) throws Exception {
        return mockMvc.perform(post("/api/v1/users/me/withdrawal")
            .cookie(accessToken(member))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
    }

    private ResultActions login() throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(EMAIL, PASSWORD)));
    }

    private Cookie accessToken(Member member) {  // 실제 JWT로 필터까지 확인
        return new Cookie("access_token", jwtProvider.createAccessToken(member.getId(), member.getRole()));
    }

    private boolean isWithdrawn(Member member) {
        return memberRepository.findById(member.getId()).orElseThrow().isWithdrawn();
    }

}
