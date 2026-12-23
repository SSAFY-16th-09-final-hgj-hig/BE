package com.segwanbiseo.server.domain.auth.oauth.kakao;

import com.segwanbiseo.server.domain.auth.exception.AuthErrorCode;
import com.segwanbiseo.server.global.exception.GeneralException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class KakaoClientTest {

    private static final String TOKEN_URL = "https://kauth.kakao.com/oauth/token";
    private static final String USER_URL = "https://kapi.kakao.com/v2/user/me";
    private static final String TOKEN_JSON = """
        {"token_type": "bearer", "access_token": "kakao-token", "expires_in": 43199}
        """;

    private MockRestServiceServer server;
    private KakaoClient kakaoClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        KakaoProperties properties = new KakaoProperties("client-id", "client-secret",
            "http://localhost:8080/api/v1/auth/kakao/callback", "http://localhost:5173",
            "https://kauth.kakao.com", "https://kapi.kakao.com", Duration.ofSeconds(1), Duration.ofSeconds(1));
        kakaoClient = new KakaoClient(properties, builder.build());
    }

    @Test
    void 로그인_화면_주소에_콜백_주소를_인코딩해서_넣는다() {
        assertThat(kakaoClient.authorizeUri("state-value")).hasToString(
            "https://kauth.kakao.com/oauth/authorize?response_type=code&client_id=client-id"
                + "&redirect_uri=http%3A%2F%2Flocalhost%3A8080%2Fapi%2Fv1%2Fauth%2Fkakao%2Fcallback"
                + "&state=state-value");
    }

    @Test
    void 다시_로그인하는_주소는_로그인_주소에_prompt만_추가한다() {
        assertThat(kakaoClient.reauthenticateUri("state-value"))
            .hasToString(kakaoClient.authorizeUri("state-value") + "&prompt=login");
    }

    @Test
    void 인가_코드로_토큰을_받아_회원번호와_닉네임을_조회한다() {
        server.expect(requestTo(TOKEN_URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().formDataContains(Map.of(
                "grant_type", "authorization_code",
                "client_id", "client-id",
                "client_secret", "client-secret",
                "redirect_uri", "http://localhost:8080/api/v1/auth/kakao/callback",
                "code", "auth-code")))
            .andRespond(withSuccess(TOKEN_JSON, MediaType.APPLICATION_JSON));
        server.expect(requestTo(USER_URL))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer kakao-token"))
            .andRespond(withSuccess("""
                {"id": 1234567890, "connected_at": "2026-12-23T00:00:00Z",
                 "kakao_account": {"profile_nickname_needs_agreement": false, "profile": {"nickname": "테스트닉네임"}}}
                """, MediaType.APPLICATION_JSON));

        KakaoUser user = kakaoClient.fetchUser("auth-code");

        assertThat(user).isEqualTo(new KakaoUser("1234567890", "테스트닉네임"));
        server.verify();
    }

    @Test
    void 닉네임_정보가_없어도_회원번호로_조회한다() {
        server.expect(requestTo(TOKEN_URL)).andRespond(withSuccess(TOKEN_JSON, MediaType.APPLICATION_JSON));
        server.expect(requestTo(USER_URL)).andRespond(withSuccess("{\"id\": 1}", MediaType.APPLICATION_JSON));

        assertThat(kakaoClient.fetchUser("auth-code")).isEqualTo(new KakaoUser("1", null));
    }

    @Test
    void 카카오가_인가_코드를_거부하면_로그인_실패로_처리한다() {
        server.expect(requestTo(TOKEN_URL)).andRespond(withBadRequest());

        assertLoginFailed();
    }

    @Test
    void 카카오에_연결할_수_없으면_로그인_실패로_처리한다() {
        server.expect(requestTo(TOKEN_URL)).andRespond(withException(new IOException("timeout")));

        assertLoginFailed();
    }

    @Test
    void 회원번호가_없으면_로그인_실패로_처리한다() {
        server.expect(requestTo(TOKEN_URL)).andRespond(withSuccess(TOKEN_JSON, MediaType.APPLICATION_JSON));
        server.expect(requestTo(USER_URL)).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertLoginFailed();
    }

    private void assertLoginFailed() {
        assertThatThrownBy(() -> kakaoClient.fetchUser("auth-code"))
            .isInstanceOfSatisfying(GeneralException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(AuthErrorCode.KAKAO_LOGIN_FAILED));
    }

}
