package com.segwanbiseo.server.domain.auth.oauth.kakao;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.segwanbiseo.server.domain.auth.exception.AuthErrorCode;
import com.segwanbiseo.server.global.exception.GeneralException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.net.http.HttpClient;

@Slf4j
@Component
public class KakaoClient {

    private final KakaoProperties properties;
    private final RestClient restClient;

    @Autowired
    public KakaoClient(KakaoProperties properties) {
        this(properties, RestClient.builder().requestFactory(requestFactory(properties)).build());
    }

    KakaoClient(KakaoProperties properties, RestClient restClient) {  // 테스트에서 가짜 카카오 서버를 붙이는 용도
        this.properties = properties;
        this.restClient = restClient;
    }

    public URI authorizeUri(String state) {  // 사용자를 보낼 카카오 로그인 화면 주소
        return UriComponentsBuilder.fromUriString(properties.authBaseUrl())
            .path("/oauth/authorize")
            .queryParam("response_type", "code")
            .queryParam("client_id", "{clientId}")
            .queryParam("redirect_uri", "{redirectUri}")
            .queryParam("state", "{state}")
            .encode()  // 아래 값의 :, /, & 같은 문자를 안전하게 인코딩
            .buildAndExpand(properties.clientId(), properties.redirectUri(), state)
            .toUri();
    }

    public URI reauthenticateUri(String state) {  // 카카오에 이미 로그인되어 있어도 로그인 화면을 다시 표시
        return UriComponentsBuilder.fromUri(authorizeUri(state))
            .queryParam("prompt", "login")
            .build(true)  // authorizeUri에서 이미 인코딩한 값
            .toUri();
    }

    public KakaoUser fetchUser(String code) {
        try {
            String accessToken = requestAccessToken(code);  // 회원 확인에만 쓰고 저장은 안함

            return requestUser(accessToken);
        }
        catch (RestClientResponseException e) {  // 응답 본문에는 민감한 값이 있을 수 있어 상태 코드만 기록
            log.warn("카카오 API 응답 오류: status={}", e.getStatusCode().value());

            throw new GeneralException(AuthErrorCode.KAKAO_LOGIN_FAILED);
        }
        catch (RestClientException e) {
            log.warn("카카오 API 호출 실패: {}", e.getClass().getSimpleName());

            throw new GeneralException(AuthErrorCode.KAKAO_LOGIN_FAILED);
        }
    }

    private String requestAccessToken(String code) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", properties.clientId());
        form.add("client_secret", properties.clientSecret());
        form.add("redirect_uri", properties.redirectUri());
        form.add("code", code);

        TokenResponse response = restClient.post()
            .uri(properties.authBaseUrl() + "/oauth/token")
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form)
            .retrieve()
            .body(TokenResponse.class);

        if (response == null || response.accessToken() == null) {
            throw new GeneralException(AuthErrorCode.KAKAO_LOGIN_FAILED);
        }

        return response.accessToken();
    }

    private KakaoUser requestUser(String accessToken) {
        UserResponse response = restClient.get()
            .uri(properties.apiBaseUrl() + "/v2/user/me")
            .headers(headers -> headers.setBearerAuth(accessToken))
            .retrieve()
            .body(UserResponse.class);

        if (response == null || response.id() == null) {  // 회원번호가 없으면 누구인지 알 수 없음
            throw new GeneralException(AuthErrorCode.KAKAO_LOGIN_FAILED);
        }

        return new KakaoUser(String.valueOf(response.id()), response.nickname());
    }

    private static JdkClientHttpRequestFactory requestFactory(KakaoProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(properties.readTimeout());

        return factory;
    }

    private record TokenResponse(@JsonProperty("access_token") String accessToken) {
        @Override
        public String toString() {  // 로그에 토큰이 찍히는 것 방지
            return "TokenResponse[masked]";
        }
    }

    private record UserResponse(Long id, @JsonProperty("kakao_account") Account account) {
        String nickname() {
            return account == null || account.profile() == null ? null : account.profile().nickname();
        }
    }

    private record Account(Profile profile) {
    }

    private record Profile(String nickname) {
    }

}
