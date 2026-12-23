package com.segwanbiseo.server.domain.receipt.dto.response;

import com.segwanbiseo.server.domain.receipt.entity.ReceiptStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Builder;

@Builder
public record ReceiptSummaryResponse(
    @Schema(description = "영수증 id", example = "1") Long receiptId,
    @Schema(description = "원본 파일명", example = "receipt.jpg") String originalFilename,
    @Schema(description = "처리 상태", example = "UPLOADED") ReceiptStatus status,
    @Schema(description = "상점명 (인식 전이면 null)", example = "돈키호테") String storeName,
    @Schema(description = "결제일 (인식 전이면 null)", example = "2026-12-25") LocalDate paymentDate,
    @Schema(description = "업로드 시각", example = "2026-12-25T10:30:00") LocalDateTime createdAt
) {
}
