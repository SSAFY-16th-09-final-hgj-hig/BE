package com.segwanbiseo.server.domain.tax;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.segwanbiseo.server.domain.policy.entity.CoverageLevel;
import com.segwanbiseo.server.domain.policy.entity.CustomsJurisdiction;
import com.segwanbiseo.server.domain.policy.event.PolicyChangedEvent;
import com.segwanbiseo.server.domain.policy.service.PolicyReader;
import com.segwanbiseo.server.domain.tax.service.TaxPolicyCache;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TaxPolicyCacheTest {

    private PolicyReader policyReader;
    private TaxPolicyCache cache;

    @BeforeEach
    void setUp() {
        policyReader = mock(PolicyReader.class);
        cache = new TaxPolicyCache(policyReader);

        CustomsJurisdiction kr = mock(CustomsJurisdiction.class);
        when(kr.getCode()).thenReturn("KR");
        when(policyReader.findJurisdictionByCountry("KR")).thenReturn(Optional.of(kr));
        when(policyReader.findJurisdictionByCountry("XX")).thenReturn(Optional.empty());
        when(policyReader.coverageOf(any(), any())).thenReturn(CoverageLevel.TAX_CALCULATION);
        when(policyReader.findVerifiedVersions("KR")).thenReturn(List.of());
    }

    @Test
    void 같은_나라는_정책을_한_번만_조회한다() {
        cache.findByCountry("KR");
        cache.findByCountry("KR");

        verify(policyReader, times(1)).findJurisdictionByCountry("KR");
        verify(policyReader, times(1)).findVerifiedVersions("KR");
    }

    @Test
    void 관할이_없는_나라도_다시_조회하지_않는다() {
        assertThat(cache.findByCountry("XX")).isEmpty();
        assertThat(cache.findByCountry("XX")).isEmpty();

        verify(policyReader, times(1)).findJurisdictionByCountry("XX");
    }

    @Test
    void 정책이_바뀌면_다음_요청에서_다시_조회한다() {
        cache.findByCountry("KR");

        cache.evict(new PolicyChangedEvent());
        cache.findByCountry("KR");

        verify(policyReader, times(2)).findJurisdictionByCountry("KR");
    }

    @Test
    void 조회하는_도중_정책이_바뀌면_그_결과는_캐시하지_않는다() {
        // 정책을 읽는 사이에 다른 트랜잭션이 정책을 바꿔 커밋한 상황
        when(policyReader.findVerifiedVersions("KR")).thenAnswer(invocation -> {
            cache.evict(new PolicyChangedEvent());
            return List.of();
        });

        cache.findByCountry("KR");
        cache.findByCountry("KR");

        verify(policyReader, times(2)).findJurisdictionByCountry("KR");
    }
}
