package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

/**
 * 규칙 적용 조건의 종류
 */
public enum ConditionType {
    MIN_AGE,                         // number 세 이상
    MAX_AGE,                         // number 세 이하
    RESIDENT,                        // 관할 거주자만
    NON_RESIDENT,                    // 관할 비거주자만
    MIN_STAY_HOURS,                  // 해외 체류 number 시간 이상
    MAX_STAY_HOURS_EXCLUSIVE,        // 해외 체류 number 시간 미만
    TRANSPORT_MODE_IN,               // 이동 수단이 values 중 하나
    DEPARTURE_COUNTRY_IN,            // 출발 국가가 values 중 하나
    DEPARTURE_COUNTRY_NOT_IN,        // 출발 국가가 values 에 없음
    MIN_DAYS_SINCE_LAST_EXEMPTION    // 마지막 면세 사용 후 number 일 이상 경과
}
