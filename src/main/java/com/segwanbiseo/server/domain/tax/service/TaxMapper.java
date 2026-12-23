package com.segwanbiseo.server.domain.tax.service;

import com.segwanbiseo.server.domain.exchange.dto.response.ExchangeRateResponse;
import com.segwanbiseo.server.domain.item.entity.PurchaseItem;
import com.segwanbiseo.server.domain.policy.entity.CoverageLevel;
import com.segwanbiseo.server.domain.policy.entity.CustomsJurisdiction;
import com.segwanbiseo.server.domain.policy.entity.PolicyVersion;
import com.segwanbiseo.server.domain.policy.entity.source.PolicySource;
import com.segwanbiseo.server.domain.recipient.entity.Recipient;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ItemSelector;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ItemAssessment;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RecipientShare;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleEvaluation;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ScenarioSplit;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ScenarioTax;
import com.segwanbiseo.server.domain.tax.dto.response.AllowanceResponse;
import com.segwanbiseo.server.domain.tax.dto.response.CalculationBasisResponse;
import com.segwanbiseo.server.domain.tax.dto.response.CalculationBasisResponse.JurisdictionResponse;
import com.segwanbiseo.server.domain.tax.dto.response.NoticeResponse;
import com.segwanbiseo.server.domain.tax.dto.response.PolicyResponse;
import com.segwanbiseo.server.domain.tax.dto.response.TaxEstimateResponse;
import com.segwanbiseo.server.domain.tax.dto.response.TaxSplitResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * 계산 결과 -> 응답. 금액은 통화의 소수 자릿수로 반올림해 보여준다 (KRW 는 원 단위, USD 는 센트).
 */
@Component
class TaxMapper {

    static final String DISCLAIMER = "참고용 예상 금액입니다. 실제 면세 여부와 세액은 세관 신고 시 결정됩니다.";

    AllowanceResponse toAllowance(TripTaxResult result) {
        CalculationBasisResponse basis = toBasis(result, TaxNotices.forAllowance(result));
        if (!result.available()) {
            return new AllowanceResponse(basis, List.of(), List.of());
        }
        Map<String, ItemSelector> selectors = result.policy().allowanceRules().stream()
            .collect(Collectors.toMap(AllowanceRule::code, AllowanceRule::selector));
        Map<Long, TaxableItem> taxables = result.taxables().stream()
            .collect(Collectors.toMap(TaxableItem::itemId, Function.identity()));
        Money money = new Money(result.policy().limitCurrency());
        return new AllowanceResponse(basis,
            result.calculation().ruleEvaluations().stream()
                .filter(rule -> isSupported(selectors.get(rule.ruleCode()), result))
                .map(rule -> toRule(rule, selectors.get(rule.ruleCode())))
                .toList(),
            result.calculation().items().stream()
                .map(item -> new AllowanceResponse.ItemResponse(item.itemId(), nameOf(result, item),
                    result.purchases().get(item.itemId()).getCategory(),
                    money.round(taxables.get(item.itemId()).limitValue()), money.round(item.taxableLimitValue()),
                    item.exemptedByRules()))
                .toList());
    }

    /**
     * 한도 판정을 지원하지 않는 카테고리의 한도는 보여주지 않는다
     */
    private static boolean isSupported(ItemSelector selector, TripTaxResult result) {
        return selector.categories().isEmpty() || selector.categories().stream()
            .anyMatch(category -> result.coverages().get(category).compareTo(CoverageLevel.ALLOWANCE_CHECK) >= 0);
    }

    private static AllowanceResponse.RuleResponse toRule(RuleEvaluation rule, ItemSelector selector) {
        return new AllowanceResponse.RuleResponse(rule.ruleCode(), selector.categories(), selector.subcategories(),
            rule.status(), rule.assumedStatus(), rule.buckets(), rule.approximate());
    }

    TaxEstimateResponse toEstimate(TripTaxResult result) {
        CalculationBasisResponse basis = toBasis(result, TaxNotices.forTax(result));
        if (!result.available()) {
            return new TaxEstimateResponse(basis, null, List.of(), List.of());
        }
        Money money = new Money(result.policy().taxCurrency());
        List<ItemAssessment> items = result.calculation().items();
        BigDecimal exempt = sum(items, ItemAssessment::exemptValue);
        BigDecimal taxable = sum(items, ItemAssessment::taxableValue);
        return new TaxEstimateResponse(basis,
            new TaxEstimateResponse.SummaryResponse(money.round(exempt.add(taxable)), money.round(exempt),
                money.round(taxable), result.policy().deductionOrder(), result.calculation().deductionOrder()),
            result.calculation().scenarios().stream().map(scenario -> toScenario(scenario, money)).toList(),
            items.stream().map(item -> toItem(result, item, money)).toList());
    }

    private static TaxEstimateResponse.ScenarioResponse toScenario(ScenarioTax tax, Money money) {
        return new TaxEstimateResponse.ScenarioResponse(tax.scenario(), money.round(tax.taxBeforeAdjustment()),
            tax.adjustments().stream()
                .map(adjustment -> new TaxEstimateResponse.AdjustmentResponse(adjustment.code(), adjustment.type(),
                    money.round(adjustment.base()), money.round(adjustment.amount())))
                .toList(),
            money.round(tax.adjustedComponents()), money.round(tax.estimatedTotal()), money.round(tax.total()),
            tax.waived());
    }

    private static TaxEstimateResponse.ItemResponse toItem(TripTaxResult result, ItemAssessment item, Money money) {
        return new TaxEstimateResponse.ItemResponse(item.itemId(), nameOf(result, item),
            result.purchases().get(item.itemId()).getCategory(), money.round(item.exemptValue()),
            money.round(item.taxableValue()), item.exemptedByRules(), money.round(item.taxComponents()),
            money.round(item.itemTax()), item.appliedSteps().stream().map(TaxMapper::toRate).toList());
    }

