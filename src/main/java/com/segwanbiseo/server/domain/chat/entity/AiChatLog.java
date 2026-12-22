package com.segwanbiseo.server.domain.chat.entity;

import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import com.segwanbiseo.server.global.common.entity.BaseCreatedTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Entity
@Table(
    name = "ai_chat_log",
    // 회원별 일일 질문 횟수 제한 집계용
    indexes = @Index(name = "idx_ai_chat_log_member_usage_date", columnList = "member_id, usage_date")
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AiChatLog extends BaseCreatedTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "chat_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    // 구매 원장(여행)과 연계해서 질문한 경우만 연결
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_id")
    private Trip trip;

    // 일일 제한 집계 키
    @Column(nullable = false)
    private LocalDate usageDate;

    // 원장 기준 답변 여부
    @Column(nullable = false)
    private boolean useLedger;

    // 500자 이하
    @Column(nullable = false, length = 500)
    private String question;

    // 답변을 만드는 동안에는 NULL (횟수만 예약한 상태)
    @Column(columnDefinition = "TEXT")
    private String answer;

    // 참고한 규정 출처 (JSON)
    @JdbcTypeCode(SqlTypes.JSON)
    private String citedSources;

    // 답변에 사용한 원장 요약 (JSON)
    @JdbcTypeCode(SqlTypes.JSON)
    private String usedLedgerSummary;

    @Builder
    private AiChatLog(Member member, Trip trip, LocalDate usageDate, boolean useLedger, String question,
                      String answer, String citedSources, String usedLedgerSummary) {
        this.member = member;
        this.trip = trip;
        this.usageDate = usageDate;
        this.useLedger = useLedger;
        this.question = question;
        this.answer = answer;
        this.citedSources = citedSources;
        this.usedLedgerSummary = usedLedgerSummary;
    }

    /**
     * 횟수를 예약해 둔 질문에 답변과 출처를 채운다.
     */
    public void complete(String answer, String citedSources) {
        this.answer = answer;
        this.citedSources = citedSources;
    }
}
