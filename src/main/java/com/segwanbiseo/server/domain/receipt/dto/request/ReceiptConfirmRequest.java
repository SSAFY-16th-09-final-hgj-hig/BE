package com.segwanbiseo.server.domain.receipt.dto.request;

import com.segwanbiseo.server.domain.item.dto.request.ItemRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ReceiptConfirmRequest(
    @Schema(description = "사용자가 확인하고 고친 품목 목록")
    @NotEmpty(message = "등록할 품목을 하나 이상 입력해 주세요.")
    @Size(max = 100, message = "품목은 한 번에 100개까지 등록할 수 있습니다.")
    List<@Valid @NotNull(message = "품목이 비어 있습니다.") ItemRequest> items
) {
}
