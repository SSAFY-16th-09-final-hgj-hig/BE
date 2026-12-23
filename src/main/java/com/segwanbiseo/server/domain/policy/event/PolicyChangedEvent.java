package com.segwanbiseo.server.domain.policy.event;

/**
 * 계산에 쓰는 정책(관할, 지원 수준, 승인된 버전)이 바뀌었음을 알린다. 커밋된 뒤 정책 캐시를 비운다.
 */
public record PolicyChangedEvent() {
}
