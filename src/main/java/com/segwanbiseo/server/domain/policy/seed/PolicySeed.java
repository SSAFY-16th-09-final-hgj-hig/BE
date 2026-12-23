package com.segwanbiseo.server.domain.policy.seed;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.policy.entity.CoverageLevel;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeductionOrder;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RoundingRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxAdjustment;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 공식 원문과 대조해 코드로 등록하는 정책 한 벌 (resources/policy/*.json).
 * 이미 배포한 파일은 고치지 않는다. 값이 바뀌면 새 key 의 파일을 추가한다 (이전 버전은 이력으로 남는다).
 *
 * @param key        등록 키. 이미 등록한 키는 다시 등록하지 않는다
 * @param verifiedOn 원문과 대조한 날
 * @param note       승인 근거 메모
 * @param sources    근거가 된 공식 원문
 */
public record PolicySeed(
    String key,
    LocalDate effectiveFrom,
    LocalDate effectiveTo,
    LocalDate verifiedOn,
    String note,
    Jurisdiction jurisdiction,
    Map<ItemCategory, CoverageLevel> coverage,
    DeductionOrder deductionOrder,
    List<Source> sources,
    List<AllowanceRule> allowanceRules,
    List<TaxStep> taxSteps,
    List<TaxAdjustment> adjustments
) {

    public record Jurisdiction(
        String code,
        String name,
        Set<String> countries,
        String limitCurrency,
        String taxCurrency,
        RoundingRule rounding
    ) {
    }

    public record Source(String title, String url, String citation) {
    }

    /**
     * 계산 엔진 입력
     */
    public PolicySnapshot toSnapshot() {
        return new PolicySnapshot(jurisdiction.code(), jurisdiction.countries(), jurisdiction.limitCurrency(),
            jurisdiction.taxCurrency(), jurisdiction.rounding(), deductionOrder, allowanceRules, taxSteps,
            adjustments);
    }
}
