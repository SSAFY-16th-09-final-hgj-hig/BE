package com.segwanbiseo.server.domain.tax.calculator;

import com.segwanbiseo.server.domain.tax.calculator.dto.input.CalculationRequest;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TransportMode;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AdjustmentStage;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AdjustmentType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceLimit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceUnit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ConditionType;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RuleCondition;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxAdjustment;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxTier;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxationMode;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TierScope;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 계산 전에 정책과 입력이 계산 가능한 형태인지 검사한다. 정책 데이터 오류는 사용자 입력 오류가 아니므로
 * 발견한 문제를 모두 모아 IllegalArgumentException 으로 알린다.
 */
class PolicyValidator {

    private final EngineCapabilities capabilities;

    PolicyValidator(EngineCapabilities capabilities) {
        this.capabilities = capabilities;
    }

    void validate(CalculationRequest request) {
        List<String> errors = new ArrayList<>();
        PolicySnapshot policy = request.policy();
        if (policy == null) {
            throw new IllegalArgumentException("정책이 없습니다.");
        }
        require(errors, policy.jurisdictionCode() != null, "관할 코드가 없습니다.");
        require(errors, policy.limitCurrency() != null, "한도 통화가 없습니다.");
        require(errors, policy.taxCurrency() != null, "세금 통화가 없습니다.");
        require(errors, policy.rounding() != null && policy.rounding().mode() != null, "절사 규칙이 없습니다.");
        require(errors, policy.deductionOrder() != null, "공제 배분 순서가 없습니다.");
        policy.allowanceRules().forEach(rule -> validateRule(rule, policy, errors));
        validateExclusiveGroups(policy.allowanceRules(), errors);
        Map<String, Integer> componentOrders = validateSteps(policy.taxSteps(), errors);
        policy.adjustments().forEach(adjustment -> validateAdjustment(adjustment, componentOrders, errors));
        validateItems(request, errors);
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException("정책 검증 실패: " + String.join(" / ", errors));
        }
    }

    private void validateRule(AllowanceRule rule, PolicySnapshot policy, List<String> errors) {
        String name = "규칙 " + rule.code();
        require(errors, rule.code() != null && !rule.code().isBlank(), "규칙 코드가 없습니다.");
        require(errors, rule.selector() != null, name + ": 선택자가 없습니다.");
        require(errors, rule.scope() != null && rule.comparison() != null && rule.mode() != null
            && rule.onExcess() != null && rule.onIneligible() != null, name + ": 필수 속성이 없습니다.");
        require(errors, !rule.limits().isEmpty(), name + ": 한도가 없습니다.");
        require(errors, rule.mode() == null || capabilities.modes().contains(rule.mode()),
            name + ": 지원하지 않는 과세 방식 " + rule.mode());
        require(errors, rule.mode() != TaxationMode.EXCESS_ONLY || rule.limits().size() == 1,
            name + ": 초과분 과세는 한도가 하나여야 합니다.");
        for (AllowanceLimit limit : rule.limits()) {
            require(errors, limit.unit() != null && limit.value() != null && limit.value().signum() >= 0,
                name + ": 한도 값이 올바르지 않습니다.");
            if (limit.unit() != null && limit.unit().requiresUnitSize()) {
                require(errors, limit.unitSize() != null && limit.unitSize().signum() > 0,
                    name + ": " + limit.unit() + " 한도에는 기준 크기(ml)가 필요합니다.");
            }
            if (limit.unit() == AllowanceUnit.EQUIVALENT) {
                require(errors, !limit.equivalences().isEmpty(), name + ": 환산 단위 한도에는 환산 기준이 필요합니다.");
            }
        }
        for (RuleCondition condition : rule.conditions()) {
            require(errors, condition.type() != null && capabilities.conditions().contains(condition.type()),
                name + ": 지원하지 않는 조건 " + condition.type());
            if (condition.type() != null) {
                validateCondition(condition, policy, name, errors);
            }
        }
    }

    /**
     * 하나만 쓸 수 있는 규칙은 한 번에 비교하므로 적용 순서가 같아야 하고, 계산을 끝내는 과세 방식은 섞을 수 없다.
     */
    private static void validateExclusiveGroups(List<AllowanceRule> rules, List<String> errors) {
        Map<String, Integer> orders = new HashMap<>();
        for (AllowanceRule rule : rules) {
            String group = rule.exclusiveGroup();
            if (group == null) {
                continue;
            }
            Integer order = orders.putIfAbsent(group, rule.order());
            require(errors, order == null || order == rule.order(),
                "규칙 " + rule.code() + ": 묶음 " + group + " 의 규칙은 적용 순서가 같아야 합니다.");
            require(errors, rule.mode() != TaxationMode.ALL_FULL,
                "규칙 " + rule.code() + ": 하나만 쓰는 규칙에는 ALL_FULL 을 쓸 수 없습니다.");
        }
    }

    /**
     * 조건 종류가 요구하는 값이 정책 데이터에 있는지 검사한다. 거주자 판정에는 관할 소속 국가가 필요하다.
     */
    private static void validateCondition(RuleCondition condition, PolicySnapshot policy, String name,
                                          List<String> errors) {
        String label = name + ": 조건 " + condition.type();
        BigDecimal number = condition.number();
        switch (condition.type().parameter()) {
            case NUMBER -> require(errors, number != null && number.signum() >= 0, label + " 에는 0 이상의 숫자가 필요합니다.");
            case WHOLE_NUMBER -> require(errors, number != null && number.signum() >= 0 && isWhole(number),
                label + " 에는 0 이상의 정수가 필요합니다.");
            case VALUES -> require(errors, !condition.values().isEmpty(), label + " 에는 값 목록이 필요합니다.");
            case NONE -> { }
        }
        if (condition.type() == ConditionType.TRANSPORT_MODE_IN) {
            Set<String> modes = Arrays.stream(TransportMode.values()).map(Enum::name).collect(Collectors.toSet());
            require(errors, modes.containsAll(condition.values()), label + " 에 알 수 없는 이동 수단이 있습니다.");
        }
        if (condition.type() == ConditionType.RESIDENT || condition.type() == ConditionType.NON_RESIDENT) {
            require(errors, !policy.memberCountries().isEmpty(), label + " 에는 관할 소속 국가가 필요합니다.");
        }
    }

    private static boolean isWhole(BigDecimal number) {
        return number.stripTrailingZeros().scale() <= 0;
    }

    private Map<String, Integer> validateSteps(List<TaxStep> steps, List<String> errors) {
        Map<String, Integer> componentOrders = new HashMap<>();
        for (TaxStep step : steps) {
            componentOrders.merge(step.component(), step.order(), Math::min);
        }
        for (TaxStep step : steps) {
            String name = "세금 단계 " + step.component();
            require(errors, step.component() != null && !step.component().isBlank()
                && !TaxStep.BASE.equals(step.component()) && !TaxAdjustment.TOTAL.equals(step.component()),
                "세금 항목 이름이 올바르지 않습니다: " + step.component());
            require(errors, step.selector() != null && step.type() != null, name + ": 선택자·계산 방식이 없습니다.");
            if (step.type() == null) {
                continue;
            }
            require(errors, capabilities.stepTypes().contains(step.type()), name + ": 지원하지 않는 계산 방식 " + step.type());
            switch (step.type()) {
                case RATE -> require(errors, step.rate() != null, name + ": 세율이 없습니다.");
                case TIERED -> {
                    validateTiers(step.tiers(), name, errors);
                    require(errors, step.tierScope() != TierScope.UNIT || step.baseRefs().equals(List.of(TaxStep.BASE)),
                        name + ": 물품별 구간 세율의 기준은 과세 대상 금액(BASE)이어야 합니다.");
                }
                case PER_UNIT -> require(errors, step.amountPerUnit() != null && step.unitBasis() != null
                    && step.perQuantity() != null && step.perQuantity().signum() > 0, name + ": 단위당 정액 설정이 없습니다.");
            }
            require(errors, step.maxUnitValue() == null || step.maxUnitValue().signum() > 0,
                name + ": 물품 1개 가격 상한은 0보다 커야 합니다.");
            for (String ref : step.baseRefs()) {
                Integer refOrder = componentOrders.get(ref);
                require(errors, TaxStep.BASE.equals(ref) || (refOrder != null && refOrder < step.order()),
                    name + ": 기준 항목 " + ref + " 는 앞 단계에 있어야 합니다.");
            }
        }
        return componentOrders;
    }

    private void validateTiers(List<TaxTier> tiers, String name, List<String> errors) {
        require(errors, !tiers.isEmpty(), name + ": 구간이 없습니다.");
        BigDecimal previous = BigDecimal.ZERO;
        for (int i = 0; i < tiers.size(); i++) {
            TaxTier tier = tiers.get(i);
            require(errors, tier.rate() != null, name + ": 구간 세율이 없습니다.");
            if (tier.upTo() == null) {
                require(errors, i == tiers.size() - 1, name + ": 끝 구간(upTo 없음)은 마지막이어야 합니다.");
                continue;
            }
            require(errors, tier.upTo().compareTo(previous) > 0, name + ": 구간 경계는 오름차순이어야 합니다.");
            previous = tier.upTo();
        }
    }

    private void validateAdjustment(TaxAdjustment adjustment, Map<String, Integer> components, List<String> errors) {
        String name = "조정 " + adjustment.code();
        require(errors, adjustment.type() != null, name + ": 조정 방식이 없습니다.");
        require(errors, !adjustment.scenarios().isEmpty(), name + ": 적용 신고 상황이 없습니다.");
        if (adjustment.type() != null) {
            require(errors, capabilities.adjustmentTypes().contains(adjustment.type()),
                name + ": 지원하지 않는 조정 방식 " + adjustment.type());
            switch (adjustment.type()) {
                case REDUCTION, SURCHARGE -> require(errors, adjustment.rate() != null, name + ": 비율이 없습니다.");
                case WAIVE_BELOW -> require(errors, adjustment.threshold() != null, name + ": 기준 금액이 없습니다.");
            }
        }
        if (adjustment.stage() == AdjustmentStage.BEFORE_NEXT_TAXES) {
            require(errors, adjustment.type() == AdjustmentType.REDUCTION
                && !adjustment.baseRefs().contains(TaxAdjustment.TOTAL),
                name + ": 다음 세금 계산 전에는 특정 세금 항목의 감면만 적용할 수 있습니다.");
        }
        for (String ref : adjustment.baseRefs()) {
            require(errors, TaxAdjustment.TOTAL.equals(ref) || components.containsKey(ref),
                name + ": 없는 세금 항목 " + ref);
        }
    }

    private void validateItems(CalculationRequest request, List<String> errors) {
        Set<Long> ids = new HashSet<>();
        for (TaxableItem item : request.items()) {
            String name = "품목 " + item.itemId();
            require(errors, item.itemId() != null && ids.add(item.itemId()), name + ": 품목 ID가 없거나 중복입니다.");
            require(errors, item.recipientId() != null, name + ": 수취자가 없습니다.");
            require(errors, item.category() != null, name + ": 카테고리가 없습니다.");
            require(errors, item.quantity() >= 1, name + ": 수량은 1 이상이어야 합니다.");
            require(errors, item.limitValue() != null && item.limitValue().signum() >= 0
                && item.taxValue() != null && item.taxValue().signum() >= 0, name + ": 금액이 올바르지 않습니다.");
        }
        require(errors, request.items().isEmpty() || request.selfRecipientId() != null, "본인 수취자 ID가 없습니다.");
    }

    private static void require(List<String> errors, boolean condition, String message) {
        if (!condition) {
            errors.add(message);
        }
    }
}
