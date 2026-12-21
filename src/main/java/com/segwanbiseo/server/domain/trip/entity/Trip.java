package com.segwanbiseo.server.domain.trip.entity;

import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.global.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "trip")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Trip extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "trip_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    // 여행명 1~30자
    @Column(nullable = false, length = 30)
    private String title;

    // 출국일
    @Column(nullable = false)
    private LocalDate departureDate;

    // 귀국일 (환율 기준일)
    @Column(nullable = false)
    private LocalDate returnDate;

    @Column(length = 500)
    private String memo;

    @Builder
    private Trip(Member member, String title, LocalDate departureDate, LocalDate returnDate, String memo) {
        this.member = member;
        this.title = title;
        this.departureDate = departureDate;
        this.returnDate = returnDate;
        this.memo = memo;
    }

    /**
     * PUT 요청으로 전체 값을 교체한다. (메모는 null 이면 비운다)
     */
    public void update(String title, LocalDate departureDate, LocalDate returnDate, String memo) {
        this.title = title;
        this.departureDate = departureDate;
        this.returnDate = returnDate;
        this.memo = memo;
    }

    /**
     * 귀국일이 기준일 이후(당일 포함)면 진행 중인 여행
     */
    public boolean isOngoingOn(LocalDate date) {
        return !returnDate.isBefore(date);
    }
}
