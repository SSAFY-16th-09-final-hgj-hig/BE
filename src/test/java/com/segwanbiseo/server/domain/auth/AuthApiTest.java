package com.segwanbiseo.server.domain.auth;

import com.jayway.jsonpath.JsonPath;
import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.global.exception.ErrorCode;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional  // 테스트마다 롤백해서 저장한 회원이 다른 테스트에 영향 주는 것 방지
class AuthApiTest {

    private static final String EMAIL_AVAILABILITY_URL = "/api/v1/auth/email-availability";
    private static final String SIGNUP_URL = "/api/v1/auth/signup";
    private static final String LOGIN_URL = "/api/v1/auth/login";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void 토큰_없이도_이메일_중복_확인을_할_수_있다() throws Exception {
        mockMvc.perform(get(EMAIL_AVAILABILITY_URL).param("email", "new@test.com"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isSuccess").value(true))
            .andExpect(jsonPath("$.result.available").value(true));
    }

    @Test
    void 이미_가입된_이메일은_대소문자가_달라도_사용할_수_없다() throws Exception {
        saveMember("me@test.com");

        mockMvc.perform(get(EMAIL_AVAILABILITY_URL).param("email", "ME@test.com"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.available").value(false));
    }

    @Test
    void 탈퇴_유예_중인_계정의_이메일도_사용할_수_없다() throws Exception {
        Member member = saveMember("withdrawn@test.com");
        member.withdraw();

        mockMvc.perform(get(EMAIL_AVAILABILITY_URL).param("email", "withdrawn@test.com"))
            .andExpect(jsonPath("$.result.available").value(false));
    }

    @Test
    void 이메일_형식이_아니면_400을_반환한다() throws Exception {
        mockMvc.perform(get(EMAIL_AVAILABILITY_URL).param("email", "not-an-email"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.isSuccess").value(false))
            .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_INPUT_VALUE.getCode()));
    }

    private Member saveMember(String email) {
        Member member = Member.builder()
            .email(email)
            .passwordHash("hash")
            .nickname("테스터")
            .authProvider(AuthProvider.LOCAL)
            .build();
        entityManager.persist(member);
        return member;
    }

    @Test
    void 회원가입하면_발급된_토큰으로_바로_보호된_API에_접근할_수_있다() throws Exception {
        MockHttpServletResponse response = mockMvc.perform(post(SIGNUP_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(signupJson("new@test.com", "Passw0rd!", "Passw0rd!")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result").doesNotExist())  // 토큰은 본문에 넣지 않기
            .andReturn().getResponse();

        assertTokenCookies(response);
        String accessToken = response.getCookie("access_token").getValue();

        mockMvc.perform(get("/api/v1/boards").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
            .andExpect(status().isOk());  // 가입 -> 토큰 -> 인증까지 확인

        Member saved = entityManager.createQuery("select m from Member m where m.email = :email", Member.class)
            .setParameter("email", "new@test.com")
            .getSingleResult();
        assertThat(saved.getPasswordHash()).startsWith("{bcrypt}").isNotEqualTo("Passw0rd!");  // 평문 저장 방지
    }

    @Test
    void 이미_가입된_이메일로_가입하면_409를_반환한다() throws Exception {
        saveMember("me@test.com");

        mockMvc.perform(post(SIGNUP_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(signupJson("ME@test.com", "Passw0rd!", "Passw0rd!")))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("AUTH_409"));
    }

    @Test
    void 비밀번호_규칙에_맞지_않으면_400을_반환한다() throws Exception {
        mockMvc.perform(post(SIGNUP_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(signupJson("new@test.com", "password", "password")))  // 숫자, 특수문자 없음
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_INPUT_VALUE.getCode()));
    }

    @Test
    void 비밀번호를_빼고_보내도_500이_아니라_400을_반환한다() throws Exception {
        // isPasswordConfirmed()의 NullPointerException 회귀 방지
        String json = """
        {"email": "new@test.com", "passwordConfirm": "Passw0rd!", "nickname": "테스터"}
        """;

        mockMvc.perform(post(SIGNUP_URL).contentType(MediaType.APPLICATION_JSON).content(json))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_INPUT_VALUE.getCode()));
    }

    private String signupJson(String email, String password, String passwordConfirm) {
        return """
        {"email": "%s", "password": "%s", "passwordConfirm": "%s", "nickname": "테스터"}
        """.formatted(email, password, passwordConfirm);
    }

    @Test
    void 가입한_계정으로_로그인하면_발급된_토큰으로_보호된_API에_접근할_수_있다() throws Exception {
        saveLocalMember("me@test.com", "Passw0rd!");

        MockHttpServletResponse response = mockMvc.perform(post(LOGIN_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginJson("me@test.com", "Passw0rd!")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result").doesNotExist())
            .andReturn().getResponse();

        assertTokenCookies(response);
        String accessToken = response.getCookie("access_token").getValue();

        mockMvc.perform(get("/api/v1/boards").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
            .andExpect(status().isOk());
    }

    @Test
    void 없는_이메일과_틀린_비밀번호는_같은_401_응답을_받는다() throws Exception {
        saveLocalMember("me@test.com", "Passw0rd!");

        String wrongPassword = mockMvc.perform(post(LOGIN_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginJson("me@test.com", "Wrong!123")))
            .andExpect(status().isUnauthorized())
            .andReturn().getResponse().getContentAsString();

        String unknownEmail = mockMvc.perform(post(LOGIN_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginJson("none@test.com", "Passw0rd!")))
            .andExpect(status().isUnauthorized())
            .andReturn().getResponse().getContentAsString();

        assertThat(wrongPassword).isEqualTo(unknownEmail);  // 응답 본문이 모두 같아야 구분 불가
        assertThat(JsonPath.<String>read(wrongPassword, "$.code")).isEqualTo("AUTH_401");
    }

    @Test
    void 탈퇴_유예_계정은_비밀번호가_맞으면_403을_반환한다() throws Exception {
        Member member = saveLocalMember("withdrawn@test.com", "Passw0rd!");
        member.withdraw();

        mockMvc.perform(post(LOGIN_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginJson("withdrawn@test.com", "Passw0rd!")))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("AUTH_403"));
    }

    @Test
    void 비밀번호가_없는_소셜_계정은_500이_아니라_401을_반환한다() throws Exception {
        Member social = Member.builder()
            .email("social@test.com")
            .nickname("소셜")
            .authProvider(AuthProvider.KAKAO)
            .providerUserId("kakao-1")
            .build();  // passwordHash 없음
        entityManager.persist(social);

        mockMvc.perform(post(LOGIN_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginJson("social@test.com", "Passw0rd!")))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("AUTH_401"));
    }

    private void assertTokenCookies(MockHttpServletResponse response) {  // 실제 Set-Cookie 헤더의 보안 속성도 확인
        assertThat(response.getHeaders(HttpHeaders.SET_COOKIE))
            .hasSize(2)
            .allSatisfy(cookie -> assertThat(cookie).contains("HttpOnly", "Secure", "SameSite=Lax"))
            .anySatisfy(cookie -> assertThat(cookie).startsWith("access_token=").contains("Path=/;"))
            .anySatisfy(cookie -> assertThat(cookie).startsWith("refresh_token=").contains("Path=/api/v1/auth;"));
    }

    private Member saveLocalMember(String email, String rawPassword) {  // 진짜 BCrypt 해시로 저장
        Member member = Member.builder()
            .email(email)
            .passwordHash(passwordEncoder.encode(rawPassword))
            .nickname("테스터")
            .authProvider(AuthProvider.LOCAL)
            .build();
        entityManager.persist(member);
        return member;
    }

    private String loginJson(String email, String password) {
        return """
        {"email": "%s", "password": "%s"}
        """.formatted(email, password);
    }

}
