package com.segwanbiseo.server.global.exception;

public record ValidationError(
    String field,
    String message
) {
}
