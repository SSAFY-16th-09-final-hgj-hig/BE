package com.segwanbiseo.server.domain.exchange.collector;

import lombok.Getter;

/**
 * 환율 수집 실패. retryable 이면 잠시 뒤 다시 시도할 만한 오류(네트워크, 5xx)이고,
 * 아니면 다시 해도 같은 결과인 오류(인증 키, 응답 형식, 호출 한도)다.
 */
@Getter
public class RateFetchException extends RuntimeException {

    private final boolean retryable;

    public RateFetchException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    public RateFetchException(String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
    }
}
