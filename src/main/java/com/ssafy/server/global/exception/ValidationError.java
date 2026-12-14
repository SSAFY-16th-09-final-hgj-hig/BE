package com.ssafy.server.global.exception;

public record ValidationError(
    String field,
    String message
) {
}
