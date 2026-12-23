package com.segwanbiseo.server.domain.tax.dto.response;

/**
 * 계산을 할 수 있었는지. AVAILABLE 이 아니면 결과 목록은 비어 있다.
 */
public enum CalculationStatus {
    AVAILABLE,                   // 계산함
    ENTRY_COUNTRY_REQUIRED,      // 입국 국가를 몰라 관할을 정할 수 없음
    JURISDICTION_NOT_SUPPORTED,  // 등록되지 않은 관할
    POLICY_NOT_AVAILABLE         // 입국일에 시행 중인 승인된 정책이 없음
}
