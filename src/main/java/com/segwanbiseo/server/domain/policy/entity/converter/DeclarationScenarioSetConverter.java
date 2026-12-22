package com.segwanbiseo.server.domain.policy.entity.converter;

import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeclarationScenario;
import jakarta.persistence.Converter;

@Converter
public class DeclarationScenarioSetConverter extends EnumSetConverter<DeclarationScenario> {

    public DeclarationScenarioSetConverter() {
        super(DeclarationScenario.class);
    }
}
