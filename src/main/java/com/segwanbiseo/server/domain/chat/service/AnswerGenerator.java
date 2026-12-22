package com.segwanbiseo.server.domain.chat.service;

import com.segwanbiseo.server.domain.regulation.dto.response.RegulationSearchResult;
import java.util.List;

/**
 * 규정을 근거로 답변을 만드는 텍스트 모델. 모델이나 제공사를 바꿔도 질의 흐름은 그대로 쓰기 위해 분리한다.
 */
public interface AnswerGenerator {

    /**
     * @param regulations 검색된 규정. 답변의 sourceNumbers 는 이 목록의 순서(1부터)를 가리킨다
     */
    GeneratedAnswer generate(String question, List<RegulationSearchResult> regulations);
}
