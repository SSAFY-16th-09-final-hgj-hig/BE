package com.segwanbiseo.server.domain.recipient.entity;

import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.global.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 구매 품목을 받을 사람 (본인, 가족 등).
 * 삭제된 품목이 계속 참조하므로 soft delete 한다.
 * 이름 중복은 삭제되지 않은 수취자끼리만 검사하므로 DB unique 제약 대신 서비스에서 검증한다.
 */
@Getter
@Entity
@Table(name = "recipient")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Recipient extends BaseEntity {

    public static final String SELF_NAME = "본인";
    public static final int NAME_MAX_LENGTH = 30;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "recipient_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    // 이름이나 관계 (예: 엄마, 회사 김대리님). 1~30자, 회원 내에서 중복 불가 (삭제되지 않은 수취자 기준)
    @Column(nullable = false, length = NAME_MAX_LENGTH)
    private String name;

    // 본인 여부 (본인은 삭제 불가)
    @Column(nullable = false)
    private boolean isSelf;

    @Builder
    private Recipient(Member member, String name, boolean isSelf) {
        this.member = member;
        this.name = name;
        this.isSelf = isSelf;
    }

    public static Recipient self(Member member) {
        return Recipient.builder().member(member).name(SELF_NAME).isSelf(true).build();
    }

    /**
     * 앞뒤 공백을 없애고 가운데 공백은 한 칸으로 줄인다 (띄어쓰기 실수로 같은 사람이 나뉘지 않게)
     */
    public static String normalizeName(String name) {
        return name.strip().replaceAll("\\s+", " ");
    }

    public void rename(String name) {
        this.name = name;
    }
}
