package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

/**
 * 규칙 적용 조건의 종류. parameter 는 정책 데이터에 어떤 값이 있어야 하는지 나타낸다 (검증용).
 */
public enum ConditionType {
    MIN_AGE(Parameter.WHOLE_NUMBER),                       // number 세 이상
    MAX_AGE(Parameter.WHOLE_NUMBER),                       // number 세 이하
    MIN_YEAR_AGE(Parameter.WHOLE_NUMBER),                  // 연 나이(입국 연도 - 출생 연도) number 세 이상
    RESIDENT(Parameter.NONE),                              // 관할 거주자만
    NON_RESIDENT(Parameter.NONE),                          // 관할 비거주자만
    MIN_STAY_HOURS(Parameter.NUMBER),                      // 해외 체류 number 시간 이상
    MAX_STAY_HOURS_EXCLUSIVE(Parameter.NUMBER),            // 해외 체류 number 시간 미만
    TRANSPORT_MODE_IN(Parameter.VALUES),                   // 이동 수단이 values 중 하나
    DEPARTURE_COUNTRY_IN(Parameter.VALUES),                // 출발 국가가 values 중 하나
    DEPARTURE_COUNTRY_NOT_IN(Parameter.VALUES),            // 출발 국가가 values 에 없음
    MIN_DAYS_SINCE_LAST_EXEMPTION(Parameter.WHOLE_NUMBER); // 마지막 면세 사용 후 number 일 이상 경과

    /**
     * 조건에 필요한 값
     */
    public enum Parameter {
        NONE,          // 값 없음
        NUMBER,        // 0 이상 number
        WHOLE_NUMBER,  // 0 이상 정수 number
        VALUES         // 비어 있지 않은 values
    }

    private final Parameter parameter;

    ConditionType(Parameter parameter) {
        this.parameter = parameter;
    }

    public Parameter parameter() {
        return parameter;
    }
}
