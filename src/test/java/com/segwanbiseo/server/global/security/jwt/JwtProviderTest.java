package com.segwanbiseo.server.global.security.jwt;

import com.segwanbiseo.server.domain.member.entity.Role;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.SignatureException;
import io.jsonwebtoken.security.WeakKeyException;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class JwtProviderTest {

    // 테스트 전용 더미 키 (Base64, 40 Byte)
    private static final String SECRET = "dW5pdC10ZXN0LW9ubHktand0LXNlY3JldC1rZXktMDEyMzQ1Njc4OQ==";
    private static final String OTHER_SECRET = "YW5vdGhlci11bml0LXRlc3Qtc2VjcmV0LWtleS05ODc2NTQzMjEw";

    private final JwtProvider jwtProvider = createProvider(SECRET, Duration.ofMinutes(30));

    private static JwtProvider createProvider(String secret, Duration accessTokenExpiration) {
        return new JwtProvider(new JwtProperties(secret, accessTokenExpiration, Duration.ofDays(14)));
    }

    @Test
    void 발급한_토큰에서_회원_ID와_권한을_꺼낼_수_있다() {
        String token = jwtProvider.createAccessToken(1L, Role.ROLE_USER);
        Claims claims = jwtProvider.parseClaims(token);

        assertThat(jwtProvider.getMemberId(claims)).isEqualTo(1L);
        assertThat(jwtProvider.getRole(claims)).isEqualTo(Role.ROLE_USER);
    }

    @Test
    void 만료된_토큰은_ExpiredJwtException이_발생한다() {
        JwtProvider expiredProvider = createProvider(SECRET, Duration.ofSeconds(-1));
        String token = expiredProvider.createAccessToken(1L, Role.ROLE_USER);

        assertThatThrownBy(() -> jwtProvider.parseClaims(token))
            .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void 다른_키로_서명된_토큰은_거부한다() {
        String token = createProvider(OTHER_SECRET, Duration.ofMinutes(30))
            .createAccessToken(1L, Role.ROLE_USER);

        assertThatThrownBy(() -> jwtProvider.parseClaims(token))
            .isInstanceOf(SignatureException.class);
    }

    @Test
    void payload를_바꿔치기한_토큰은_거부한다() {
        String[] mine = jwtProvider.createAccessToken(1L, Role.ROLE_USER).split("\\.");
        String[] other = jwtProvider.createAccessToken(2L, Role.ROLE_USER).split("\\.");
        String tampered = mine[0] + "." + other[1] + "." + mine[2];

        assertThatThrownBy(() -> jwtProvider.parseClaims(tampered))
            .isInstanceOf(SignatureException.class);
    }

    @Test
    void 서명이_없는_토큰은_거부한다() {  // alg: none (서명 없는 토큰) 공격 방어
        String unsignedToken = Jwts.builder().subject("1").compact();

        assertThatThrownBy(() -> jwtProvider.parseClaims(unsignedToken))
            .isInstanceOf(JwtException.class);
    }

    @Test
    void JWT_형식이_아닌_문자열은_거부한다() {
        assertThatThrownBy(() -> jwtProvider.parseClaims("not-a-jwt"))
            .isInstanceOf(MalformedJwtException.class);
    }

    @Test
    void 빈_토큰은_IllegalArgumentException이_발생한다() {
        assertThatThrownBy(() -> jwtProvider.parseClaims(""))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 시크릿_키가_256비트보다_짧은_키로는_생성할_수_없다() {
        String shortSecret = "c2hvcnQta2V5";  // "short-key" (9바이트)

        assertThatThrownBy(() -> createProvider(shortSecret, Duration.ofMinutes(30)))
            .isInstanceOf(WeakKeyException.class);
    }

}
