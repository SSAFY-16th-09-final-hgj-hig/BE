package com.segwanbiseo.server.domain.receipt.storage;

// 영수증 이미지 저장소 (임시로 서버 폴더에 저장, 나중에 S3 구현)
public interface ReceiptImageStorage {  // 서비스는 저장 키만 들고 있고, 어디에 저장되는지는 모른다.
    /**
     * @param key 저장 키. {회원}/{여행}/{UUID}
     */
    void save(String key, byte[] content);

    byte[] load(String key);

    /**
     * 이미 없는 이미지를 지워도 예외를 던지지 않는다
     */
    void delete(String key);
}
