package com.segwanbiseo.server.domain.tax.service;

import com.segwanbiseo.server.domain.exchange.service.RateQuote;
import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.tax.calculator.allocation.MatchResult;
import com.segwanbiseo.server.domain.tax.calculator.allocation.SelectorMatcher;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Dimension;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.MeasureBasis;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.ItemAssessment;
import com.segwanbiseo.server.domain.tax.calculator.dto.result.RuleEvaluation;
import com.segwanbiseo.server.domain.tax.dto.response.NoticeCode;
import com.segwanbiseo.server.domain.tax.dto.response.NoticeResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * 계산 결과의 경고·판정 불가를 사용자가 할 일로 바꾼 안내
 */
final class TaxNotices {

    private static final String PIECES_PER_UNIT = "piecesPerUnit";

    // 엔진 입력 이름 -> 여행자 조건 API 의 필드와 안내에 쓸 이름
    private static final Map<String, Input> TRAVELER_INPUTS = Map.of(
        "ageYears", new Input("생년월일", "birthDate"),
        "yearAge", new Input("생년월일", "birthDate"),
        "residenceCountry", new Input("거주 국가", "residenceCountry"),
        "departureCountry", new Input("출발 국가", "departureCountry"),
        "stayHours", new Input("출국·입국 시각", "departedAt", "arrivedAt"),
        "transportMode", new Input("입국 이동 수단", "transportMode"),
        "daysSinceLastExemption", new Input("마지막 면세 입국일", "lastExemptionDate"));

    private static final Map<String, String> ITEM_INPUTS = Map.of(
        "volumeMl", "용량",
        "massGram", "중량",
        PIECES_PER_UNIT, "개비 수",
        "alcoholPercent", "도수",
        "subcategory", "세부 분류");

    private final TripTaxResult result;
    private final Map<Input, Set<String>> travelerInputs = new LinkedHashMap<>();
    private final Map<String, Target> itemInputs = new LinkedHashMap<>();
    private final List<NoticeResponse> others = new ArrayList<>();

    private TaxNotices(TripTaxResult result) {
        this.result = result;
    }

    /**
     * 면세 한도 판정에 대한 안내
     */
    static List<NoticeResponse> forAllowance(TripTaxResult result) {
        return new TaxNotices(result).collect(false);
    }

    /**
     * 면세 한도 판정과 세액 계산에 대한 안내
     */
    static List<NoticeResponse> forTax(TripTaxResult result) {
        return new TaxNotices(result).collect(true);
    }

    /**
     * 이 안내가 있으면 결과를 확정할 수 없는지
     */
    static boolean blocksConfirmation(NoticeResponse notice) {
        return switch (notice.code()) {
            case MISSING_TRAVELER_INPUT, MISSING_ITEM_INPUT, UNKNOWN_TAX_RATE, OVER_RATE_LIMIT -> true;
            case ALL_ITEMS_TAXED, EXCHANGE_RATE_SUBSTITUTED, EXCHANGE_RATE_REFERENCE -> false;
        };
    }

    private List<NoticeResponse> collect(boolean withTax) {
        if (!result.available()) {
            return List.of();
        }
        addRuleInputs();
        addMissingPieces(withTax);
        for (String warning : result.calculation().warnings().stream().sorted().toList()) {
            addWarning(warning.split(":"), withTax);
        }
        addExchangeRates();

        List<NoticeResponse> notices = new ArrayList<>();
        travelerInputs.forEach((input, rules) -> notices.add(new NoticeResponse(NoticeCode.MISSING_TRAVELER_INPUT,
            "여행자의 " + input.label() + "을(를) 입력하면 정확히 계산할 수 있습니다.", input.fields(),
            List.copyOf(rules), List.of())));
        itemInputs.forEach((field, target) -> notices.add(new NoticeResponse(NoticeCode.MISSING_ITEM_INPUT,
            "품목의 " + ITEM_INPUTS.getOrDefault(field, field) + "을(를) 입력하면 정확히 계산할 수 있습니다.", List.of(field),
            List.copyOf(target.rules()), List.copyOf(target.items()))));
        notices.addAll(others);
        return notices;
    }

    private void addRuleInputs() {
        for (RuleEvaluation evaluation : result.calculation().ruleEvaluations()) {
            for (String input : evaluation.missingInputs().stream().sorted().toList()) {
                if (TRAVELER_INPUTS.containsKey(input)) {
                    travelerInputs.computeIfAbsent(TRAVELER_INPUTS.get(input), key -> new LinkedHashSet<>())
                        .add(evaluation.ruleCode());
                    continue;
                }
                AllowanceRule rule = result.policy().allowanceRules().stream()
                    .filter(candidate -> candidate.code().equals(evaluation.ruleCode())).findFirst().orElseThrow();
                result.taxables().stream()
                    .filter(item -> SelectorMatcher.match(rule.selector(), item) != MatchResult.NO_MATCH)
                    .filter(item -> isMissing(item, input))
                    .forEach(item -> addItemInput(input, item.itemId(), rule.code()));
            }
        }
    }

