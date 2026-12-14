package com.segwanbiseo.server.domain.receipt.entity;

/**
 * 영수증 처리 상태
 */
public enum ReceiptStatus {
    UPLOADED,
    PARSING,
    READY,
    CONFIRMED,
    FAILED
}
