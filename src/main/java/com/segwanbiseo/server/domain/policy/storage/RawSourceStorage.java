package com.segwanbiseo.server.domain.policy.storage;

import java.util.Optional;

/**
 * 외부 원본(JSON/CSV/HTML) 내용 저장소. 처음에는 DB 에 저장하고, 나중에 S3 구현으로 바꿀 수 있다.
 * 서비스는 저장 키만 들고 있고, 어디에 저장되는지는 모른다.
 */
public interface RawSourceStorage {

    /**
     * 보관할 수 있는 원본 최대 크기 (10 MiB). 공식 사이트 HTML·PDF·CSV 는 보통 수십 KB ~ 수 MB 다.
     * DB 구현은 이 크기에 맞춰 MySQL MEDIUMBLOB(최대 16 MiB) 컬럼을 쓴다.
     */
    int MAX_CONTENT_BYTES = 10 * 1024 * 1024;

    /**
     * 내용을 저장하고 다시 읽을 때 쓸 키를 돌려준다
     */
    String save(byte[] content);

    Optional<byte[]> load(String storageKey);
}
