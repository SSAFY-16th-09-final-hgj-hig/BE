package com.segwanbiseo.server.domain.policy.entity;


/**
 * 정책 버전에 관리자가 한 일
 */
public enum PolicyAuditAction {
    SOURCE_ADDED,      // 공식 원문 출처 추가
    REVIEW_REQUESTED,  // 검토 요청
    APPROVED,          // 승인
    REJECTED,          // 반려
    EXPIRED,           // 사용 중지 (같은 날 시작하는 새 버전의 승인으로 대체된 경우 포함)
    PERIOD_CLOSED,     // 새 버전 승인으로 시행 종료일 변경
    COVERAGE_CHANGED   // 카테고리 지원 수준 변경
}
