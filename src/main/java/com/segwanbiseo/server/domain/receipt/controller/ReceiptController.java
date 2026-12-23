package com.segwanbiseo.server.domain.receipt.controller;

import com.segwanbiseo.server.domain.receipt.dto.response.ReceiptIdResponse;
import com.segwanbiseo.server.domain.receipt.service.ReceiptService;
import com.segwanbiseo.server.global.common.response.ApiResponse;
import com.segwanbiseo.server.global.security.AuthMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "영수증 API", description = "영수증 이미지 업로드·조회·삭제 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1")
public class ReceiptController {

    private final ReceiptService receiptService;

    @Operation(summary = "영수증 업로드 API", description = "JPG·PNG 이미지를 10MB 까지 올릴 수 있습니다.")
    @PostMapping(value = "/trips/{tripId}/receipts", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<ReceiptIdResponse> uploadReceipt(
        @AuthenticationPrincipal AuthMember authMember,
        @Parameter(description = "여행 id") @PathVariable("tripId") Long tripId,
        @Parameter(description = "영수증 이미지") @RequestPart("image") MultipartFile image
    ) {
        return ApiResponse.success(receiptService.uploadReceipt(authMember.memberId(), tripId, image));
    }

}
