package com.segwanbiseo.server.global.exception;

import com.segwanbiseo.server.global.common.response.ApiResponse;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.jspecify.annotations.Nullable;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * 전역 예외 처리기.
 *
 * <p>ResponseEntityExceptionHandler 를 상속해 Spring MVC 표준 예외(405, 406, 413, 415 등)를
 * 빠짐없이 올바른 HTTP 상태로 처리하고, 모든 응답 본문을 {@link ApiResponse} 로 통일한다.
 * 자주 발생하는 400 계열은 세부 에러 코드를 내려주고, 그 외 표준 예외는 상태 코드에 맞는 공통 코드로 변환한다.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    /**
     * 애플리케이션에서 명시적으로 발생시킨 비즈니스 예외
     */
    @ExceptionHandler(GeneralException.class)
    public ResponseEntity<ApiResponse<Void>> handleGeneralException(GeneralException exception) {
        BaseErrorCode errorCode = exception.getErrorCode();

        if (errorCode.getHttpStatus().is5xxServerError()) {
            log.error("GeneralException: {}", errorCode.getCode(), exception);
        } else {
            log.warn("GeneralException: {} - {}", errorCode.getCode(), errorCode.getMessage());
        }

        return ResponseEntity
            .status(errorCode.getHttpStatus())
            .body(ApiResponse.failure(errorCode));
    }

    /**
     * {@code @Validated} 클래스의 @RequestParam, @PathVariable 등 Constraint 검증 실패
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<List<ValidationError>>> handleConstraintViolationException(
        ConstraintViolationException exception
    ) {
        List<ValidationError> errors = exception.getConstraintViolations()
            .stream()
            .map(violation -> new ValidationError(
                violation.getPropertyPath().toString(),
                violation.getMessage()
            ))
            .toList();

        return validationErrorResponse(errors);
    }

    /**
     * 데이터베이스 무결성 제약 조건 위반 (unique, not null, FK 등)
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleDataIntegrityViolationException(
        DataIntegrityViolationException exception
    ) {
        log.warn("Data integrity violation", exception);

        return errorResponse(ErrorCode.DATA_INTEGRITY_VIOLATION);
    }

    /**
     * 처리되지 않은 모든 예외
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleException(Exception exception) {
        log.error("Unhandled exception", exception);

        return errorResponse(ErrorCode.INTERNAL_SERVER_ERROR);
    }

    // ===== Spring MVC 표준 예외 (ResponseEntityExceptionHandler override) =====

    /**
     * {@code @Valid @RequestBody} DTO 검증 실패
     */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
        MethodArgumentNotValidException exception,
        HttpHeaders headers,
        HttpStatusCode status,
        WebRequest request
    ) {
        List<ValidationError> errors = exception.getBindingResult()
            .getAllErrors()
            .stream()
            .map(error -> new ValidationError(
                error instanceof FieldError fieldError ? fieldError.getField() : "request",
                error.getDefaultMessage()
            ))
            .toList();

        return handleExceptionInternal(
            exception, ApiResponse.failure(ErrorCode.INVALID_INPUT_VALUE, errors), headers, status, request
        );
    }

    /**
     * 컨트롤러 메서드 파라미터 검증 실패 (@RequestParam @Min 등, Spring 6.1+)
     */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
        HandlerMethodValidationException exception,
        HttpHeaders headers,
        HttpStatusCode status,
        WebRequest request
    ) {
        if (exception.isForReturnValue()) {
            log.error("Controller return value validation failed", exception);
            return handleExceptionInternal(
                exception, ApiResponse.failure(ErrorCode.INTERNAL_SERVER_ERROR), headers,
                ErrorCode.INTERNAL_SERVER_ERROR.getHttpStatus(), request
            );
        }

        Stream<ValidationError> parameterErrors = exception.getParameterValidationResults()
            .stream()
            .flatMap(result -> {
                String parameterName = result.getMethodParameter().getParameterName();
                String fallbackField = parameterName != null
                    ? parameterName
                    : "arg" + result.getMethodParameter().getParameterIndex();

                return result.getResolvableErrors()
                    .stream()
                    .map(error -> new ValidationError(
                        error instanceof FieldError fieldError ? fieldError.getField() : fallbackField,
                        error.getDefaultMessage()
                    ));
            });

        Stream<ValidationError> crossParameterErrors = exception.getCrossParameterValidationResults()
            .stream()
            .map(error -> new ValidationError("request", error.getDefaultMessage()));

        List<ValidationError> errors = Stream.concat(parameterErrors, crossParameterErrors).toList();

        return handleExceptionInternal(
            exception, ApiResponse.failure(ErrorCode.INVALID_INPUT_VALUE, errors), headers, status, request
        );
    }

    /**
     * JSON 문법 오류, Enum 변환 실패 등 RequestBody 파싱 실패
     */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
        HttpMessageNotReadableException exception,
        HttpHeaders headers,
        HttpStatusCode status,
        WebRequest request
    ) {
        return handleExceptionInternal(
            exception, ApiResponse.failure(ErrorCode.INVALID_REQUEST_BODY), headers, status, request
        );
    }

    /**
     * 필수 @RequestParam 누락
     */
    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(
        MissingServletRequestParameterException exception,
        HttpHeaders headers,
        HttpStatusCode status,
        WebRequest request
    ) {
        return handleExceptionInternal(
            exception, ApiResponse.failure(ErrorCode.MISSING_REQUEST_PARAMETER), headers, status, request
        );
    }

    /**
     * 필수 multipart @RequestPart 누락
     */
    @Override
    protected ResponseEntity<Object> handleMissingServletRequestPart(
        MissingServletRequestPartException exception,
        HttpHeaders headers,
        HttpStatusCode status,
        WebRequest request
    ) {
        return handleExceptionInternal(
            exception, ApiResponse.failure(ErrorCode.MISSING_REQUEST_PARAMETER), headers, status, request
        );
    }

    /**
     * @RequestParam, @PathVariable 타입 변환 실패 (예: Long 자리에 "abc")
     */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
        TypeMismatchException exception,
        HttpHeaders headers,
        HttpStatusCode status,
        WebRequest request
    ) {
        return handleExceptionInternal(
            exception, ApiResponse.failure(ErrorCode.TYPE_MISMATCH), headers, status, request
        );
    }

    /**
     * 위에서 따로 처리하지 않은 Spring MVC 표준 예외의 본문을 ApiResponse 로 변환한다.
     * (405 Method Not Allowed, 404 No Resource, 415 Unsupported Media Type, 413 Max Upload Size 등)
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
        Exception exception,
        @Nullable Object body,
        HttpHeaders headers,
        HttpStatusCode statusCode,
        WebRequest request
    ) {
        Object apiResponse = body instanceof ApiResponse<?>
            ? body
            : ApiResponse.failure(ErrorCode.from(statusCode.value()));

        if (statusCode.is5xxServerError()) {
            log.error("Spring MVC exception", exception);
        } else {
            log.warn("Spring MVC exception: {}", exception.getMessage());
        }

        return super.handleExceptionInternal(exception, apiResponse, headers, statusCode, request);
    }

    private ResponseEntity<ApiResponse<Void>> errorResponse(BaseErrorCode errorCode) {
        return ResponseEntity
            .status(errorCode.getHttpStatus())
            .body(ApiResponse.failure(errorCode));
    }

    private ResponseEntity<ApiResponse<List<ValidationError>>> validationErrorResponse(
        List<ValidationError> errors
    ) {
        ErrorCode errorCode = ErrorCode.INVALID_INPUT_VALUE;

        return ResponseEntity
            .status(errorCode.getHttpStatus())
            .body(ApiResponse.failure(errorCode, errors));
    }
}
