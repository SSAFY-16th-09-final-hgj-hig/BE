package com.segwanbiseo.server.domain.tax.service;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.policy.entity.CoverageLevel;
import com.segwanbiseo.server.domain.policy.entity.CustomsJurisdiction;
import com.segwanbiseo.server.domain.policy.event.PolicyChangedEvent;
import com.segwanbiseo.server.domain.policy.service.PolicyReader;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.dto.response.CalculationBasisResponse.JurisdictionResponse;
import com.segwanbiseo.server.domain.tax.dto.response.PolicyResponse;
import java.time.LocalDate;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 세액 계산에 쓰는 정책을 메모리에 둔다. 정책은 관리자 승인이나 시드 등록으로만 바뀌고 계산마다 같은 값을 읽으므로,
 * 매 요청마다 정책 표 15개 안팎을 다시 조회하지 않게 한다.
 * <ul>
 *   <li>입국 국가별로 관할, 카테고리별 지원 수준, 승인된 버전 전체를 한 번에 만든다. 기준일에 맞는 버전은 메모리에서 고른다.</li>
 *   <li>정책이 바뀌면 {@link PolicyChangedEvent} 가 커밋된 뒤 전부 비운다. 비우는 도중 만들던 값은 넣지 않는다.</li>
 *   <li>서버 한 대 기준이다. 여러 대로 늘리면 다른 서버의 캐시는 비워지지 않으므로 공유 캐시나 알림이 필요하다.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class TaxPolicyCache {

    private final PolicyReader policyReader;

    private final Map<String, Optional<JurisdictionPolicy>> byCountry = new ConcurrentHashMap<>();
    private final AtomicLong generation = new AtomicLong();

    /**
     * 입국 국가의 관할 정책. 관할이 없으면 비어 있다 (없다는 결과도 캐시한다)
     */
    @Transactional(readOnly = true)
    public Optional<JurisdictionPolicy> findByCountry(String countryCode) {
        Optional<JurisdictionPolicy> cached = byCountry.get(countryCode);
        if (cached != null) {
            return cached;
        }
        long seen = generation.get();
        Optional<JurisdictionPolicy> loaded = policyReader.findJurisdictionByCountry(countryCode).map(this::load);
        if (generation.get() == seen) {
            byCountry.putIfAbsent(countryCode, loaded);
        }
        return loaded;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void evict(PolicyChangedEvent event) {
        generation.incrementAndGet();
        byCountry.clear();
    }

    private JurisdictionPolicy load(CustomsJurisdiction jurisdiction) {
        Map<ItemCategory, CoverageLevel> coverages = new EnumMap<>(ItemCategory.class);
        for (ItemCategory category : ItemCategory.values()) {
            coverages.put(category, policyReader.coverageOf(jurisdiction, category));
        }
        List<VersionPolicy> versions = policyReader.findVerifiedVersions(jurisdiction.getCode()).stream()
            // 엔티티는 캐시에 넣지 않고 불변 값으로 바꿔 둔다 (트랜잭션 밖에서 지연 로딩하지 않도록)
            .map(version -> new VersionPolicy(version.getEffectiveFrom(), version.getEffectiveTo(),
                TaxMapper.toPolicy(version), policyReader.toSnapshot(version)))
            .toList();
        return new JurisdictionPolicy(jurisdiction.getCode(),
            new JurisdictionResponse(jurisdiction.getCode(), jurisdiction.getName(),
                jurisdiction.getLimitCurrency(), jurisdiction.getTaxCurrency()),
            Collections.unmodifiableMap(coverages), versions);
    }

    /**
     * @param versions 승인된 버전. 시행 시작일, 버전 번호가 큰 순서
     */
    public record JurisdictionPolicy(
        String code,
        JurisdictionResponse jurisdiction,
        Map<ItemCategory, CoverageLevel> coverages,
        List<VersionPolicy> versions
    ) {

        /**
         * 기준일에 시행 중인 가장 최근 버전 ({@link PolicyReader#findApplicableVersion} 과 같은 규칙)
         */
        public Optional<VersionPolicy> applicableOn(LocalDate date) {
            return versions.stream().filter(version -> version.covers(date)).findFirst();
        }
    }

    public record VersionPolicy(
        LocalDate effectiveFrom,
        LocalDate effectiveTo,
        PolicyResponse info,
        PolicySnapshot snapshot
    ) {

        boolean covers(LocalDate date) {
            return !effectiveFrom.isAfter(date) && (effectiveTo == null || !effectiveTo.isBefore(date));
        }
    }
}
