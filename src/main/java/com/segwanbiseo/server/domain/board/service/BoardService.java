package com.segwanbiseo.server.domain.board.service;

import com.segwanbiseo.server.domain.board.dto.request.BoardCreateRequest;
import com.segwanbiseo.server.domain.board.dto.request.BoardUpdateRequest;
import com.segwanbiseo.server.domain.board.dto.response.BoardDetailResponse;
import com.segwanbiseo.server.domain.board.dto.response.BoardIdResponse;
import com.segwanbiseo.server.domain.board.dto.response.BoardSummaryResponse;
import com.segwanbiseo.server.global.common.response.PageResponse;

public interface BoardService {

    BoardIdResponse createBoard(BoardCreateRequest request);

    PageResponse<BoardSummaryResponse> getBoards(int page, int size);

    BoardDetailResponse getBoard(Long boardId);

    BoardIdResponse updateBoard(Long boardId, BoardUpdateRequest request);

    void deleteBoard(Long boardId);
}
