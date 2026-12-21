package com.segwanbiseo.server.domain.item.repository;

import com.segwanbiseo.server.domain.item.entity.PurchaseItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PurchaseItemRepository extends JpaRepository<PurchaseItem, Long> {

    List<PurchaseItem> findAllByTripIdAndDeletedAtIsNull(Long tripId);
}
