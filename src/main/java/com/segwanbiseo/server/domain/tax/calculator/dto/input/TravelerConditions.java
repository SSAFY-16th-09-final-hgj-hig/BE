package com.segwanbiseo.server.domain.tax.calculator.dto.input;

import java.math.BigDecimal;

/**
 * 실제로 물품을 휴대해 입국하는 여행자의 조건 (수취자와 다르다).
 * 모르는 값은 null 이며, 그 값이 필요한 규칙은 판정 불가(INDETERMINATE)가 된다.
 *
 * @param ageYears               입국일 기준 만 나이
 * @param yearAge                입국 연도 - 출생 연도 (연 나이. 생일과 무관하게 그해 1월 1일에 바뀐다)
 * @param residenceCountry       거주 국가 (ISO 3166-1 alpha-2)
 * @param entryCountry           입국 국가
 * @param departureCountry       출발 국가
 * @param minStayHours           해외 체류 시간 하한 (날짜만 알면 구간으로 들어온다)
 * @param maxStayHours           해외 체류 시간 상한
 * @param transportMode          이동 수단
 * @param daysSinceLastExemption 마지막 면세 사용 후 경과 일수
 */
public record TravelerConditions(
    Integer ageYears,
    Integer yearAge,
    String residenceCountry,
    String entryCountry,
    String departureCountry,
    BigDecimal minStayHours,
    BigDecimal maxStayHours,
    TransportMode transportMode,
    Integer daysSinceLastExemption
) {

    public static TravelerConditions unknown() {
        return new TravelerConditions(null, null, null, null, null, null, null, null, null);
    }
}
