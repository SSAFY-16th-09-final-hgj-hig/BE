package com.segwanbiseo.server.domain.board.repository;

import com.segwanbiseo.server.domain.board.entity.Board;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BoardRepository extends JpaRepository<Board, Long> {

    // soft delete 된 게시글은 조회에서 제외 (쿼리 메서드 이름으로 조건 생성)
    Optional<Board> findByIdAndDeletedAtIsNull(Long id);

    Page<Board> findAllByDeletedAtIsNull(Pageable pageable);
}
