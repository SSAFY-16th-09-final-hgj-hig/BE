package com.segwanbiseo.server.domain.auth.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

public class RefreshTokenGeneratorTest {

    private final RefreshTokenGenerator refreshTokenGenerator = new RefreshTokenGenerator();

    @Test
    void 토큰은_쿠키에_안전한_문자_43자로_생성된다() {
        String token = refreshTokenGenerator.generate();

        assertThat(token).matches("[A-Za-z0-9_-]{43}");
    }

    @Test
    void 토큰은_생성할_때마다_달라진다() {
        String first = refreshTokenGenerator.generate();
        String second = refreshTokenGenerator.generate();

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void 해시는_SHA_256_표준_결과와_같다() {
        String hash = refreshTokenGenerator.hash("abc");

        assertThat(hash).isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void 같은_토큰의_해시는_항상_같고_원문과는_다르다() {
        String token = refreshTokenGenerator.generate();

        String hash = refreshTokenGenerator.hash(token);

        assertThat(hash)
            .isEqualTo(refreshTokenGenerator.hash(token))
            .isNotEqualTo(token);
    }

}
