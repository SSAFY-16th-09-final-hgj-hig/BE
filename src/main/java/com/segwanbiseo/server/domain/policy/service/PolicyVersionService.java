package com.segwanbiseo.server.domain.policy.service;

import com.segwanbiseo.server.domain.policy.entity.CustomsJurisdiction;
import com.segwanbiseo.server.domain.policy.entity.PolicyVersion;
import com.segwanbiseo.server.domain.policy.repository.PolicyVersionRepository;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeductionOrder;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 정책 버전 생성. 승인 흐름(검토 요청·승인·반려)은 관리자 API(#29)에서 PolicyVersion 의 상태 메서드로 처리한다.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class PolicyVersionService {

    private final PolicyReader policyReader;
    private final PolicyVersionRepository versionRepository;

    /**
     * 관할의 다음 번호로 미검증(UNVERIFIED) 버전을 만든다
     */
    public PolicyVersion createDraft(String jurisdictionCode, LocalDate effectiveFrom, LocalDate effectiveTo,
                                     DeductionOrder deductionOrder) {
        CustomsJurisdiction jurisdiction = policyReader.getJurisdiction(jurisdictionCode);
        int nextNo = versionRepository.findMaxVersionNo(jurisdiction) + 1;
        PolicyVersion version = PolicyVersion.builder()
            .jurisdiction(jurisdiction)
            .versionNo(nextNo)
            .effectiveFrom(effectiveFrom)
            .effectiveTo(effectiveTo)
            .deductionOrder(deductionOrder)
            .build();
        return versionRepository.save(version);
    }
}
