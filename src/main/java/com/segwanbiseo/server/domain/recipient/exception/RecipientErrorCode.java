package com.segwanbiseo.server.domain.recipient.exception;

import com.segwanbiseo.server.global.exception.BaseErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum RecipientErrorCode implements BaseErrorCode {

    SELF_RECIPIENT_NOT_DELETABLE(HttpStatus.BAD_REQUEST, "RECIPIENT_400", "본인 수취자는 삭제할 수 없습니다."),
    RESERVED_RECIPIENT_NAME(HttpStatus.BAD_REQUEST, "RECIPIENT_400_1", "'본인'은 수취자 이름으로 사용할 수 없습니다."),
    // 타인의 수취자도 존재 여부를 노출하지 않도록 404 로 응답한다
    RECIPIENT_NOT_FOUND(HttpStatus.NOT_FOUND, "RECIPIENT_404", "수취자를 찾을 수 없습니다."),
    DUPLICATED_RECIPIENT_NAME(HttpStatus.CONFLICT, "RECIPIENT_409", "이미 등록된 수취자 이름입니다."),
    RECIPIENT_IN_USE(HttpStatus.CONFLICT, "RECIPIENT_409_1", "품목에 지정된 수취자는 삭제할 수 없습니다. 먼저 품목의 수취자를 변경해 주세요.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
