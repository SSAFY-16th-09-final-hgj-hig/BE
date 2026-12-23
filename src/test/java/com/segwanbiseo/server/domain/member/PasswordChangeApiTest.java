package com.segwanbiseo.server.domain.member;

import com.segwanbiseo.server.domain.auth.repository.RefreshTokenRepository;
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
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static com.segwanbiseo.server.global.security.AuthMemberTestSupport.loginAs;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
public class PasswordChangeApiTest {

    private static final String PASSWORD_URL = "/api/v1/users/me/password";
    private static final String EMAIL = "password@test.com";
    private static final String OLD_PASSWORD = "OldPass1!";
    private static final String NEW_PASSWORD = "NewPass2@";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Member me;

    @BeforeEach
    void setUp() {
        me = memberRepository.save(Member.builder()
            .email(EMAIL)
            .passwordHash(passwordEncoder.encode(OLD_PASSWORD))
            .nickname("테스터")
            .authProvider(AuthProvider.LOCAL)
            .build());
    }

    @AfterEach
    void tearDown() {
        refreshTokenRepository.deleteAll();
        memberRepository.deleteAll();
    }

    @Test
    void 변경하면_쿠키가_삭제되고_새_비밀번호로만_로그인할_수_있다() throws Exception {
        change(me, OLD_PASSWORD, NEW_PASSWORD, NEW_PASSWORD)
            .andExpect(status().isOk())
            .andExpect(cookie().maxAge("access_token", 0))
            .andExpect(cookie().maxAge("refresh_token", 0));

        login(OLD_PASSWORD).andExpect(status().isUnauthorized());
        login(NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void 변경하면_모든_기기의_토큰으로_재발급할_수_없다() throws Exception {
        String phoneToken = refreshTokenService.issue(me);
        String laptopToken = refreshTokenService.issue(me);

        change(me, OLD_PASSWORD, NEW_PASSWORD, NEW_PASSWORD).andExpect(status().isOk());

        reissue(phoneToken).andExpect(status().isUnauthorized());
        reissue(laptopToken).andExpect(status().isUnauthorized());
    }

    @Test
    void 현재_비밀번호가_틀리면_400이고_비밀번호와_토큰이_유지된다() throws Exception {
        String token = refreshTokenService.issue(me);

        change(me, "WrongPass1!", NEW_PASSWORD, NEW_PASSWORD)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("MEMBER_400"))
            .andExpect(header().doesNotExist("Set-Cookie"));

        login(OLD_PASSWORD).andExpect(status().isOk());
        reissue(token).andExpect(status().isOk());
    }

    @Test
    void 새_비밀번호가_규칙에_맞지_않거나_확인과_다르면_400을_반환한다() throws Exception {
        change(me, OLD_PASSWORD, "short1!", "short1!")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("COMMON_400_1"));
        change(me, OLD_PASSWORD, NEW_PASSWORD, "Different3#")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("COMMON_400_1"));
    }

    @Test
    void 카카오_회원은_비밀번호를_변경할_수_없다() throws Exception {
        Member kakaoMember = memberRepository.save(Member.builder()
            .nickname("카카오회원")
            .authProvider(AuthProvider.KAKAO)
            .providerUserId("1234567890")
            .build());

        change(kakaoMember, OLD_PASSWORD, NEW_PASSWORD, NEW_PASSWORD)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("MEMBER_400_1"));
    }

    @Test
    void 로그인하지_않으면_401을_반환한다() throws Exception {
        mockMvc.perform(patch(PASSWORD_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(OLD_PASSWORD, NEW_PASSWORD, NEW_PASSWORD)))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("COMMON_401"));
    }

    private ResultActions change(Member member, String current, String next, String confirm) throws Exception {
        return mockMvc.perform(patch(PASSWORD_URL)
            .with(loginAs(member))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body(current, next, confirm)));
    }

    private ResultActions login(String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(EMAIL, password)));
    }

    private ResultActions reissue(String token) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/reissue").cookie(new Cookie("refresh_token", token)));
    }

    private static String body(String current, String next, String confirm) {
        return "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\",\"newPasswordConfirm\":\"%s\"}"
            .formatted(current, next, confirm);
    }

}
