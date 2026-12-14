package com.segwanbiseo.server.global.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import com.segwanbiseo.server.global.exception.BaseErrorCode;

/**
 * 모든 API 의 공통 응답 형식.
 *
 * <pre>
 * { "isSuccess": true, "code": "COMMON_200", "message": "요청에 성공했습니다.", "result": { ... } }
 * </pre>
 *
 * result 가 null 이면 응답 JSON 에서 생략된다.
 */
@JsonPropertyOrder({"isSuccess", "code", "message", "result"})
public record ApiResponse<T>(
    @JsonProperty("isSuccess") boolean isSuccess,
    String code,
    String message,
    @JsonInclude(JsonInclude.Include.NON_NULL) T result
) {

    private static final String SUCCESS_CODE = "COMMON_200";
    private static final String SUCCESS_MESSAGE = "요청에 성공했습니다.";

    public static <T> ApiResponse<T> success(T result) {
        return new ApiResponse<>(true, SUCCESS_CODE, SUCCESS_MESSAGE, result);
    }

    public static <T> ApiResponse<T> success(String message, T result) {
        return new ApiResponse<>(true, SUCCESS_CODE, message, result);
    }

    public static ApiResponse<Void> success() {
        return new ApiResponse<>(true, SUCCESS_CODE, SUCCESS_MESSAGE, null);
    }

    public static ApiResponse<Void> failure(BaseErrorCode errorCode) {
        return new ApiResponse<>(false, errorCode.getCode(), errorCode.getMessage(), null);
    }

    public static <T> ApiResponse<T> failure(BaseErrorCode errorCode, T result) {
        return new ApiResponse<>(false, errorCode.getCode(), errorCode.getMessage(), result);
    }

    public static ApiResponse<Void> failure(String code, String message) {
        return new ApiResponse<>(false, code, message, null);
    }
}
