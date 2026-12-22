package com.segwanbiseo.server.domain.policy.entity.converter;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 짧은 코드 목록(세부 분류, 국가 코드 등)을 쉼표로 이어 한 컬럼에 저장한다. 빈 목록은 NULL 로 저장한다.
 */
final class DelimitedValues {

    private static final String DELIMITER = ",";

    private DelimitedValues() {
    }

    static String join(Collection<String> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        values.forEach(DelimitedValues::checkValue);
        return String.join(DELIMITER, values);
    }

    static List<String> split(String column) {
        if (column == null || column.isBlank()) {
            return List.of();
        }
        return Arrays.stream(column.split(DELIMITER)).collect(Collectors.toList());
    }

    private static void checkValue(String value) {
        if (value == null || value.isBlank() || value.contains(DELIMITER)) {
            throw new IllegalArgumentException("목록 값은 비어 있거나 쉼표를 포함할 수 없습니다: " + value);
        }
    }
}
