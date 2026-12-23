package com.segwanbiseo.server.domain.receipt.repository;

import com.segwanbiseo.server.domain.receipt.entity.Receipt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReceiptRepository extends JpaRepository<Receipt, Long> {

    List<Receipt> findAllByTripIdAndDeletedAtIsNullOrderByIdDesc(Long tripId);

    // 소유권 검증 (영수증 -> 여행 -> 회원이 일치하는 영수증
    Optional<Receipt> findByIdAndTripMemberIdAndDeletedAtIsNull(Long id, Long memberId);

}
