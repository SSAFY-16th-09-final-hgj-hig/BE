package com.segwanbiseo.server.domain.tax.service;

import com.segwanbiseo.server.domain.policy.entity.CoverageLevel;
import com.segwanbiseo.server.domain.tax.dto.response.AllowanceResponse;
import com.segwanbiseo.server.domain.tax.dto.response.TaxEstimateResponse;
import com.segwanbiseo.server.domain.tax.dto.response.TaxSplitResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 여행별 면세 한도·예상 세액·수취자별 분배 (X1~X3). 조회할 때마다 현재 원장으로 다시 계산하며 결과를 저장하지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TaxService {

    private final TripTaxCalculator tripTaxCalculator;
    private final TaxMapper taxMapper;

    public AllowanceResponse getAllowance(Long memberId, Long tripId) {
        return taxMapper.toAllowance(tripTaxCalculator.calculate(memberId, tripId, CoverageLevel.ALLOWANCE_CHECK));
    }

    public TaxEstimateResponse getTaxEstimate(Long memberId, Long tripId) {
        return taxMapper.toEstimate(tripTaxCalculator.calculate(memberId, tripId, CoverageLevel.TAX_CALCULATION));
    }

    public TaxSplitResponse getTaxSplit(Long memberId, Long tripId) {
        return taxMapper.toSplit(tripTaxCalculator.calculate(memberId, tripId, CoverageLevel.TAX_CALCULATION));
    }
}
