package com.segwanbiseo.server.domain.policy.service;

import com.segwanbiseo.server.domain.policy.entity.CustomsJurisdiction;
import com.segwanbiseo.server.domain.policy.entity.PolicyVersion;
import com.segwanbiseo.server.domain.policy.exception.PolicyErrorCode;
import com.segwanbiseo.server.domain.policy.mapper.PolicySnapshotMapper;
import com.segwanbiseo.server.domain.policy.repository.PolicyVersionRepository;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeductionOrder;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.RoundingRule;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Set;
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
    private final PolicySnapshotMapper snapshotMapper;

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

    /**
     * 엔진 입력 형태의 정책(규칙·세금 단계·조정)을 승인 전 버전에 추가한다.
     * 관할 코드·소속 국가·통화·절사 규칙·공제 순서가 버전과 다르면 저장하지 않는다 (저장 후 다시 읽었을 때 값이 달라지지 않게).
     */
    public void addRules(PolicyVersion version, PolicySnapshot snapshot) {
        version.checkEditable();
        checkMatches(version, snapshot);
        snapshotMapper.addRules(version, snapshot);
    }

    private void checkMatches(PolicyVersion version, PolicySnapshot snapshot) {
        CustomsJurisdiction jurisdiction = version.getJurisdiction();
        RoundingRule rounding = new RoundingRule(jurisdiction.getRoundingScale(), jurisdiction.getRoundingMode());
        boolean matches = Objects.equals(jurisdiction.getCode(), snapshot.jurisdictionCode())
            && Objects.equals(jurisdiction.getLimitCurrency(), snapshot.limitCurrency())
            && Objects.equals(jurisdiction.getTaxCurrency(), snapshot.taxCurrency())
            && Objects.equals(rounding, snapshot.rounding())
            && version.getDeductionOrder() == snapshot.deductionOrder()
            && Set.copyOf(policyReader.memberCountries(jurisdiction)).equals(snapshot.memberCountries());
        if (!matches) {
            throw new GeneralException(PolicyErrorCode.SNAPSHOT_MISMATCH);
        }
    }
}
