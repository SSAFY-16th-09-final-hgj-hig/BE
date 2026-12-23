package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

import java.util.List;

/**
 * 면세 한도 규칙. order 가 작은 규칙부터 아직 면세·과세가 정해지지 않은 물품에 적용한다.
 *
 * @param code         규칙 코드 (결과 표시용)
 * @param order        적용 순서 (소액 면세 -> 별도 한도 -> 기본 한도 순으로 낮은 값)
 * @param selector     적용 품목
 * @param limits       한도 목록 (AND)
 * @param scope        사용량 집계 범위
 * @param comparison   이내 판정 연산자
 * @param mode         초과 시 과세 범위
 * @param onExcess     면세되지 않은 물품을 넘기는 곳
 * @param onIneligible 조건을 만족하지 못했을 때 해당 물품을 넘기는 곳 (예: 한국 19세 미만 주류 -> TAXABLE)
 * @param conditions   적용 조건 (AND)
 * @param exclusiveGroup 같은 값을 가진 규칙 중 하나만 면세에 쓴다 (예: 한국 담배는 여러 종류를 사도 한 종류만 면세).
 *                       여행자에게 가장 유리한 규칙을 고른다. 없으면 null
 */
public record AllowanceRule(
    String code,
    int order,
    ItemSelector selector,
    List<AllowanceLimit> limits,
    AggregationScope scope,
    Comparison comparison,
    TaxationMode mode,
    Disposition onExcess,
    Disposition onIneligible,
    List<RuleCondition> conditions,
    String exclusiveGroup
) {

    public AllowanceRule {
        limits = limits == null ? List.of() : List.copyOf(limits);
        conditions = conditions == null ? List.of() : List.copyOf(conditions);
    }

    public AllowanceRule(String code, int order, ItemSelector selector, List<AllowanceLimit> limits,
                         AggregationScope scope, Comparison comparison, TaxationMode mode, Disposition onExcess,
                         Disposition onIneligible, List<RuleCondition> conditions) {
        this(code, order, selector, limits, scope, comparison, mode, onExcess, onIneligible, conditions, null);
    }

    public AllowanceRule withExclusiveGroup(String value) {
        return new AllowanceRule(code, order, selector, limits, scope, comparison, mode, onExcess, onIneligible,
            conditions, value);
    }
}
