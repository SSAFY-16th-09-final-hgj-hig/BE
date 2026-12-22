package com.segwanbiseo.server.domain.auth.oauth.kakao;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

@Component
@RequiredArgsConstructor
public class KakaoClient {

    private final KakaoProperties properties;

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

}