    private static TaxEstimateResponse.RateResponse toRate(TaxStep step) {
        return new TaxEstimateResponse.RateResponse(step.component(), step.type(), step.baseRefs(), step.rate(),
            step.tiers(), step.amountPerUnit(), step.unitBasis(), step.perQuantity());
    }

    TaxSplitResponse toSplit(TripTaxResult result) {
        CalculationBasisResponse basis = toBasis(result, TaxNotices.forTax(result));
        if (!result.available() || result.calculation().splits().isEmpty()) {
            return new TaxSplitResponse(basis, List.of(), List.of());
        }
        Money money = new Money(result.policy().taxCurrency());
        // 품목 합계와 과세 대상은 신고 상황과 관계없이 같다
        Map<Long, TaxSplitResponse.RecipientResponse> recipients = new LinkedHashMap<>();
        result.calculation().splits().getFirst().shares()
            .forEach(share -> recipients.put(share.recipientId(), toRecipient(result, share, money)));
        return new TaxSplitResponse(basis, List.copyOf(recipients.values()),
            result.calculation().splits().stream()
                .map(split -> toScenario(result, split, recipients, basis.confirmed(), money)).toList());
    }

    private static TaxSplitResponse.RecipientResponse toRecipient(TripTaxResult result, RecipientShare share,
                                                                  Money money) {
        List<TaxSplitResponse.ItemResponse> items = result.calculation().items().stream()
            .filter(item -> item.recipientId().equals(share.recipientId()))
            .map(item -> {
                PurchaseItem purchase = result.purchases().get(item.itemId());
                return new TaxSplitResponse.ItemResponse(item.itemId(), purchase.getItemName(),
                    purchase.getCategory(), purchase.getQuantity(),
                    money.round(item.exemptValue().add(item.taxableValue())));
            })
            .toList();
        // 보이는 품목 금액의 합과 같게 한다
        BigDecimal itemTotal = money.round(items.stream().map(TaxSplitResponse.ItemResponse::value)
            .reduce(BigDecimal.ZERO, BigDecimal::add));
        Recipient recipient = result.purchases().values().stream().map(PurchaseItem::getRecipient)
            .filter(candidate -> candidate.getId().equals(share.recipientId())).findFirst().orElse(null);
        // 품목이 없는 수취자는 본인뿐이다 (끝전을 받으려고 엔진이 항상 넣는다)
        boolean self = recipient == null || recipient.isSelf();
        return new TaxSplitResponse.RecipientResponse(
            TripTaxResult.NO_SELF_RECIPIENT.equals(share.recipientId()) ? null : share.recipientId(),
            recipient == null ? Recipient.SELF_NAME : recipient.getName(), self,
            itemTotal, money.round(share.taxableValue()), items);
    }

    private static TaxSplitResponse.ScenarioResponse toScenario(
        TripTaxResult result, ScenarioSplit split, Map<Long, TaxSplitResponse.RecipientResponse> recipients,
        boolean confirmed, Money money) {
        BigDecimal total = split.shares().stream().map(RecipientShare::taxShare)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new TaxSplitResponse.ScenarioResponse(split.scenario(), money.round(total),
            split.shares().stream().map(share -> {
                TaxSplitResponse.RecipientResponse recipient = recipients.get(share.recipientId());
                BigDecimal tax = money.round(share.taxShare());
                // 화면에 보이는 두 금액의 합과 같게 한다
                BigDecimal billing = recipient.itemTotal().add(tax);
                return new TaxSplitResponse.ShareResponse(recipient.recipientId(), recipient.name(), tax, billing,
                    BillingText.create(result.entry().trip().getTitle(), split.scenario(), recipient, tax, billing,
                        confirmed, money));
            }).toList());
    }

    private static CalculationBasisResponse toBasis(TripTaxResult result, List<NoticeResponse> notices) {
        boolean confirmed = result.available() && result.excluded().isEmpty()
            && notices.stream().noneMatch(TaxNotices::blocksConfirmation);
        return new CalculationBasisResponse(result.status(), confirmed, result.entry().conditions().entryCountry(),
            result.entry().entryDate(), toJurisdiction(result.jurisdiction()), result.coverages(),
            toPolicy(result.version()), result.quotes().stream().map(ExchangeRateResponse::from).toList(),
            result.excluded(), notices, DISCLAIMER);
    }

    private static JurisdictionResponse toJurisdiction(CustomsJurisdiction jurisdiction) {
        return jurisdiction == null ? null : new JurisdictionResponse(jurisdiction.getCode(),
            jurisdiction.getName(), jurisdiction.getLimitCurrency(), jurisdiction.getTaxCurrency());
    }

    private static PolicyResponse toPolicy(PolicyVersion version) {
        if (version == null) {
            return null;
        }
        LocalDate verifiedOn = version.getSources().stream().map(PolicySource::getVerifiedOn)
            .filter(Objects::nonNull).max(Comparator.naturalOrder()).orElse(null);
        return new PolicyResponse(version.getVersionNo(), version.getEffectiveFrom(), version.getEffectiveTo(),
            verifiedOn, version.getSources().stream()
                .map(source -> new PolicyResponse.SourceResponse(source.getSourceType(), source.getTitle(),
                    source.getUrl(), source.getCitation(), source.getAttribution()))
                .toList());
    }

    private static String nameOf(TripTaxResult result, ItemAssessment item) {
        return result.purchases().get(item.itemId()).getItemName();
    }

    private static BigDecimal sum(List<ItemAssessment> items, Function<ItemAssessment, BigDecimal> value) {
        return items.stream().map(value).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
