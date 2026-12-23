package com.segwanbiseo.server.domain.item.repository;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.item.entity.PurchaseChannel;
import com.segwanbiseo.server.domain.item.entity.PurchaseItem;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PurchaseItemRepository extends JpaRepository<PurchaseItem, Long> {

    List<PurchaseItem> findAllByTripIdAndDeletedAtIsNull(Long tripId);

    // 여행 삭제 시 하위 품목을 한 번에 soft delete (품목마다 UPDATE 하지 않도록)
    // 같은 트랜잭션에 남은 옛 엔티티를 읽지 않도록 실행 후 영속성 컨텍스트를 비운다
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
        update PurchaseItem i
        set i.deletedAt = :now, i.updatedAt = :now
        where i.trip.id = :tripId and i.deletedAt is null
        """)
    int softDeleteAllByTripId(@Param("tripId") Long tripId, @Param("now") LocalDateTime now);

    // 삭제되지 않은 품목에 쓰인 수취자인지 확인 (수취자 삭제 전 검사)
    boolean existsByRecipientIdAndDeletedAtIsNull(Long recipientId);

    // 소유권 검증: 품목 -> 여행 -> 회원이 일치하는 삭제되지 않은 품목만 조회
    Optional<PurchaseItem> findByIdAndTripMemberIdAndDeletedAtIsNull(Long id, Long memberId);

    // 필터 값이 null 이면 해당 조건은 무시 (AND 조건)
    @Query("""
        select i from PurchaseItem i
        where i.trip.id = :tripId
          and i.deletedAt is null
          and (:recipientId is null or i.recipient.id = :recipientId)
          and (:category is null or i.category = :category)
          and (:purchaseChannel is null or i.purchaseChannel = :purchaseChannel)
          and (:currency is null or i.currency = :currency)
        order by i.id asc
        """)
    List<PurchaseItem> search(@Param("tripId") Long tripId,
                              @Param("recipientId") Long recipientId,
                              @Param("category") ItemCategory category,
                              @Param("purchaseChannel") PurchaseChannel purchaseChannel,
                              @Param("currency") String currency);
}
