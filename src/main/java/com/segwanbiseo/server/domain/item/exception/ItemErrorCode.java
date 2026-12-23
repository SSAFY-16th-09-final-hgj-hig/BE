package com.segwanbiseo.server.domain.item.exception;

import com.segwanbiseo.server.global.exception.BaseErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ItemErrorCode implements BaseErrorCode {

    VOLUME_REQUIRED(HttpStatus.BAD_REQUEST, "ITEM_400", "주류와 향수는 용량(ml)을 입력해야 합니다."),
    UNSUPPORTED_CURRENCY(HttpStatus.BAD_REQUEST, "ITEM_400_1", "지원하지 않는 통화입니다."),
    SUBCATEGORY_MISMATCH(HttpStatus.BAD_REQUEST, "ITEM_400_2", "카테고리에 속하지 않는 세부 분류입니다."),
    ALCOHOL_ONLY_FOR_LIQUOR(HttpStatus.BAD_REQUEST, "ITEM_400_3", "알코올 도수는 주류에만 입력할 수 있습니다."),
    PIECES_ONLY_FOR_TOBACCO(HttpStatus.BAD_REQUEST, "ITEM_400_4", "개비 수는 담배에만 입력할 수 있습니다."),
    TAX_CLASS_ONLY_FOR_GENERAL(HttpStatus.BAD_REQUEST, "ITEM_400_5", "세율 분류는 일반 품목에만 입력할 수 있습니다."),
    RECIPIENT_AMBIGUOUS(HttpStatus.BAD_REQUEST, "ITEM_400_6", "수취자는 목록에서 고르거나 직접 입력하는 방법 중 하나만 사용해 주세요."),
    // 타인의 품목도 존재 여부를 노출하지 않도록 404 로 응답한다
    ITEM_NOT_FOUND(HttpStatus.NOT_FOUND, "ITEM_404", "품목을 찾을 수 없습니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
