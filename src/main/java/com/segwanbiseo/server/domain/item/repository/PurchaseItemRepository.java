package com.segwanbiseo.server.domain.item.repository;

import com.segwanbiseo.server.domain.item.entity.PurchaseItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PurchaseItemRepository extends JpaRepository<PurchaseItem, Long> {

    List<PurchaseItem> findAllByTripIdAndDeletedAtIsNull(Long tripId);

    // 삭제되지 않은 품목에 쓰인 수취자인지 확인 (수취자 삭제 전 검사)
    boolean existsByRecipientIdAndDeletedAtIsNull(Long recipientId);
}
