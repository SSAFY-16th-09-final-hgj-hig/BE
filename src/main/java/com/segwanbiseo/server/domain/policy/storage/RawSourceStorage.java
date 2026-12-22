package com.segwanbiseo.server.domain.policy.storage;

import java.util.Optional;

/**
 * 외부 원본(JSON/CSV/HTML) 내용 저장소. 처음에는 DB 에 저장하고, 나중에 S3 구현으로 바꿀 수 있다.
 * 서비스는 저장 키만 들고 있고, 어디에 저장되는지는 모른다.
 */
public interface RawSourceStorage {

    /**
     * 내용을 저장하고 다시 읽을 때 쓸 키를 돌려준다
     */
    String save(byte[] content);

    Optional<byte[]> load(String storageKey);
}
