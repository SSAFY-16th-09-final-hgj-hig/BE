package com.segwanbiseo.server.domain.regulation.exception;

import com.segwanbiseo.server.global.exception.BaseErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum RegulationErrorCode implements BaseErrorCode {

    INVALID_QUERY(HttpStatus.BAD_REQUEST, "REGULATION_400", "검색어는 1자 이상 500자 이하로 입력해야 합니다."),
    SEARCH_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "REGULATION_503", "규정 검색을 일시적으로 사용할 수 없습니다. 잠시 후 다시 시도해 주세요.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
