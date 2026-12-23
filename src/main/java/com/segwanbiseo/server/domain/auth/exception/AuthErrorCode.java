package com.segwanbiseo.server.domain.auth.exception;

import com.segwanbiseo.server.global.exception.BaseErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum AuthErrorCode implements BaseErrorCode {

    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "AUTH_401", "이메일 또는 비밀번호가 올바르지 않습니다."),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH_401_1", "로그인이 만료되었습니다. 다시 로그인해주세요."),
    WITHDRAWN_MEMBER(HttpStatus.FORBIDDEN, "AUTH_403", "탈퇴 처리 중인 계정입니다. 탈퇴를 철회하면 다시 이용할 수 있습니다."),
    WITHDRAWAL_CANCEL_EXPIRED(HttpStatus.FORBIDDEN, "AUTH_403_1", "탈퇴를 철회할 수 있는 30일이 지났습니다."),
    DUPLICATED_EMAIL(HttpStatus.CONFLICT, "AUTH_409", "이미 가입된 이메일입니다."),
    NOT_WITHDRAWN_MEMBER(HttpStatus.CONFLICT, "AUTH_409_1", "탈퇴 처리 중인 계정이 아닙니다."),
    KAKAO_LOGIN_FAILED(HttpStatus.BAD_GATEWAY, "AUTH_502", "카카오 로그인에 실패했습니다. 잠시 후 다시 시도해주세요.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
