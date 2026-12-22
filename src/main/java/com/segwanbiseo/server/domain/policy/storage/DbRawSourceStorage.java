package com.segwanbiseo.server.domain.policy.storage;

import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 원본 내용을 DB 컬럼에 저장하는 구현 (초기 구현)
 */
@Component
@RequiredArgsConstructor
class DbRawSourceStorage implements RawSourceStorage {

    private static final String KEY_PREFIX = "db:";

    private final RawSourceContentRepository repository;

    @Override
    @Transactional
    public String save(byte[] content) {
        String key = KEY_PREFIX + UUID.randomUUID();
        repository.save(new RawSourceContent(key, content.clone()));
        return key;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<byte[]> load(String storageKey) {
        return repository.findById(storageKey).map(content -> content.getContent().clone());
    }
}
