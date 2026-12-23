package com.segwanbiseo.server.domain.auth.oauth.kakao;

import org.jspecify.annotations.Nullable;

public record KakaoUser(String id, @Nullable String nickname) {
}
