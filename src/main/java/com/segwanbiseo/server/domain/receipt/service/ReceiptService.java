package com.segwanbiseo.server.domain.receipt.service;

import com.segwanbiseo.server.domain.receipt.dto.response.ReceiptIdResponse;
import org.springframework.web.multipart.MultipartFile;

public interface ReceiptService {  // 모든 메서드는 로그인 회원 ID를 받아 본인 여행의 영수증만 다룬다.

    ReceiptIdResponse uploadReceipt(Long memberId, Long tripId, MultipartFile image);

}
