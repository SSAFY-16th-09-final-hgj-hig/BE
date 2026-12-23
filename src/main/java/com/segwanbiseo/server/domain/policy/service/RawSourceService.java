package com.segwanbiseo.server.domain.policy.service;

import com.segwanbiseo.server.domain.policy.entity.source.RawSourceSnapshot;
import com.segwanbiseo.server.domain.policy.entity.source.SourceType;
import com.segwanbiseo.server.domain.policy.exception.PolicyErrorCode;
import com.segwanbiseo.server.domain.policy.repository.RawSourceSnapshotRepository;
import com.segwanbiseo.server.domain.policy.storage.RawSourceStorage;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 외부 원본 보관. 수집 배치(GAB, Visamundi)와 공식 원문 등록에서 쓴다. 저장 위치는 RawSourceStorage 가 정한다.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class RawSourceService {

    private final RawSourceSnapshotRepository snapshotRepository;
    private final RawSourceStorage storage;

    /**
     * 원본을 보관한다. 같은 URL 에서 같은 내용(해시)을 이미 보관했다면 새로 저장하지 않고 기존 것을 돌려준다.
     * 최대 크기를 넘으면 저장하지 않고 오류를 낸다 (DB 에서 잘리거나 실패하기 전에 막는다).
     */
    public RawSourceSnapshot capture(SourceType sourceType, String url, String contentType, byte[] content,
                                     LocalDateTime fetchedAt) {
        if (content.length > RawSourceStorage.MAX_CONTENT_BYTES) {
            throw new GeneralException(PolicyErrorCode.RAW_SOURCE_TOO_LARGE);
        }
        String hash = sha256(content);
        return snapshotRepository.findFirstByUrlAndContentHashOrderByIdAsc(url, hash)
            .orElseGet(() -> snapshotRepository.save(RawSourceSnapshot.builder()
                .sourceType(sourceType)
                .url(url)
                .contentType(contentType)
                .contentHash(hash)
                .sizeBytes(content.length)
                .storageKey(storage.save(content))
                .fetchedAt(fetchedAt)
                .build()));
    }

    @Transactional(readOnly = true)
    public byte[] readContent(RawSourceSnapshot snapshot) {
        return storage.load(snapshot.getStorageKey())
            .orElseThrow(() -> new GeneralException(PolicyErrorCode.RAW_SOURCE_NOT_FOUND));
    }

    static String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 을 쓸 수 없습니다.", e);
        }
    }
}
