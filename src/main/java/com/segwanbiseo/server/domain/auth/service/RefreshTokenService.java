package com.segwanbiseo.server.domain.auth.service;

import com.segwanbiseo.server.domain.auth.entity.RefreshToken;
import com.segwanbiseo.server.domain.auth.repository.RefreshTokenRepository;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.global.security.jwt.JwtProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final RefreshTokenGenerator refreshTokenGenerator;
    private final JwtProperties jwtProperties;

    @Transactional  // 토큰 저장
    public String issue(Member member) {
        String token = refreshTokenGenerator.generate();

        RefreshToken refreshToken = RefreshToken.builder()
            .member(member)
            .tokenHash(refreshTokenGenerator.hash(token))  // 원문 저장 방지
            .expiresAt(LocalDateTime.now().plus(jwtProperties.refreshTokenExpiration()))
            .build();

        refreshTokenRepository.save(refreshToken);

        return token;  // 원문은 쿠키로 보낼 때만 사용
    }

}
