package com.segwanbiseo.server.domain.receipt.service;

import com.segwanbiseo.server.domain.item.dto.response.ItemIdResponse;
import com.segwanbiseo.server.domain.receipt.dto.request.ReceiptConfirmRequest;
import com.segwanbiseo.server.domain.receipt.dto.response.ReceiptDetailResponse;
import com.segwanbiseo.server.domain.receipt.dto.response.ReceiptIdResponse;
import com.segwanbiseo.server.domain.receipt.dto.response.ReceiptSummaryResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface ReceiptService {  // 모든 메서드는 로그인 회원 ID를 받아 본인 여행의 영수증만 다룬다.

    ReceiptIdResponse uploadReceipt(Long memberId, Long tripId, MultipartFile image);

    List<ReceiptSummaryResponse> getReceipts(Long memberId, Long tripId);

    ReceiptDetailResponse getReceiptDetail(Long memberId, Long receiptId);

    ReceiptImage getReceiptImage(Long memberId, Long receiptId);

    void retryReceipt(Long memberId, Long receiptId);

    List<ItemIdResponse> confirmReceipt(Long memberId, Long receiptId, ReceiptConfirmRequest request);

    void deleteReceipt(Long memberId, Long receiptId);

}
