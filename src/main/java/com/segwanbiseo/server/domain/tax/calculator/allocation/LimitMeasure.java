package com.segwanbiseo.server.domain.tax.calculator.allocation;

import com.segwanbiseo.server.domain.item.entity.ItemSubcategory;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceLimit;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.Equivalence;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.MeasureBasis;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * 한도 하나를 기준 단위로 바꾼 값과, 물품 1개를 그 한도 기준으로 잰 값
 */
public record LimitMeasure(AllowanceLimit limit, BigDecimal base) {

    public static LimitMeasure of(AllowanceLimit limit) {
        return new LimitMeasure(limit, limit.baseValue());
    }

    /**
     * 물품 1개(남은 몫과 무관한 전체 1개)의 측정값. 잴 수 없으면 null
     */
    public BigDecimal measureOne(AllocationUnit unit) {
        return switch (limit.dimension()) {
            case VALUE -> unit.limitValue();
            case VOLUME -> unit.measure(MeasureBasis.VOLUME_ML);
            case COUNT -> unit.measure(MeasureBasis.PIECE);
            case MASS -> unit.measure(MeasureBasis.MASS_GRAM);
            case EQUIVALENT -> equivalent(unit);
        };
    }

    /**
     * 측정할 수 없을 때 안내할 입력 이름
     */
    public String missingInput(AllocationUnit unit) {
        return switch (limit.dimension()) {
            case VALUE -> null;
            case VOLUME -> "volumeMl";
            case COUNT -> "piecesPerUnit";
            case MASS -> "massGram";
            case EQUIVALENT -> {
                Equivalence equivalence = equivalenceOf(unit);
                if (equivalence == null) {
                    yield "subcategory";
                }
                yield equivalence.basis() == MeasureBasis.VOLUME_ML ? "volumeMl"
                    : equivalence.basis() == MeasureBasis.MASS_GRAM ? "massGram" : "piecesPerUnit";
            }
        };
    }

    private BigDecimal equivalent(AllocationUnit unit) {
        Equivalence equivalence = equivalenceOf(unit);
        if (equivalence == null) {
            return null;
        }
        BigDecimal measured = unit.measure(equivalence.basis());
        return measured == null ? null : measured.multiply(equivalence.factor());
    }

    private Equivalence equivalenceOf(AllocationUnit unit) {
        return ItemSubcategory.lineage(unit.item().subcategory()).stream()
            .map(limit.equivalences()::get).filter(Objects::nonNull).findFirst().orElse(null);
    }
}
