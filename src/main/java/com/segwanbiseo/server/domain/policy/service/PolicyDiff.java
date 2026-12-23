package com.segwanbiseo.server.domain.policy.service;

import com.segwanbiseo.server.domain.policy.dto.response.PolicyChangeResponse;
import com.segwanbiseo.server.domain.policy.dto.response.PolicyChangeResponse.Section;
import com.segwanbiseo.server.domain.policy.dto.response.PolicyChangeResponse.Type;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ItemSelector;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxAdjustment;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * 두 정책의 차이. 같은 이름의 항목끼리 비교한다 (한도 규칙·조정은 코드, 세금 단계는 세금 항목과 적용 품목).
 */
final class PolicyDiff {

    private PolicyDiff() {
    }

    static List<PolicyChangeResponse> between(PolicySnapshot before, PolicySnapshot after) {
        List<PolicyChangeResponse> changes = new ArrayList<>();
        if (before.deductionOrder() != after.deductionOrder()) {
            changes.add(new PolicyChangeResponse(Section.SETTING, "deductionOrder", Type.CHANGED,
                before.deductionOrder(), after.deductionOrder()));
        }
        compare(Section.ALLOWANCE_RULE, before.allowanceRules(), after.allowanceRules(), AllowanceRule::code, changes);
        compare(Section.TAX_STEP, before.taxSteps(), after.taxSteps(), PolicyDiff::nameOf, changes);
        compare(Section.ADJUSTMENT, before.adjustments(), after.adjustments(), TaxAdjustment::code, changes);
        return changes;
    }

    private static <T> void compare(Section section, List<T> before, List<T> after, Function<T, String> name,
                                    List<PolicyChangeResponse> changes) {
        Map<String, T> old = byName(before, name);
        Map<String, T> now = byName(after, name);
        Set<String> names = new LinkedHashSet<>(old.keySet());
        names.addAll(now.keySet());
        for (String key : names) {
            T oldValue = old.get(key);
            T newValue = now.get(key);
            if (!Objects.equals(oldValue, newValue)) {
                Type type = oldValue == null ? Type.ADDED : newValue == null ? Type.REMOVED : Type.CHANGED;
                changes.add(new PolicyChangeResponse(section, key, type, oldValue, newValue));
            }
        }
    }

    /**
     * 이름이 겹치면 순서대로 번호를 붙인다 (수집한 후보는 이름이 겹칠 수 있고, 그래도 빠뜨리지 않고 보여줘야 한다)
     */
    private static <T> Map<String, T> byName(List<T> values, Function<T, String> name) {
        Map<String, T> named = new LinkedHashMap<>();
        for (T value : values) {
            String base = name.apply(value);
            String key = base;
            for (int number = 2; named.containsKey(key); number++) {
                key = base + " #" + number;
            }
            named.put(key, value);
        }
        return named;
    }

    private static String nameOf(TaxStep step) {
        ItemSelector selector = step.selector();
        List<String> parts = new ArrayList<>();
        selector.categories().stream().map(Enum::name).sorted().forEach(parts::add);
        selector.subcategories().stream().sorted().forEach(parts::add);
        selector.taxClasses().stream().sorted().forEach(parts::add);
        if (selector.alcoholAbovePercent() != null) {
            parts.add(">" + selector.alcoholAbovePercent().stripTrailingZeros().toPlainString() + "%");
        }
        return step.component() + (parts.isEmpty() ? "" : " " + String.join(",", parts));
    }
}
