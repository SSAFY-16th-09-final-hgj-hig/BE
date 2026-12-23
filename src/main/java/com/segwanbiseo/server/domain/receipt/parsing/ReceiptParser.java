package com.segwanbiseo.server.domain.receipt.parsing;

/**
 * 영수증 이미지를 읽어 품목 초안을 만든다. 결과는 사용자가 검수하기 전까지 확정된 값이 아니다.
 */
public interface ReceiptParser {

    /**
     * @throws ReceiptParseException 이미지를 읽었지만 품목 초안을 만들 수 없을 때
     */
    ParsedReceipt parse(String contentType, byte[] image);
}
