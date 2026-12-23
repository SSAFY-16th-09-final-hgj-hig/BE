package com.segwanbiseo.server.domain.receipt.repository;

import com.segwanbiseo.server.domain.receipt.entity.Receipt;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReceiptRepository extends JpaRepository<Receipt, Long> {
}
