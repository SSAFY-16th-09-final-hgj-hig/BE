package com.segwanbiseo.server.domain.recipient.controller;

import com.segwanbiseo.server.domain.recipient.dto.request.RecipientCreateRequest;
import com.segwanbiseo.server.domain.recipient.dto.response.RecipientIdResponse;
import com.segwanbiseo.server.domain.recipient.dto.response.RecipientResponse;
import com.segwanbiseo.server.domain.recipient.service.RecipientService;
import com.segwanbiseo.server.global.common.response.ApiResponse;
import com.segwanbiseo.server.global.security.AuthMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "수취자 API", description = "구매 품목을 받을 사람(본인·대리구매 대상) 관리 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/recipients")
public class RecipientController {

    private final RecipientService recipientService;

    @Operation(summary = "내 수취자 목록 조회 API")
    @GetMapping
    public ApiResponse<List<RecipientResponse>> getRecipients(
        @AuthenticationPrincipal AuthMember authMember
    ) {
        return ApiResponse.success(recipientService.getRecipients(authMember.memberId()));
    }

    @Operation(summary = "수취자 추가 API")
    @PostMapping
    public ApiResponse<RecipientIdResponse> createRecipient(
        @AuthenticationPrincipal AuthMember authMember,
        @Parameter(description = "수취자 추가 요청 json") @Valid @RequestBody RecipientCreateRequest request
    ) {
        return ApiResponse.success(recipientService.createRecipient(authMember.memberId(), request));
    }

    @Operation(summary = "수취자 삭제 API")
    @DeleteMapping("/{recipientId}")
    public ApiResponse<Void> deleteRecipient(
        @AuthenticationPrincipal AuthMember authMember,
        @Parameter(description = "삭제할 수취자 id") @PathVariable("recipientId") Long recipientId
    ) {
        recipientService.deleteRecipient(authMember.memberId(), recipientId);
        return ApiResponse.success();
    }
}
