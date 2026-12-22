package com.segwanbiseo.server.domain.tax.calculator.dto.policy;

/**
 * 품목에서 읽어 오는 측정값의 종류 (단위당 정액 세금, 환산 단위 한도에서 사용)
 */
public enum MeasureBasis {
    PIECE,      // 개수 (수량 x 단위당 개수)
    VOLUME_ML,  // 용량 (수량 x 단위당 ml)
    MASS_GRAM   // 중량 (수량 x 단위당 g)
}
