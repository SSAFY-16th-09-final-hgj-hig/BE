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
import io.swagger.v3.oas.annotations.Parameters;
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

@Tag(name = "게시판 API", description = "게시판 관련 API (구조 설명용 예시)")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/boards")
public class BoardController {

    private final BoardService boardService;

    @Operation(summary = "게시글 작성 API")
    @PostMapping
    public ApiResponse<BoardIdResponse> createBoard(
        @Parameter(description = "게시글 작성 요청 json") @Valid @RequestBody BoardCreateRequest request
    ) {
        return ApiResponse.success(boardService.createBoard(request));
    }

    @Operation(summary = "게시글 목록 조회 API")
    @GetMapping
    @Parameters(value = {
        @Parameter(name = "page", description = "페이지 번호(0부터 시작)"),
        @Parameter(name = "size", description = "한 페이지 당 게시글 개수(1~100)"),
    })
    public ApiResponse<PageResponse<BoardSummaryResponse>> getBoards(
        @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
        @RequestParam(name = "size", defaultValue = "10") @Min(1) @Max(100) int size
    ) {
        return ApiResponse.success(boardService.getBoards(page, size));
    }

    @Operation(summary = "게시글 상세 조회 API")
    @GetMapping("/{boardId}")
    public ApiResponse<BoardDetailResponse> getBoard(
        @Parameter(description = "조회할 게시글 id") @PathVariable("boardId") Long boardId
    ) {
        return ApiResponse.success(boardService.getBoard(boardId));
    }

    @Operation(summary = "게시글 수정 API")
    @PatchMapping("/{boardId}")
    public ApiResponse<BoardIdResponse> updateBoard(
        @Parameter(description = "수정할 게시글 id") @PathVariable("boardId") Long boardId,
        @Parameter(description = "게시글 수정 요청 json") @Valid @RequestBody BoardUpdateRequest request
    ) {
        return ApiResponse.success(boardService.updateBoard(boardId, request));
    }

    @Operation(summary = "게시글 삭제 API")
    @DeleteMapping("/{boardId}")
    public ApiResponse<Void> deleteBoard(
        @Parameter(description = "삭제할 게시글 id") @PathVariable("boardId") Long boardId
    ) {
        boardService.deleteBoard(boardId);
        return ApiResponse.success();
    }
}
