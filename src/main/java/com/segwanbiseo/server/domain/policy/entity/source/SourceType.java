package com.segwanbiseo.server.domain.policy.entity.source;

/**
 * 정책 데이터 출처 종류. 공식 원문만 승인 근거가 될 수 있고, 외부 데이터셋은 참고·비교용이다.
 */
public enum SourceType {
    OFFICIAL,   // 각국 법령·고시·세관 공식 안내
    GAB,        // Global Allowance Base (외부 데이터셋)
    VISAMUNDI;  // data.gouv.fr "Franchises douanières par pays" (외부 데이터셋)

    public boolean isOfficial() {
        return this == OFFICIAL;
    }
}
