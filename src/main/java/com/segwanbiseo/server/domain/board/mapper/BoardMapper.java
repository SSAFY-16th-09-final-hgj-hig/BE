package com.segwanbiseo.server.domain.board.mapper;

import com.segwanbiseo.server.domain.board.dto.request.BoardCreateRequest;
import com.segwanbiseo.server.domain.board.dto.response.BoardDetailResponse;
import com.segwanbiseo.server.domain.board.dto.response.BoardIdResponse;
import com.segwanbiseo.server.domain.board.dto.response.BoardSummaryResponse;
import com.segwanbiseo.server.domain.board.entity.Board;
import org.springframework.stereotype.Component;

/**
 * DTO <-> Entity 변환 담당.
 * 서비스에는 비즈니스 로직만 남기고, 변환 코드는 매퍼로 모은다.
 */
@Component
public class BoardMapper {

    public Board toBoard(BoardCreateRequest request) {
        return Board.builder()
            .title(request.title())
            .content(request.content())
            .writer(request.writer())
            .build();
    }

    public BoardIdResponse toBoardIdResponse(Board board) {
        return new BoardIdResponse(board.getId());
    }

    public BoardDetailResponse toBoardDetailResponse(Board board) {
        return BoardDetailResponse.builder()
            .boardId(board.getId())
            .title(board.getTitle())
            .content(board.getContent())
            .writer(board.getWriter())
            .viewCount(board.getViewCount())
            .createdAt(board.getCreatedAt())
            .updatedAt(board.getUpdatedAt())
            .build();
    }

    public BoardSummaryResponse toBoardSummaryResponse(Board board) {
        return BoardSummaryResponse.builder()
            .boardId(board.getId())
            .title(board.getTitle())
            .writer(board.getWriter())
            .viewCount(board.getViewCount())
            .createdAt(board.getCreatedAt())
            .build();
    }
}