    /**
     * 엔진은 개수가 없으면 1개로 센다. 담배는 1보루를 1개비로 세어 면세로 잘못 안내할 수 있으므로 입력을 요청한다.
     */
    private void addMissingPieces(boolean withTax) {
        for (TaxableItem item : result.taxables()) {
            if (item.category() != ItemCategory.TOBACCO || item.piecesPerUnit() != null) {
                continue;
            }
            result.policy().allowanceRules().stream()
                .filter(rule -> SelectorMatcher.match(rule.selector(), item) != MatchResult.NO_MATCH)
                .filter(rule -> rule.limits().stream().anyMatch(limit -> limit.dimension() == Dimension.COUNT
                    || limit.dimension() == Dimension.EQUIVALENT))
                .forEach(rule -> addItemInput(PIECES_PER_UNIT, item.itemId(), rule.code()));
            if (withTax && appliedSteps(item.itemId()).anyMatch(step -> step.unitBasis() == MeasureBasis.PIECE)) {
                addItemInput(PIECES_PER_UNIT, item.itemId(), null);
            }
        }
    }

    private void addWarning(String[] warning, boolean withTax) {
        String type = warning[0];
        if (type.equals("ALL_FULL_TRIGGERED")) {
            others.add(new NoticeResponse(NoticeCode.ALL_ITEMS_TAXED, "면세 한도를 넘어 모든 물품이 과세됩니다.",
                List.of(), List.of(warning[1]), List.of()));
            return;
        }
        if (!withTax) {
            return;
        }
        Long itemId = Long.valueOf(warning[warning.length - 1]);
        switch (type) {
            case "NO_TAX_STEP" -> others.add(new NoticeResponse(NoticeCode.UNKNOWN_TAX_RATE,
                "품목의 종류를 알 수 없어 세금을 계산하지 못했습니다. 세부 분류를 골라 주세요.", List.of("subcategory"), List.of(),
                List.of(itemId)));
            case "MISSING_MEASURE" -> appliedSteps(itemId).filter(step -> step.component().equals(warning[1]))
                .forEach(step -> addItemInput(fieldOf(step.unitBasis()), itemId, null));
            case "OVER_RATE_LIMIT" -> others.add(new NoticeResponse(NoticeCode.OVER_RATE_LIMIT,
                "고가 물품이라 일반 세율로 계산할 수 없습니다. 세관에 문의해 주세요.", List.of(), List.of(), List.of(itemId)));
            default -> throw new IllegalStateException("안내를 정하지 않은 경고: " + type);
        }
    }

    private void addExchangeRates() {
        if (result.quotes().stream().anyMatch(RateQuote::substituted)) {
            others.add(new NoticeResponse(NoticeCode.EXCHANGE_RATE_SUBSTITUTED,
                "입국일의 환율이 아직 없어 가장 최근 환율로 계산했습니다.", List.of(), List.of(), List.of()));
        }
        if (result.quotes().stream().anyMatch(quote -> !quote.official())) {
            others.add(new NoticeResponse(NoticeCode.EXCHANGE_RATE_REFERENCE,
                "입국 국가 세관의 공식 환율이 아닌 참고용 환율로 계산했습니다.", List.of(), List.of(), List.of()));
        }
    }

    private void addItemInput(String field, Long itemId, String ruleCode) {
        Target target = itemInputs.computeIfAbsent(field,
            key -> new Target(new LinkedHashSet<>(), new LinkedHashSet<>()));
        target.items().add(itemId);
        if (ruleCode != null) {
            target.rules().add(ruleCode);
        }
    }

    private Stream<TaxStep> appliedSteps(Long itemId) {
        return result.calculation().items().stream().filter(item -> item.itemId().equals(itemId))
            .map(ItemAssessment::appliedSteps).flatMap(List::stream);
    }

    private static boolean isMissing(TaxableItem item, String input) {
        return switch (input) {
            case "volumeMl" -> item.volumeMlPerUnit() == null;
            case "massGram" -> item.massGramPerUnit() == null;
            case "alcoholPercent" -> item.alcoholPercent() == null;
            case PIECES_PER_UNIT -> item.piecesPerUnit() == null;
            default -> true;
        };
    }

    private static String fieldOf(MeasureBasis basis) {
        return switch (basis) {
            case PIECE -> PIECES_PER_UNIT;
            case VOLUME_ML -> "volumeMl";
            case MASS_GRAM -> "massGram";
        };
    }

    private record Input(String label, List<String> fields) {

        Input(String label, String... fields) {
            this(label, List.of(fields));
        }
    }

    private record Target(Set<String> rules, Set<Long> items) {
    }
}
