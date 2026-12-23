package com.segwanbiseo.server.domain.chat.repository;

import com.segwanbiseo.server.domain.chat.entity.AiChatLog;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AiChatLogRepository extends JpaRepository<AiChatLog, Long> {

    /**
     * 오늘 사용한 횟수. 답변을 받은 질문과 지금 답변을 만드는 중인 예약을 함께 센다.
     * 서버가 중간에 꺼져 답변 없이 남은 예약은 reservedAfter 보다 오래되면 세지 않는다.
     */
    @Query("""
        select count(log) from AiChatLog log
        where log.member.id = :memberId
          and log.usageDate = :usageDate
          and (log.answer is not null or log.createdAt > :reservedAfter)
        """)
    int countUsed(
        @Param("memberId") Long memberId,
        @Param("usageDate") LocalDate usageDate,
        @Param("reservedAfter") LocalDateTime reservedAfter
    );
}
