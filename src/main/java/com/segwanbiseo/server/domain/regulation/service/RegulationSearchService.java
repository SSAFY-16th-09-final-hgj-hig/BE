package com.segwanbiseo.server.domain.regulation.service;

import com.segwanbiseo.server.domain.regulation.dto.request.RegulationSearchCondition;
import com.segwanbiseo.server.domain.regulation.dto.response.RegulationSearchResult;
import java.util.List;

public interface RegulationSearchService {

    /**
     * 질문과 가까운 규정을 유사도 높은 순으로 찾는다. 근거가 없으면 빈 목록을 반환한다.
     */
    List<RegulationSearchResult> search(RegulationSearchCondition condition);
}
