package com.segwanbiseo.server.domain.receipt.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

public record ReceiptIdResponse(
    @Schema(description = "영수증 id", example = "1") Long receiptId
) {
}
