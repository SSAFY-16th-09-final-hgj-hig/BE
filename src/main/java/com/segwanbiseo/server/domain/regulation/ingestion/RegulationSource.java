package com.segwanbiseo.server.domain.regulation.ingestion;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.regulation.entity.RegulationCategory;
import com.segwanbiseo.server.domain.regulation.entity.SourceTier;
import com.segwanbiseo.server.domain.regulation.entity.TravelDirection;
import com.segwanbiseo.server.domain.regulation.entity.VerificationStatus;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * 정제한 규정 문서 한 건 (front matter + Markdown 본문)
 */
public record RegulationSource(
    String sourceKey,
    String title,
    RegulationCategory category,
    String countryCode,
    TravelDirection direction,
    List<ItemCategory> itemCategories,
    SourceTier sourceTier,
    VerificationStatus verificationStatus,
    String language,
    String sourceUrl,
    @Nullable LocalDate effectiveFrom,
    LocalDate checkedDate,
    String body
) {
}
