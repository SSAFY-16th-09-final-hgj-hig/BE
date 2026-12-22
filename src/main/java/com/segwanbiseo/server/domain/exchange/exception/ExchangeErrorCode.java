package com.segwanbiseo.server.domain.exchange.exception;

import com.segwanbiseo.server.global.exception.BaseErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ExchangeErrorCode implements BaseErrorCode {

    EXCHANGE_RATE_NOT_FOUND(HttpStatus.NOT_FOUND, "EXCHANGE_404", "기준일에 쓸 수 있는 환율이 없습니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
