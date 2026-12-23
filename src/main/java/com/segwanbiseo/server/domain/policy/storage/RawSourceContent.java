package com.segwanbiseo.server.domain.policy.storage;

import com.segwanbiseo.server.global.common.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * DB 저장소 구현이 쓰는 원본 내용 테이블. S3 로 바꾸면 이 테이블은 쓰지 않는다.
 */
@Getter
@Entity
@Table(name = "raw_source_content")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class RawSourceContent extends BaseTimeEntity {

    @Id
    @Column(name = "storage_key", length = 100)
    private String storageKey;

    // 길이를 지정하지 않으면 MySQL 에서 TINYBLOB(최대 255 바이트)이 되어 원문을 저장할 수 없다
    @Lob
    @Column(nullable = false, length = RawSourceStorage.MAX_CONTENT_BYTES)
    private byte[] content;

    RawSourceContent(String storageKey, byte[] content) {
        this.storageKey = storageKey;
        this.content = content;
    }
}
