package com.segwanbiseo.server.domain.board.service;

import com.segwanbiseo.server.domain.board.dto.request.BoardCreateRequest;
import com.segwanbiseo.server.domain.board.dto.request.BoardUpdateRequest;
import com.segwanbiseo.server.domain.board.dto.response.BoardDetailResponse;
import com.segwanbiseo.server.domain.board.dto.response.BoardIdResponse;
import com.segwanbiseo.server.domain.board.dto.response.BoardSummaryResponse;
import com.segwanbiseo.server.domain.board.entity.Board;
import com.segwanbiseo.server.domain.board.exception.BoardErrorCode;
import com.segwanbiseo.server.domain.board.mapper.BoardMapper;
import com.segwanbiseo.server.domain.board.repository.BoardRepository;
import com.segwanbiseo.server.global.common.response.PageResponse;
import com.segwanbiseo.server.global.exception.GeneralException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true) // 기본은 읽기 전용, 변경 메서드에만 @Transactional 을 따로 붙인다
public class BoardServiceImpl implements BoardService {

    private final BoardRepository boardRepository;
    private final BoardMapper boardMapper;

    @Override
    @Transactional
    public BoardIdResponse createBoard(BoardCreateRequest request) {
        Board board = boardRepository.save(boardMapper.toBoard(request));
        return boardMapper.toBoardIdResponse(board);
    }

    @Override
    public PageResponse<BoardSummaryResponse> getBoards(int page, int size) {
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        Page<Board> boards = boardRepository.findAllByDeletedAtIsNull(pageRequest);
        return PageResponse.of(boards, boardMapper::toBoardSummaryResponse);
    }

    @Override
    @Transactional // 조회수 증가로 엔티티가 변경되므로 쓰기 트랜잭션
    public BoardDetailResponse getBoard(Long boardId) {
        Board board = findBoard(boardId);
        board.increaseViewCount();
        return boardMapper.toBoardDetailResponse(board);
    }

    @Override
    @Transactional
    public BoardIdResponse updateBoard(Long boardId, BoardUpdateRequest request) {
        Board board = findBoard(boardId);
        board.update(request.title(), request.content()); // 더티 체킹으로 자동 UPDATE
        return boardMapper.toBoardIdResponse(board);
    }

    @Override
    @Transactional
    public void deleteBoard(Long boardId) {
        Board board = findBoard(boardId);
        board.delete(); // soft delete: deletedAt 만 기록
    }

    private Board findBoard(Long boardId) {
        return boardRepository.findByIdAndDeletedAtIsNull(boardId)
            .orElseThrow(() -> new GeneralException(BoardErrorCode.BOARD_NOT_FOUND));
    }
}
