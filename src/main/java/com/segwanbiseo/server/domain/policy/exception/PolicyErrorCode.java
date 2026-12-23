package com.segwanbiseo.server.domain.policy.exception;

import com.segwanbiseo.server.global.exception.BaseErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum PolicyErrorCode implements BaseErrorCode {

    INVALID_EFFECTIVE_PERIOD(HttpStatus.BAD_REQUEST, "POLICY_400", "시행 종료일은 시행 시작일과 같거나 이후여야 합니다."),
    REVIEWER_REQUIRED(HttpStatus.BAD_REQUEST, "POLICY_400_1", "승인·반려에는 검토자가 필요합니다."),
    SNAPSHOT_MISMATCH(HttpStatus.BAD_REQUEST, "POLICY_400_2", "정책 데이터의 관할·통화·절사·공제 순서가 저장할 버전과 다릅니다."),
    OFFICIAL_SOURCE_REQUIRED(HttpStatus.BAD_REQUEST, "POLICY_400_3", "승인하려면 공식 원문 출처가 하나 이상 필요합니다."),
    RAW_SOURCE_TOO_LARGE(HttpStatus.BAD_REQUEST, "POLICY_400_4", "원본 내용이 보관할 수 있는 최대 크기(10MB)를 넘습니다."),
    JURISDICTION_NOT_FOUND(HttpStatus.NOT_FOUND, "POLICY_404", "관할을 찾을 수 없습니다."),
    RAW_SOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "POLICY_404_1", "보관된 원본 내용을 찾을 수 없습니다."),
    INVALID_STATUS_TRANSITION(HttpStatus.CONFLICT, "POLICY_409", "현재 검증 상태에서는 할 수 없는 작업입니다."),
    POLICY_NOT_EDITABLE(HttpStatus.CONFLICT, "POLICY_409_1", "승인·반려·만료된 정책은 수정할 수 없습니다. 새 버전을 만들어 주세요.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
