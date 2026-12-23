package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

import java.util.List;
import java.util.Set;

/**
 * 계산에 쓰는 관할 정책 한 벌. 승인(VERIFIED)되고 시행 중인 정책만 들어온다는 전제다.
 *
 * @param jurisdictionCode 관할 코드 (KR, JP, EU ...)
 * @param memberCountries  관할에 속한 국가 (거주자 판정)
 * @param limitCurrency    금액 한도 통화 (KR: USD, JP: JPY)
 * @param taxCurrency      세금 통화 (KR: KRW)
 * @param rounding         최종 절사 규칙
 * @param deductionOrder   기본 공제 배분 순서
 */
public record PolicySnapshot(
    String jurisdictionCode,
    Set<String> memberCountries,
    String limitCurrency,
    String taxCurrency,
    RoundingRule rounding,
    DeductionOrder deductionOrder,
    List<AllowanceRule> allowanceRules,
    List<TaxStep> taxSteps,
    List<TaxAdjustment> adjustments
) {

    public PolicySnapshot {
        memberCountries = memberCountries == null ? Set.of() : Set.copyOf(memberCountries);
        allowanceRules = allowanceRules == null ? List.of() : List.copyOf(allowanceRules);
        taxSteps = taxSteps == null ? List.of() : List.copyOf(taxSteps);
        adjustments = adjustments == null ? List.of() : List.copyOf(adjustments);
    }

    /**
     * 결과를 보여줄 신고 상황. 반복 미신고는 가산을 따로 정한 관할만 포함한다
     * (정하지 않은 관할에서 가산 없는 금액을 반복 미신고 세액으로 안내하지 않도록).
     */
    public List<DeclarationScenario> scenarios() {
        boolean repeated = adjustments.stream().anyMatch(adjustment -> adjustment.type() == AdjustmentType.SURCHARGE
            && adjustment.scenarios().contains(DeclarationScenario.REPEATED_UNDECLARED));
        return repeated ? List.of(DeclarationScenario.values())
            : List.of(DeclarationScenario.SELF_REPORTED, DeclarationScenario.UNDECLARED);
    }
}
