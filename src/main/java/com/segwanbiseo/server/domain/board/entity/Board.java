package com.segwanbiseo.server.domain.board.entity;

import com.segwanbiseo.server.global.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "board")
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA 용 기본 생성자. 외부에서 new Board() 금지
public class Board extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "board_id")
    private Long id;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    // TODO: 회원 기능 추가 후 Member 연관관계(@ManyToOne)로 교체
    @Column(nullable = false, length = 30)
    private String writer;

    @Column(nullable = false)
    private long viewCount;

    @Builder
    private Board(String title, String content, String writer) {
        this.title = title;
        this.content = content;
        this.writer = writer;
        this.viewCount = 0L;
    }

    /**
     * 엔티티 값 변경은 setter 대신 의미 있는 메서드로 한다.
     * 트랜잭션 안에서 호출하면 더티 체킹으로 UPDATE 쿼리가 나간다. (save 호출 불필요)
     */
    public void update(String title, String content) {
        if (title != null) {
            this.title = title;
        }
        if (content != null) {
            this.content = content;
        }
    }

    public void increaseViewCount() {
        this.viewCount++;
    }
}
