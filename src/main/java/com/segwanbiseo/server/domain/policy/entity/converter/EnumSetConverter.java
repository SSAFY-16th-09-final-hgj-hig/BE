package com.segwanbiseo.server.domain.policy.entity.converter;

import jakarta.persistence.AttributeConverter;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * enum 집합을 이름 목록으로 저장한다
 */
abstract class EnumSetConverter<E extends Enum<E>> implements AttributeConverter<Set<E>, String> {

    private final Class<E> type;

    protected EnumSetConverter(Class<E> type) {
        this.type = type;
    }

    @Override
    public String convertToDatabaseColumn(Set<E> values) {
        if (values == null) {
            return null;
        }
        return DelimitedValues.join(values.stream().map(Enum::name).collect(Collectors.toCollection(TreeSet::new)));
    }

    @Override
    public Set<E> convertToEntityAttribute(String column) {
        return DelimitedValues.split(column).stream()
            .map(name -> Enum.valueOf(type, name))
            .collect(Collectors.toUnmodifiableSet());
    }
}
