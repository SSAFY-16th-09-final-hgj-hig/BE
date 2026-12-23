package com.segwanbiseo.server.domain.receipt.mapper;

import com.segwanbiseo.server.domain.receipt.dto.response.ReceiptDetailResponse;
import com.segwanbiseo.server.domain.receipt.dto.response.ReceiptDraftItemResponse;
import com.segwanbiseo.server.domain.receipt.dto.response.ReceiptSummaryResponse;
import com.segwanbiseo.server.domain.receipt.entity.Receipt;
import com.segwanbiseo.server.domain.receipt.entity.ReceiptDraftItem;
import com.segwanbiseo.server.domain.receipt.entity.ReceiptStatus;
import org.springframework.stereotype.Component;

import java.util.List;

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

    public ReceiptDetailResponse toReceiptDetailResponse(Receipt receipt, List<ReceiptDraftItem> draftItems) {
        return ReceiptDetailResponse.builder()
            .receiptId(receipt.getId())
            .status(receipt.getStatus())
            .storeName(receipt.getStoreName())
            .paymentDate(receipt.getPaymentDate())
            .currency(receipt.getDetectedCurrency())
            .failReason(receipt.getFailReason())
            .canRetry(receipt.getStatus() == ReceiptStatus.FAILED && receipt.canRetry())
            .items(draftItems.stream().map(this::toReceiptDraftItemResponse).toList())
            .build();
    }

    private ReceiptDraftItemResponse toReceiptDraftItemResponse(ReceiptDraftItem draftItem) {
        return ReceiptDraftItemResponse.builder()
            .draftItemId(draftItem.getId())
            .itemName(draftItem.getItemName())
            .suggestedCategory(draftItem.getSuggestedCategory())
            .unitPrice(draftItem.getUnitPrice())
            .quantity(draftItem.getQuantity())
            .volumeMl(draftItem.getVolumeMl())
            .lowConfidence(draftItem.isLowConfidence())
            .build();
    }

}
