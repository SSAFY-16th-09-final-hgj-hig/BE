package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

import java.math.BigDecimal;

/**
 * 한도 값의 단위. 원래 규정의 단위를 그대로 보존하고, 비교할 때만 기준 단위(ml, g, 개)로 바꾼다.
 * BOTTLE, OUNCE 처럼 크기가 규정마다 다른 단위는 {@link AllowanceLimit#unitSize()}로 기준 크기를 받는다.
 */
public enum AllowanceUnit {
    AMOUNT(Dimension.VALUE, BigDecimal.ONE),
    MILLILITER(Dimension.VOLUME, BigDecimal.ONE),
    LITER(Dimension.VOLUME, BigDecimal.valueOf(1000)),
    BOTTLE(Dimension.VOLUME, null),
    OUNCE(Dimension.VOLUME, null),
    PIECE(Dimension.COUNT, BigDecimal.ONE),
    GRAM(Dimension.MASS, BigDecimal.ONE),
    KILOGRAM(Dimension.MASS, BigDecimal.valueOf(1000)),
    EQUIVALENT(Dimension.EQUIVALENT, BigDecimal.ONE);

    private final Dimension dimension;
    private final BigDecimal fixedFactor;

    AllowanceUnit(Dimension dimension, BigDecimal fixedFactor) {
        this.dimension = dimension;
        this.fixedFactor = fixedFactor;
    }

    public Dimension dimension() {
        return dimension;
    }

    /**
     * 기준 단위로 바꾸는 배수. 규정마다 크기가 다른 단위(BOTTLE, OUNCE)는 null
     */
    public BigDecimal fixedFactor() {
        return fixedFactor;
    }

    public boolean requiresUnitSize() {
        return fixedFactor == null;
    }
}
