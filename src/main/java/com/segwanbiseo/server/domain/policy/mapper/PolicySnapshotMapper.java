package com.segwanbiseo.server.domain.policy.mapper;

import com.segwanbiseo.server.domain.policy.entity.CustomsJurisdiction;
import com.segwanbiseo.server.domain.policy.entity.PolicyVersion;
import com.segwanbiseo.server.domain.policy.entity.rule.PolicyAllowanceLimit;
import com.segwanbiseo.server.domain.policy.entity.rule.PolicyAllowanceRule;
import com.segwanbiseo.server.domain.policy.entity.rule.PolicyItemSelector;
import com.segwanbiseo.server.domain.policy.entity.rule.PolicyLimitEquivalence;
import com.segwanbiseo.server.domain.policy.entity.rule.PolicyRuleCondition;
import com.segwanbiseo.server.domain.policy.entity.rule.PolicyTaxAdjustment;
import com.segwanbiseo.server.domain.policy.entity.rule.PolicyTaxStep;
import com.segwanbiseo.server.domain.policy.entity.rule.PolicyTaxTier;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceLimit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Equivalence;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ItemSelector;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RuleCondition;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxAdjustment;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxTier;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 정책 엔티티와 계산 엔진 입력(PolicySnapshot) 사이의 변환. 값·단위·순서를 바꾸지 않고 그대로 옮긴다.
 */
@Component
public class PolicySnapshotMapper {

    /**
     * 정책 버전 -> 엔진 입력
     *
     * @param memberCountries 관할에 속한 국가 코드 (거주자 판정용)
     */
    public PolicySnapshot toSnapshot(PolicyVersion version, Collection<String> memberCountries) {
        CustomsJurisdiction jurisdiction = version.getJurisdiction();
        return new PolicySnapshot(
            jurisdiction.getCode(),
            Set.copyOf(memberCountries),
            jurisdiction.getLimitCurrency(),
            jurisdiction.getTaxCurrency(),
            jurisdiction.roundingRule(),
            version.getDeductionOrder(),
            version.getAllowanceRules().stream().map(this::toRule).toList(),
            version.getTaxSteps().stream().map(this::toStep).toList(),
            version.getAdjustments().stream().map(this::toAdjustment).toList());
    }

    /**
     * 엔진 입력의 규칙·세금 단계·조정을 정책 버전에 추가한다. 관할 단위 값의 일치 여부는 호출하는 쪽에서 확인한다.
     */
    public void addRules(PolicyVersion version, PolicySnapshot snapshot) {
        snapshot.allowanceRules().forEach(rule -> addRule(version, rule));
        snapshot.taxSteps().forEach(step -> addStep(version, step));
        snapshot.adjustments().forEach(adjustment -> addAdjustment(version, adjustment));
    }

    // ---- 엔티티 -> 엔진 입력 ----

    private AllowanceRule toRule(PolicyAllowanceRule rule) {
        return new AllowanceRule(
            rule.getCode(),
            rule.getRuleOrder(),
            toSelector(rule.getSelector()),
            rule.getLimits().stream().map(this::toLimit).toList(),
            rule.getScope(),
            rule.getComparison(),
            rule.getMode(),
            rule.getOnExcess(),
            rule.getOnIneligible(),
            rule.getConditions().stream().map(this::toCondition).toList(),
            rule.getExclusiveGroup());
    }

    private AllowanceLimit toLimit(PolicyAllowanceLimit limit) {
        Map<String, Equivalence> equivalences = new LinkedHashMap<>();
        for (PolicyLimitEquivalence equivalence : limit.getEquivalences()) {
            equivalences.put(equivalence.getSubcategory(),
                new Equivalence(equivalence.getBasis(), equivalence.getFactor()));
        }
        return new AllowanceLimit(limit.getUnit(), limit.getLimitValue(), limit.getUnitSize(), equivalences);
    }

    private RuleCondition toCondition(PolicyRuleCondition condition) {
        return new RuleCondition(condition.getType(), condition.getConditionNumber(),
            condition.getConditionValues());
    }

