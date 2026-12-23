package com.segwanbiseo.server.domain.auth.scheduler;

import com.segwanbiseo.server.domain.auth.repository.RefreshTokenRepository;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 만료된 리프레시 토큰 정리. 로그인·재발급마다 행이 쌓이고 아무도 지우지 않으므로 매일 한 번 지운다.
 * 폐기되었지만 아직 만료되지 않은 토큰은 남긴다 (재사용 감지에 쓴다).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "auth.token-cleanup", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ExpiredRefreshTokenCleanupScheduler {

    static final int BATCH_SIZE = 1000;

    private final RefreshTokenRepository refreshTokenRepository;

    @Scheduled(cron = "${auth.token-cleanup.cron:0 30 4 * * *}", zone = "${auth.token-cleanup.zone:Asia/Seoul}")
    public void cleanUpDaily() {
        try {
            long started = System.currentTimeMillis();
            int deleted = deleteExpired(LocalDateTime.now());
            log.info("만료 리프레시 토큰 {}건 삭제 ({}ms)", deleted, System.currentTimeMillis() - started);
        } catch (RuntimeException e) {
            // 정리 실패가 스케줄러 스레드를 멈추지 않게 한다. 남은 토큰은 다음 날 지운다
            log.error("만료 리프레시 토큰 정리 중 오류", e);
        }
    }

    /**
     * BATCH_SIZE 건씩 나눠 지운다. 배치마다 트랜잭션이 끝나 로그인·로그아웃이 오래 기다리지 않는다.
     */
    public int deleteExpired(LocalDateTime now) {
        int total = 0;
        int deleted;
        do {
            deleted = refreshTokenRepository.deleteExpired(now, BATCH_SIZE);
            total += deleted;
        } while (deleted == BATCH_SIZE);
        return total;
    }
}
