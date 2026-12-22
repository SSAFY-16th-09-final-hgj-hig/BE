package com.segwanbiseo.server.domain.auth.exception;

import com.segwanbiseo.server.global.exception.BaseErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum AuthErrorCode implements BaseErrorCode {

    DUPLICATED_EMAIL(HttpStatus.CONFLICT, "AUTH_409", "이미 가입된 이메일입니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
