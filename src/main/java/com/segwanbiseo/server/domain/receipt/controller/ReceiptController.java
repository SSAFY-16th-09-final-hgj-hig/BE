package com.segwanbiseo.server.domain.receipt.controller;

import com.segwanbiseo.server.domain.item.dto.response.ItemIdResponse;
import com.segwanbiseo.server.domain.receipt.dto.request.ReceiptConfirmRequest;
import com.segwanbiseo.server.domain.receipt.dto.response.ReceiptDetailResponse;
import com.segwanbiseo.server.domain.receipt.dto.response.ReceiptIdResponse;
import com.segwanbiseo.server.domain.receipt.dto.response.ReceiptSummaryResponse;
import com.segwanbiseo.server.domain.receipt.service.ReceiptImage;
import com.segwanbiseo.server.domain.receipt.service.ReceiptService;
import com.segwanbiseo.server.global.common.response.ApiResponse;
import com.segwanbiseo.server.global.security.AuthMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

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

    @Operation(summary = "여행의 영수증 목록 조회 API", description = "최근에 올린 영수증부터 반환합니다.")
    @GetMapping("/trips/{tripId}/receipts")
    public ApiResponse<List<ReceiptSummaryResponse>> getReceipts(
        @AuthenticationPrincipal AuthMember authMember,
        @Parameter(description = "여행 id") @PathVariable("tripId") Long tripId
    ) {
        return ApiResponse.success(receiptService.getReceipts(authMember.memberId(), tripId));
    }

    @Operation(summary = "영수증 상태·초안 조회 API", description = "인식이 끝날 때까지(READY 또는 FAILED) 3초마다 호출합니다.")
    @GetMapping("/receipts/{receiptId}")
    public ApiResponse<ReceiptDetailResponse> getReceipt(
        @AuthenticationPrincipal AuthMember authMember,
        @Parameter(description = "영수증 id") @PathVariable("receiptId") Long receiptId
    ) {
        return ApiResponse.success(receiptService.getReceiptDetail(authMember.memberId(), receiptId));
    }

    @Operation(summary = "영수증 원본 이미지 조회 API", description = "성공하면 JSON 이 아니라 이미지를 그대로 반환합니다.")
    @GetMapping("/receipts/{receiptId}/image")
    public ResponseEntity<byte[]> getReceiptImage(
        @AuthenticationPrincipal AuthMember authMember,
        @Parameter(description = "영수증 id") @PathVariable("receiptId") Long receiptId
    ) {
        ReceiptImage image = receiptService.getReceiptImage(authMember.memberId(), receiptId);

        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(image.contentType()))
            .body(image.content());
    }

    @Operation(summary = "영수증 인식 재시도 API", description = "인식에 실패한 영수증을 최대 3번까지 다시 인식합니다.")
    @PostMapping("/receipts/{receiptId}/retry")
    public ApiResponse<Void> retryReceipt(
        @AuthenticationPrincipal AuthMember authMember,
        @Parameter(description = "영수증 id") @PathVariable("receiptId") Long receiptId
    ) {
        receiptService.retryReceipt(authMember.memberId(), receiptId);
        return ApiResponse.success();
    }

    @Operation(summary = "영수증 검수 확정 API", description = "확인하고 고친 품목을 한 번에 등록합니다. 하나라도 잘못되면 모두 등록하지 않습니다.")
    @PostMapping("/receipts/{receiptId}/confirm")
    public ApiResponse<List<ItemIdResponse>> confirmReceipt(
        @AuthenticationPrincipal AuthMember authMember,
        @Parameter(description = "영수증 id") @PathVariable("receiptId") Long receiptId,
        @Parameter(description = "검수 확정 요청 json") @Valid @RequestBody ReceiptConfirmRequest request
    ) {
        return ApiResponse.success(receiptService.confirmReceipt(authMember.memberId(), receiptId, request));
    }

    @Operation(summary = "영수증 삭제 API", description = "품목으로 확정하기 전의 영수증만 삭제할 수 있습니다.")
    @DeleteMapping("/receipts/{receiptId}")
    public ApiResponse<Void> deleteReceipt(
        @AuthenticationPrincipal AuthMember authMember,
        @Parameter(description = "영수증 id") @PathVariable("receiptId") Long receiptId
    ) {
        receiptService.deleteReceipt(authMember.memberId(), receiptId);
        return ApiResponse.success();
    }

}
