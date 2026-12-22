package com.segwanbiseo.server.domain.tax.calculator.dto.result;

import java.util.List;

/**
 * 집계 단위 하나(카테고리 전체, 동일 품목 그룹 등)의 한도 사용량
 */
public record BucketUsage(String bucketKey, List<LimitUsage> limits, boolean exceeded) {
}
