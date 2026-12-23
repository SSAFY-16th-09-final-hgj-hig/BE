package com.segwanbiseo.server.domain.receipt.exception;

import com.segwanbiseo.server.global.exception.BaseErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ReceiptErrorCode implements BaseErrorCode {

    EMPTY_IMAGE(HttpStatus.BAD_REQUEST, "RECEIPT_400", "영수증 이미지를 선택해 주세요."),
    IMAGE_TOO_LARGE(HttpStatus.BAD_REQUEST, "RECEIPT_400_1", "이미지는 10MB 이하만 업로드할 수 있습니다."),
    UNSUPPORTED_IMAGE_TYPE(HttpStatus.BAD_REQUEST, "RECEIPT_400_2", "JPG 또는 PNG 이미지만 업로드할 수 있습니다."),
    RECEIPT_NOT_FOUND(HttpStatus.NOT_FOUND, "RECEIPT_404", "영수증을 찾을 수 없습니다."),  // 타인의 영수증도 존재 여부를 노출하지 않도록 404 로 응답
    CONFIRMED_RECEIPT(HttpStatus.CONFLICT, "RECEIPT_409", "이미 등록을 확정한 영수증은 삭제할 수 없습니다."),
    RETRY_NOT_ALLOWED(HttpStatus.CONFLICT, "RECEIPT_409_1", "인식에 실패한 영수증만 다시 시도할 수 있습니다."),
    RETRY_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "RECEIPT_409_2", "다시 시도할 수 있는 횟수를 모두 사용했습니다. 품목을 직접 등록해 주세요."),
    NOT_READY(HttpStatus.CONFLICT, "RECEIPT_409_3", "인식이 끝난 영수증만 품목으로 등록할 수 있습니다."),
    ALREADY_CONFIRMED(HttpStatus.CONFLICT, "RECEIPT_409_4", "이미 품목으로 등록한 영수증입니다."),
    PARSING_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "RECEIPT_503", "영수증 인식을 사용할 수 없습니다. 품목을 직접 등록해 주세요.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;

}
