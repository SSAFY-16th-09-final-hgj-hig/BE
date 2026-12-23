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
    CONFIRMED_RECEIPT(HttpStatus.CONFLICT, "RECEIPT_409", "이미 등록을 확정한 영수증은 삭제할 수 없습니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;

}
