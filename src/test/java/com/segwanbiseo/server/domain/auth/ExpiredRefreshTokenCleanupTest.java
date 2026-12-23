package com.segwanbiseo.server.domain.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.segwanbiseo.server.domain.auth.entity.RefreshToken;
import com.segwanbiseo.server.domain.auth.repository.RefreshTokenRepository;
import com.segwanbiseo.server.domain.auth.scheduler.ExpiredRefreshTokenCleanupScheduler;
import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@ActiveProfiles("test")
@SpringBootTest
@Transactional
class ExpiredRefreshTokenCleanupTest {

    @Autowired
    private ExpiredRefreshTokenCleanupScheduler cleanupScheduler;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Test
    void 만료된_토큰만_배치로_나눠_모두_지우고_만료_전_토큰은_폐기되었어도_남긴다() {
        Member member = memberRepository.save(Member.builder()
            .email("cleanup@test.com")
            .passwordHash("hash")
            .nickname("테스터")
            .authProvider(AuthProvider.LOCAL)
            .build());
        LocalDateTime now = LocalDateTime.now();
        // 배치 크기(1000)보다 많아 여러 번 나눠 지워야 하는 양
        refreshTokenRepository.saveAll(IntStream.range(0, 2500)
            .mapToObj(i -> token(member, "expired-" + i, now.minusDays(1).plusSeconds(i)))
            .toList());
        RefreshToken alive = refreshTokenRepository.save(token(member, "alive", now.plusDays(14)));
        RefreshToken revokedAlive = token(member, "revoked-alive", now.plusDays(3));
        revokedAlive.revoke();
        refreshTokenRepository.save(revokedAlive);
        refreshTokenRepository.flush();

        int deleted = cleanupScheduler.deleteExpired(now);

        assertThat(deleted).isEqualTo(2500);
        List<String> remaining = refreshTokenRepository.findAll().stream().map(RefreshToken::getTokenHash).toList();
        assertThat(remaining).containsExactlyInAnyOrder(alive.getTokenHash(), "revoked-alive");
    }

    private static RefreshToken token(Member member, String hash, LocalDateTime expiresAt) {
        return RefreshToken.builder().member(member).tokenHash(hash).deviceInfo("test").expiresAt(expiresAt).build();
    }
}
