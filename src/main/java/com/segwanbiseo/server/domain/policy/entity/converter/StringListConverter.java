package com.segwanbiseo.server.domain.policy.entity.converter;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.List;

/**
 * 순서가 있는 코드 목록 (예: 세금 기준 금액 참조 항목)
 */
@Converter
public class StringListConverter implements AttributeConverter<List<String>, String> {

    @Override
    public String convertToDatabaseColumn(List<String> values) {
        return DelimitedValues.join(values);
    }

    @Override
    public List<String> convertToEntityAttribute(String column) {
        return List.copyOf(DelimitedValues.split(column));
    }
}
