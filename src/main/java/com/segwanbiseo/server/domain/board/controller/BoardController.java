package com.segwanbiseo.server.domain.board.controller;

import com.segwanbiseo.server.domain.board.dto.request.BoardCreateRequest;
import com.segwanbiseo.server.domain.board.dto.request.BoardUpdateRequest;
import com.segwanbiseo.server.domain.board.dto.response.BoardDetailResponse;
import com.segwanbiseo.server.domain.board.dto.response.BoardIdResponse;
import com.segwanbiseo.server.domain.board.dto.response.BoardSummaryResponse;
import com.segwanbiseo.server.domain.board.service.BoardService;
import com.segwanbiseo.server.global.common.response.ApiResponse;
import com.segwanbiseo.server.global.common.response.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Board", description = "게시판 API (구조 설명용 예시)")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/boards")
public class BoardController {

    private final BoardService boardService;

    @Operation(summary = "게시글 작성")
    @PostMapping
    public ApiResponse<BoardIdResponse> createBoard(@Valid @RequestBody BoardCreateRequest request) {
        return ApiResponse.success(boardService.createBoard(request));
    }

    @Operation(summary = "게시글 목록 조회", description = "최신순으로 페이징 조회합니다.")
    @GetMapping
    public ApiResponse<PageResponse<BoardSummaryResponse>> getBoards(
        @Parameter(description = "페이지 번호 (0부터 시작)", example = "0")
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @Parameter(description = "페이지 크기", example = "10")
        @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size
    ) {
        return ApiResponse.success(boardService.getBoards(page, size));
    }

    @Operation(summary = "게시글 상세 조회", description = "조회 시 조회수가 1 증가합니다.")
    @GetMapping("/{boardId}")
    public ApiResponse<BoardDetailResponse> getBoard(@PathVariable Long boardId) {
        return ApiResponse.success(boardService.getBoard(boardId));
    }

    @Operation(summary = "게시글 수정", description = "보낸 필드만 수정합니다.")
    @PatchMapping("/{boardId}")
    public ApiResponse<BoardIdResponse> updateBoard(
        @PathVariable Long boardId,
        @Valid @RequestBody BoardUpdateRequest request
    ) {
        return ApiResponse.success(boardService.updateBoard(boardId, request));
    }

    @Operation(summary = "게시글 삭제", description = "soft delete 로 처리합니다.")
    @DeleteMapping("/{boardId}")
    public ApiResponse<Void> deleteBoard(@PathVariable Long boardId) {
        boardService.deleteBoard(boardId);
        return ApiResponse.success();
    }
}
