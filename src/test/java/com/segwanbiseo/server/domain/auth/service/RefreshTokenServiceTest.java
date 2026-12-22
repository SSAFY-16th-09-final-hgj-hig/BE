package com.segwanbiseo.server.domain.auth.service;

import com.segwanbiseo.server.domain.auth.entity.RefreshToken;
import com.segwanbiseo.server.domain.auth.repository.RefreshTokenRepository;
import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.global.security.jwt.JwtProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    private static final Duration REFRESH_TOKEN_EXPIRATION = Duration.ofDays(14);

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private final RefreshTokenGenerator refreshTokenGenerator = new RefreshTokenGenerator();
    private RefreshTokenService refreshTokenService;

    @BeforeEach
    void setUp() {
        JwtProperties jwtProperties = new JwtProperties("unused", Duration.ofMinutes(30), REFRESH_TOKEN_EXPIRATION);
        refreshTokenService = new RefreshTokenService(refreshTokenRepository, refreshTokenGenerator, jwtProperties);
    }

    @Test
    void 토큰을_발급하면_원문은_반환하고_DB에는_해시만_저장한다() {
        Member member = createMember();

        String token = refreshTokenService.issue(member);

        RefreshToken saved = captureSavedToken();
        assertThat(saved.getTokenHash())
            .isEqualTo(refreshTokenGenerator.hash(token))
            .isNotEqualTo(token);
        assertThat(saved.getMember()).isSameAs(member);
        assertThat(saved.isRevoked()).isFalse();
    }

    @Test
    void 만료_시각은_설정한_기간_뒤로_저장된다() {
        LocalDateTime before = LocalDateTime.now();

        refreshTokenService.issue(createMember());

        LocalDateTime after = LocalDateTime.now();
        assertThat(captureSavedToken().getExpiresAt())
            .isBetween(before.plus(REFRESH_TOKEN_EXPIRATION), after.plus(REFRESH_TOKEN_EXPIRATION));
    }

    private RefreshToken captureSavedToken() {  // save()에 실제로 넘어간 객체 꺼내기
        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(captor.capture());

        return captor.getValue();
    }

    private Member createMember() {
        return Member.builder()
            .email("user@example.com")
            .passwordHash("hash")
            .nickname("테스트")
            .authProvider(AuthProvider.LOCAL)
            .build();
    }

}
