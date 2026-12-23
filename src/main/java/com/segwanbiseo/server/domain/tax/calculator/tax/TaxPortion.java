package com.segwanbiseo.server.domain.tax.calculator.tax;

/**
 * 세금을 한 번에 계산하는 묶음 (품목 행 전체, 또는 물품 1개)
 *
 * @param lineIndex 품목 행 번호
 * @param base      과세 대상
 */
public record TaxPortion(int lineIndex, TaxBase base) {
}
