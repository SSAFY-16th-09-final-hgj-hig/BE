package com.segwanbiseo.server.domain.receipt.dto.response;

import com.segwanbiseo.server.domain.receipt.entity.ReceiptStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;
import lombok.Builder;

@Builder
public record ReceiptDetailResponse(
    @Schema(description = "영수증 id", example = "1") Long receiptId,
    @Schema(description = "처리 상태", example = "READY") ReceiptStatus status,
    @Schema(description = "상점명 (읽지 못하면 null)", example = "돈키호테") String storeName,
    @Schema(description = "결제일 (읽지 못하면 null)", example = "2026-12-25") LocalDate paymentDate,
    @Schema(description = "인식한 통화 (읽지 못하면 null)", example = "JPY") String currency,
    @Schema(description = "실패 이유 (FAILED 일 때만)", example = "영수증을 인식하지 못했습니다.") String failReason,
    @Schema(description = "다시 시도할 수 있으면 true", example = "false") boolean canRetry,
    @Schema(description = "인식한 품목 초안 (인식 전이면 빈 배열)") List<ReceiptDraftItemResponse> items
) {
}
