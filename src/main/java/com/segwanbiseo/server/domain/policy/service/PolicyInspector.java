package com.segwanbiseo.server.domain.policy.service;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.policy.entity.CoverageLevel;
import com.segwanbiseo.server.domain.policy.entity.JurisdictionCoverage;
import com.segwanbiseo.server.domain.tax.calculator.TaxCalculator;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.CalculationRequest;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TravelerConditions;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ItemSelector;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 승인해도 되는 정책인지 기계적으로 확인할 수 있는 부분을 검사한다. 값이 원문과 맞는지는 사람이 확인한다.
 */
@Component
@RequiredArgsConstructor
class PolicyInspector {

    private final TaxCalculator taxCalculator;

    /**
     * 계산 엔진이 받아들이지 못하는 이유. 승인하면 그 관할의 모든 계산이 실패하므로 미리 품목 없이 계산해 본다.
     */
    Optional<String> findCalculationError(PolicySnapshot policy) {
        try {
            taxCalculator.calculate(new CalculationRequest(policy, TravelerConditions.unknown(), List.of(), null));
            return Optional.empty();
        } catch (IllegalArgumentException e) {
            return Optional.of(e.getMessage());
        }
    }

    /**
     * 정책에 있는 규칙만으로 지원 수준을 지킬 수 있는지.
     * 한도 판정에는 그 카테고리의 한도 규칙이, 세액 계산에는 세금 단계도 있어야 한다.
     */
    boolean supports(PolicySnapshot policy, Map<ItemCategory, CoverageLevel> coverages) {
        return coverages.entrySet().stream().allMatch(entry -> switch (entry.getValue()) {
            case UNSUPPORTED, GUIDE_ONLY -> true;
            case ALLOWANCE_CHECK -> hasRule(policy, entry.getKey());
            case TAX_CALCULATION -> hasRule(policy, entry.getKey())
                && covers(policy.taxSteps().stream().map(TaxStep::selector), entry.getKey());
        });
    }

    private static boolean hasRule(PolicySnapshot policy, ItemCategory category) {
        return covers(policy.allowanceRules().stream().map(AllowanceRule::selector), category);
    }

    private static boolean covers(Stream<ItemSelector> selectors, ItemCategory category) {
        return selectors.anyMatch(selector -> selector.categories().isEmpty()
            || selector.categories().contains(category));
    }

    /**
     * 모든 카테고리의 현재 지원 수준 (등록되지 않았으면 미지원)
     */
    static Map<ItemCategory, CoverageLevel> levels(List<JurisdictionCoverage> coverages) {
        Map<ItemCategory, CoverageLevel> levels = new EnumMap<>(ItemCategory.class);
        for (ItemCategory category : ItemCategory.values()) {
            levels.put(category, CoverageLevel.UNSUPPORTED);
        }
        coverages.forEach(coverage -> levels.put(coverage.getCategory(), coverage.getLevel()));
        return levels;
    }
}