    private TaxStep toStep(PolicyTaxStep step) {
        List<TaxTier> tiers = step.getTiers().stream().map(this::toTier).toList();
        return new TaxStep(step.getComponent(), step.getStepOrder(), toSelector(step.getSelector()), step.getType(),
            step.getBaseRefs(), step.getRate(), tiers, step.getTierScope(), step.getAmountPerUnit(),
            step.getUnitBasis(), step.getPerQuantity(), step.getMaxUnitValue());
    }

    private TaxTier toTier(PolicyTaxTier tier) {
        return new TaxTier(tier.getUpTo(), tier.getRate());
    }

    private TaxAdjustment toAdjustment(PolicyTaxAdjustment adjustment) {
        return new TaxAdjustment(adjustment.getCode(), adjustment.getAdjustmentOrder(), adjustment.getScenarios(),
            adjustment.getType(), adjustment.getBaseRefs(), adjustment.getRate(), adjustment.getCap(),
            adjustment.getThreshold(), adjustment.getAdjustmentStage());
    }

    /**
     * 선택자 컬럼이 모두 비어 있으면 JPA 가 null 로 읽는다 -> "모든 품목"
     */
    private ItemSelector toSelector(PolicyItemSelector selector) {
        if (selector == null) {
            return ItemSelector.all();
        }
        return new ItemSelector(selector.getCategories(), selector.getSubcategories(), selector.getTaxClasses(),
            selector.getAlcoholAbovePercent());
    }

    // ---- 엔진 입력 -> 엔티티 ----

    private void addRule(PolicyVersion version, AllowanceRule source) {
        PolicyAllowanceRule rule = PolicyAllowanceRule.builder()
            .policyVersion(version)
            .code(source.code())
            .ruleOrder(source.order())
            .selector(toEntitySelector(source.selector()))
            .scope(source.scope())
            .comparison(source.comparison())
            .mode(source.mode())
            .onExcess(source.onExcess())
            .onIneligible(source.onIneligible())
            .exclusiveGroup(source.exclusiveGroup())
            .build();
        version.addAllowanceRule(rule);
        for (AllowanceLimit limit : source.limits()) {
            PolicyAllowanceLimit entity = rule.addLimit(PolicyAllowanceLimit.builder()
                .unit(limit.unit())
                .limitValue(limit.value())
                .unitSize(limit.unitSize()));
            limit.equivalences().forEach((subcategory, equivalence) ->
                entity.addEquivalence(subcategory, equivalence.basis(), equivalence.factor()));
        }
        for (RuleCondition condition : source.conditions()) {
            rule.addCondition(PolicyRuleCondition.builder()
                .type(condition.type())
                .conditionNumber(condition.number())
                .conditionValues(condition.values()));
        }
    }

    private void addStep(PolicyVersion version, TaxStep source) {
        PolicyTaxStep step = PolicyTaxStep.builder()
            .policyVersion(version)
            .component(source.component())
            .stepOrder(source.order())
            .selector(toEntitySelector(source.selector()))
            .type(source.type())
            .baseRefs(source.baseRefs())
            .rate(source.rate())
            .tierScope(source.tierScope())
            .amountPerUnit(source.amountPerUnit())
            .unitBasis(source.unitBasis())
            .perQuantity(source.perQuantity())
            .maxUnitValue(source.maxUnitValue())
            .build();
        version.addTaxStep(step);
        source.tiers().forEach(tier -> step.addTier(tier.upTo(), tier.rate()));
    }

    private void addAdjustment(PolicyVersion version, TaxAdjustment source) {
        version.addAdjustment(PolicyTaxAdjustment.builder()
            .policyVersion(version)
            .code(source.code())
            .adjustmentOrder(source.order())
            .scenarios(source.scenarios())
            .type(source.type())
            .baseRefs(source.baseRefs())
            .rate(source.rate())
            .cap(source.cap())
            .threshold(source.threshold())
            .adjustmentStage(source.stage())
            .build());
    }

    private PolicyItemSelector toEntitySelector(ItemSelector selector) {
        return new PolicyItemSelector(selector.categories(), selector.subcategories(), selector.taxClasses(),
            selector.alcoholAbovePercent());
    }
}
