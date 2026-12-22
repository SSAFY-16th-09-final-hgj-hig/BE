package com.segwanbiseo.server.global.security.jwt;

import com.segwanbiseo.server.domain.member.entity.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.util.Date;

@Component
public class JwtProvider {

    private static final String ROLE_CLAIM = "role";

    private final SecretKey key;
    private final Duration accessTokenExpiration;
    private final JwtParser jwtParser;

    public JwtProvider(JwtProperties jwtProperties) {  // Base64 문자열 -> Byte -> HMAC 키 (256 bit 미만이면 WeakKeyException)
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtProperties.secret()));  // 너무 짧은 약한 키 방지
        this.accessTokenExpiration = jwtProperties.accessTokenExpiration();
        this.jwtParser = Jwts.parser().verifyWith(key).build();  // 이 키로 서명된 토큰만 통과시키기
    }

    public String createAccessToken(Long memberId, Role role) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + accessTokenExpiration.toMillis());

        return Jwts.builder()
            .subject(String.valueOf(memberId))  // 누구의 토큰인지
            .claim(ROLE_CLAIM, role.name())     // ROLE_USER 등
            .issuedAt(now)                      // 발급 시각
            .expiration(expiry)                 // 만료 시각
            .signWith(key)                      // 키 길이에 맞는 HS 알고리즘 자동 선택
            .compact();
    }

    public Claims parseClaims(String token) {  // 서명 없는 토큰 거부 (alg: none 공격 방어)
        return jwtParser.parseSignedClaims(token).getPayload();
    }

    public Long getMemberId(Claims claims) {  // NumberFormatException (IllegalArgumentException 계열)
        return Long.valueOf(claims.getSubject());
    }

    public Role getRole(Claims claims) {  // IllegalArgumentException
        return Role.valueOf(claims.get(ROLE_CLAIM, String.class));
    }

}
