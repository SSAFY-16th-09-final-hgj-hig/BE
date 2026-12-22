package com.segwanbiseo.server.domain.policy.entity.converter;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Set;
import java.util.TreeSet;

/**
 * 순서가 의미 없는 코드 집합. 저장 결과가 항상 같도록 정렬해서 저장한다.
 */
@Converter
public class StringSetConverter implements AttributeConverter<Set<String>, String> {

    @Override
    public String convertToDatabaseColumn(Set<String> values) {
        return values == null ? null : DelimitedValues.join(new TreeSet<>(values));
    }

    @Override
    public Set<String> convertToEntityAttribute(String column) {
        return Set.copyOf(DelimitedValues.split(column));
    }
}
