package com.segwanbiseo.server.domain.receipt.parsing;

import com.segwanbiseo.server.domain.receipt.entity.Receipt;
import com.segwanbiseo.server.domain.receipt.entity.ReceiptDraftItem;
import com.segwanbiseo.server.domain.receipt.entity.ReceiptStatus;
import com.segwanbiseo.server.domain.receipt.exception.ReceiptErrorCode;
import com.segwanbiseo.server.domain.receipt.repository.ReceiptDraftItemRepository;
import com.segwanbiseo.server.domain.receipt.repository.ReceiptRepository;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.util.Optional;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 영수증 인식 상태 저장. AI 를 기다리는 동안 DB 연결과 락을 잡지 않도록 시작, 완료, 실패를 짧은 트랜잭션으로 나눈다.
 */
@Component
@RequiredArgsConstructor
class ReceiptParsingStore {

    private final ReceiptRepository receiptRepository;
    private final ReceiptDraftItemRepository draftItemRepository;

    @Transactional
    public void begin(Long receiptId) {
        receiptRepository.findByIdForUpdate(receiptId)
            .filter(receipt -> receipt.getStatus() == ReceiptStatus.UPLOADED)
            .ifPresent(Receipt::startParsing);
    }

    /**
     * 행을 잠그고 상태를 확인하므로, 재시도를 동시에 여러 번 눌러도 한 번만 시작된다.
     */
    @Transactional
    public void beginRetry(Long memberId, Long receiptId) {
        Receipt receipt = receiptRepository.findMineForUpdate(receiptId, memberId)
            .orElseThrow(() -> new GeneralException(ReceiptErrorCode.RECEIPT_NOT_FOUND));

        if (receipt.getStatus() != ReceiptStatus.UPLOADED && receipt.getStatus() != ReceiptStatus.FAILED) {
            throw new GeneralException(ReceiptErrorCode.RETRY_NOT_ALLOWED);
        }
        if (!receipt.canRetry()) {
            throw new GeneralException(ReceiptErrorCode.RETRY_LIMIT_EXCEEDED);
        }
        receipt.startParsing();
    }

    @Transactional(readOnly = true)
    public Optional<Target> findTarget(Long receiptId) {
        return receiptRepository.findById(receiptId)
            .filter(ReceiptParsingStore::isParsing)
            .map(receipt -> new Target(receipt.getS3Key(), receipt.getContentType()));
    }

    @Transactional
    public void complete(Long receiptId, ParsedReceipt parsed) {
        updateParsing(receiptId, receipt -> {
            draftItemRepository.saveAll(parsed.items().stream().map(item -> toDraftItem(receipt, item)).toList());
            receipt.completeParsing(parsed.storeName(), parsed.paymentDate(), parsed.currency());
        });
    }

    @Transactional
    public void fail(Long receiptId, String reason) {
        updateParsing(receiptId, receipt -> receipt.failParsing(reason));
    }

    @Transactional
    public int failAllParsing(String reason) {
        return receiptRepository.failAllParsing(reason);
    }

    // 기다리는 사이에 삭제됐으면 결과를 버린다
    private void updateParsing(Long receiptId, Consumer<Receipt> update) {
        receiptRepository.findByIdForUpdate(receiptId)
            .filter(ReceiptParsingStore::isParsing)
            .ifPresent(update);
    }

    private static boolean isParsing(Receipt receipt) {
        return !receipt.isDeleted() && receipt.getStatus() == ReceiptStatus.PARSING;
    }

    private ReceiptDraftItem toDraftItem(Receipt receipt, ParsedReceipt.Item item) {
        return ReceiptDraftItem.builder()
            .receipt(receipt)
            .itemName(item.itemName())
            .suggestedCategory(item.category())
            .unitPrice(item.unitPrice())
            .quantity(item.quantity())
            .volumeMl(item.volumeMl())
            .confidenceScore(item.confidence())
            .lowConfidence(item.isLowConfidence())
            .build();
    }

    record Target(String key, String contentType) {
    }
}
