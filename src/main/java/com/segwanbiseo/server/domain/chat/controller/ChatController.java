package com.segwanbiseo.server.domain.chat.controller;

import com.segwanbiseo.server.domain.chat.dto.request.ChatRequest;
import com.segwanbiseo.server.domain.chat.dto.response.ChatResponse;
import com.segwanbiseo.server.domain.chat.dto.response.ChatUsageResponse;
import com.segwanbiseo.server.domain.chat.service.ChatService;
import com.segwanbiseo.server.domain.chat.service.ChatUsageService;
import com.segwanbiseo.server.global.common.response.ApiResponse;
import com.segwanbiseo.server.global.security.AuthMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "AI 질의 API", description = "세관 규정을 근거로 답하는 AI 비서")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/ai")
public class ChatController {

    private final ChatService chatService;
    private final ChatUsageService usageService;

    @Operation(summary = "AI 질의 API",
        description = "규정을 검색해 답변과 출처를 돌려준다. 답변을 받은 경우에만 하루 횟수에서 1회 차감한다")
    @PostMapping("/chat")
    public ApiResponse<ChatResponse> ask(
        @AuthenticationPrincipal AuthMember authMember,
        @Valid @RequestBody ChatRequest request
    ) {
        return ApiResponse.success(chatService.ask(authMember.memberId(), request.question()));
    }

    @Operation(summary = "남은 질문 횟수 조회 API", description = "한국 시간 자정에 초기화된다")
    @GetMapping("/usage")
    public ApiResponse<ChatUsageResponse> getUsage(@AuthenticationPrincipal AuthMember authMember) {
        return ApiResponse.success(usageService.getUsage(authMember.memberId()));
    }
}
