package com.segwanbiseo.server.domain.receipt.mapper;

import com.segwanbiseo.server.domain.receipt.dto.response.ReceiptSummaryResponse;
import com.segwanbiseo.server.domain.receipt.entity.Receipt;
import org.springframework.stereotype.Component;

@Component
public class ReceiptMapper {

    public ReceiptSummaryResponse toReceiptSummaryResponse(Receipt receipt) {
        return ReceiptSummaryResponse.builder()
            .receiptId(receipt.getId())
            .originalFilename(receipt.getOriginalFilename())
            .status(receipt.getStatus())
            .storeName(receipt.getStoreName())
            .paymentDate(receipt.getPaymentDate())
            .createdAt(receipt.getCreatedAt())
            .build();
    }

}
