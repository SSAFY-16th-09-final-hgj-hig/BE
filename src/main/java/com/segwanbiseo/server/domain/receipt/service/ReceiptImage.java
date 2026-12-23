package com.segwanbiseo.server.domain.receipt.service;

public record ReceiptImage(String contentType, byte[] content) {  // 원본 이미지 응답에 필요한 값, contentType은 업로드할 때 파일 내용으로 판별해서 저장해둔 값
}
