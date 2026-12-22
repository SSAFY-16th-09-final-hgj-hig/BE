package com.segwanbiseo.server.domain.chat.service;

import com.segwanbiseo.server.domain.chat.dto.response.ChatUsageResponse;
import com.segwanbiseo.server.domain.chat.entity.AiChatLog;
import com.segwanbiseo.server.domain.chat.exception.ChatErrorCode;
import com.segwanbiseo.server.domain.chat.repository.AiChatLogRepository;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import com.segwanbiseo.server.global.config.ai.AiChatProperties;
import com.segwanbiseo.server.global.exception.ErrorCode;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 하루 질문 횟수 예약과 질문 로그.
 *
 * <p>AI 를 호출하는 동안 DB 연결과 락을 잡고 있지 않도록 예약, 완료, 취소를 짧은 트랜잭션으로 나눈다.
 */
@Service
@RequiredArgsConstructor
public class ChatUsageService {

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");
    // 규정 검색과 답변 생성의 최대 대기 시간보다 길게 잡는다. 이보다 오래된 예약은 서버가 중간에 꺼져 남은 것이다
    private static final Duration RESERVATION_TTL = Duration.ofMinutes(2);

    private final MemberRepository memberRepository;
    private final AiChatLogRepository chatLogRepository;
    private final AiChatProperties properties;

    /**
     * 한도 안이면 질문을 먼저 저장해 1회를 예약한다.
     * 회원 행을 잠근 뒤에 세므로, 같은 회원이 동시에 여러 번 요청해도 한도를 넘지 않는다.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Reservation reserve(Long memberId, String question) {
        Member member = memberRepository.findByIdForUpdate(memberId)
            .orElseThrow(() -> new GeneralException(ErrorCode.UNAUTHORIZED));
        LocalDate today = LocalDate.now(KOREA);
        int usedCount = countUsed(memberId, today);

        if (usedCount >= properties.dailyLimit()) {
            throw new GeneralException(ChatErrorCode.DAILY_LIMIT_EXCEEDED);
        }

        AiChatLog chatLog = chatLogRepository.save(AiChatLog.builder()
            .member(member)
            .usageDate(today)
            .useLedger(false)
            .question(question)
            .build());

        return new Reservation(chatLog.getId(), ChatUsageResponse.of(properties.dailyLimit(), usedCount + 1));
    }

    @Transactional
    public void complete(Long chatId, String answer, String citedSources) {
        chatLogRepository.findById(chatId).orElseThrow().complete(answer, citedSources);
    }

    /**
     * 답변을 만들지 못한 질문의 예약을 지워 횟수를 되돌린다.
     */
    @Transactional
    public void cancel(Long chatId) {
        chatLogRepository.deleteById(chatId);
    }

    @Transactional(readOnly = true)
    public ChatUsageResponse getUsage(Long memberId) {
        return ChatUsageResponse.of(properties.dailyLimit(), countUsed(memberId, LocalDate.now(KOREA)));
    }

    private int countUsed(Long memberId, LocalDate today) {
        return chatLogRepository.countUsed(memberId, today, LocalDateTime.now().minus(RESERVATION_TTL));
    }

    public record Reservation(Long chatId, ChatUsageResponse usage) {
    }
}
