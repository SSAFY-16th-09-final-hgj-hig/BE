package com.segwanbiseo.server.domain.receipt.repository;

import com.segwanbiseo.server.domain.receipt.entity.Receipt;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ReceiptRepository extends JpaRepository<Receipt, Long> {

    List<Receipt> findAllByTripIdAndDeletedAtIsNullOrderByIdDesc(Long tripId);

    // 여행 삭제 시 하위 영수증을 한 번에 soft delete
    // 같은 트랜잭션에 남은 옛 엔티티를 읽지 않도록 실행 후 영속성 컨텍스트를 비운다
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
        update Receipt r
        set r.deletedAt = :now, r.updatedAt = :now
        where r.trip.id = :tripId and r.deletedAt is null
        """)
    int softDeleteAllByTripId(@Param("tripId") Long tripId, @Param("now") LocalDateTime now);

    // 소유권 검증 (영수증 -> 여행 -> 회원이 일치하는 영수증
    Optional<Receipt> findByIdAndTripMemberIdAndDeletedAtIsNull(Long id, Long memberId);

    // 인식 결과 저장, 확정, 삭제가 동시에 일어나도 하나씩 처리되도록 행을 잠근다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Receipt r where r.id = :id")
    Optional<Receipt> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select r from Receipt r
        where r.id = :id
          and r.trip.member.id = :memberId
          and r.deletedAt is null
        """)
    Optional<Receipt> findMineForUpdate(@Param("id") Long id, @Param("memberId") Long memberId);

    @Modifying(clearAutomatically = true)
    @Query("""
        update Receipt r
        set r.status = com.segwanbiseo.server.domain.receipt.entity.ReceiptStatus.FAILED, r.failReason = :reason
        where r.status = com.segwanbiseo.server.domain.receipt.entity.ReceiptStatus.PARSING
        """)
    int failAllParsing(@Param("reason") String reason);

}
