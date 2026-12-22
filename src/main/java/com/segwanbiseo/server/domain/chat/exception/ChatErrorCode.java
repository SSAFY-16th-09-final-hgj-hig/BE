package com.segwanbiseo.server.domain.chat.exception;

import com.segwanbiseo.server.global.exception.BaseErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ChatErrorCode implements BaseErrorCode {

    DAILY_LIMIT_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "AI_429", "오늘 사용할 수 있는 질문 횟수를 모두 사용했습니다. 내일 다시 이용해 주세요."),
    ANSWER_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "AI_503", "AI 답변을 일시적으로 만들 수 없습니다. 잠시 후 다시 시도해 주세요.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
