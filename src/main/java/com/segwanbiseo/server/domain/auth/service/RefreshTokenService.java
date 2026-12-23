package com.segwanbiseo.server.domain.auth.service;

import com.segwanbiseo.server.domain.auth.entity.RefreshToken;
import com.segwanbiseo.server.domain.auth.exception.AuthErrorCode;
import com.segwanbiseo.server.domain.auth.repository.RefreshTokenRepository;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.global.exception.GeneralException;
import com.segwanbiseo.server.global.security.jwt.JwtProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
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

    @Transactional(noRollbackFor = GeneralException.class)  // 예외를 던져도 폐기한 내용은 DB에 남김
    public Member consume(String token) {  // 토큰을 한 번만 쓸 수 있게 폐기하고 주인을 반환
        if (token == null) {
            throw new GeneralException(AuthErrorCode.INVALID_REFRESH_TOKEN);
        }

        RefreshToken refreshToken = refreshTokenRepository.findByTokenHash(refreshTokenGenerator.hash(token))
            .orElseThrow(() -> new GeneralException(AuthErrorCode.INVALID_REFRESH_TOKEN));

        Member member = refreshToken.getMember();

        if (refreshToken.isRevoked()) {  // 이미 쓴 토큰이 다시 오면 탈취 공격으로 보고 모든 기기 토큰 폐기
            refreshTokenRepository.revokeAllByMemberId(member.getId());

            log.warn("Refresh Token 재사용 감지: memberId={}", member.getId());

            throw new GeneralException(AuthErrorCode.INVALID_REFRESH_TOKEN);
        }

        if (refreshToken.isExpired()) {
            throw new GeneralException(AuthErrorCode.INVALID_REFRESH_TOKEN);
        }

        if (refreshTokenRepository.revokeIfActive(refreshToken.getId()) == 0) {  // 동시 요청 중 하나만 통과
            throw new GeneralException(AuthErrorCode.INVALID_REFRESH_TOKEN);
        }

        return member;
    }

    @Transactional
    public void revoke(String token) {  // 로그아웃 (해당 기기의 토큰만 폐기)
        if (token == null) {
            return;
        }

        refreshTokenRepository.findByTokenHash(refreshTokenGenerator.hash(token))
            .ifPresent(RefreshToken::revoke);  // 더티 체킹으로 UPDATE, 이미 폐기되었거나 없는 토큰이어도 오류 발생 안함
    }

    @Transactional
    public void revokeAll(Long memberId) {  // 비밀번호 변경, 탈퇴 (모든 기기의 토큰 폐기)
        refreshTokenRepository.revokeAllByMemberId(memberId);
    }

}
