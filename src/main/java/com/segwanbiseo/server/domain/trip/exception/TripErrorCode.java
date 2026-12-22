package com.segwanbiseo.server.domain.trip.exception;

import com.segwanbiseo.server.global.exception.BaseErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum TripErrorCode implements BaseErrorCode {

    INVALID_TRIP_PERIOD(HttpStatus.BAD_REQUEST, "TRIP_400", "귀국일은 출국일과 같거나 이후여야 합니다."),
    INVALID_COUNTRY_CODE(HttpStatus.BAD_REQUEST, "TRIP_400_1", "지원하지 않는 국가 코드입니다."),
    INVALID_TRAVEL_TIMES(HttpStatus.BAD_REQUEST, "TRIP_400_2", "입국 시각은 출국 시각 이후여야 합니다."),
    INVALID_LAST_EXEMPTION_DATE(HttpStatus.BAD_REQUEST, "TRIP_400_3", "마지막 면세 입국일은 이번 여행 출국일 이전이어야 합니다."),
    // 타인의 여행도 존재 여부를 노출하지 않도록 404 로 응답한다
    TRIP_NOT_FOUND(HttpStatus.NOT_FOUND, "TRIP_404", "여행을 찾을 수 없습니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
