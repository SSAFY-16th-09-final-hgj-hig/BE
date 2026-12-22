package com.segwanbiseo.server.domain.chat.service;

import java.util.List;

/**
 * 텍스트 모델이 만든 답변.
 *
 * @param sourceNumbers 답변에 사용한 규정 번호 (1부터)
 */
public record GeneratedAnswer(Status status, String answer, List<Integer> sourceNumbers) {

    public GeneratedAnswer {
        sourceNumbers = sourceNumbers == null ? List.of() : List.copyOf(sourceNumbers);
    }

    public enum Status {
        ANSWERED,
        NO_EVIDENCE,  // 검색된 규정에 답이 없음
        REFUSED       // 은닉·미신고 등 규정을 피하려는 질문
    }
}
