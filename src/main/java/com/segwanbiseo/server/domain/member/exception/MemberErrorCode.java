package com.segwanbiseo.server.domain.member.exception;

import com.segwanbiseo.server.global.exception.BaseErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum MemberErrorCode implements BaseErrorCode {

    INVALID_CURRENT_PASSWORD(HttpStatus.BAD_REQUEST, "MEMBER_400", "현재 비밀번호가 올바르지 않습니다."),
    PASSWORD_NOT_SUPPORTED(HttpStatus.BAD_REQUEST, "MEMBER_400_1", "소셜 로그인 회원은 비밀번호를 변경할 수 없습니다."),
    INVALID_WITHDRAWAL_CONFIRM_TEXT(HttpStatus.BAD_REQUEST, "MEMBER_400_2", "확인 문구가 올바르지 않습니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;

}
