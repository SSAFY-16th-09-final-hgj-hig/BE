package com.segwanbiseo.server.domain.receipt.parsing;

/**
 * 영수증에서 품목을 찾지 못한 경우. message 는 사용자에게 그대로 보여 줄 수 있는 문장만 쓴다.
 */
public class ReceiptParseException extends RuntimeException {

    public ReceiptParseException(String message) {
        super(message);
    }
}
