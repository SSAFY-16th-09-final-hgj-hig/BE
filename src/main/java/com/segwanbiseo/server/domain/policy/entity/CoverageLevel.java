package com.segwanbiseo.server.domain.policy.entity;

/**
 * 관할×품목 카테고리별로 서비스가 무엇까지 제공하는지 (데이터를 믿을 수 있는지는 {@link VerificationStatus}가 따로 나타낸다)
 */
public enum CoverageLevel {
    UNSUPPORTED,      // 제공하지 않음
    GUIDE_ONLY,       // 안내 문구만
    ALLOWANCE_CHECK,  // 면세 한도 판정까지
    TAX_CALCULATION   // 예상 세액 계산까지
}
