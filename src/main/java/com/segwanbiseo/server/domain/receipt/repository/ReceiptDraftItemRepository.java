package com.segwanbiseo.server.domain.receipt.repository;

import com.segwanbiseo.server.domain.receipt.entity.ReceiptDraftItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReceiptDraftItemRepository extends JpaRepository<ReceiptDraftItem, Long> {

    List<ReceiptDraftItem> findAllByReceiptIdOrderByIdAsc(Long receiptId);
}
