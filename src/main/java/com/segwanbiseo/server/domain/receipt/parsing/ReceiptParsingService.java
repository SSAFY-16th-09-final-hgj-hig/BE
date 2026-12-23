package com.segwanbiseo.server.domain.receipt.parsing;

import com.segwanbiseo.server.domain.receipt.exception.ReceiptErrorCode;
import com.segwanbiseo.server.domain.receipt.storage.ReceiptImageStorage;
import com.segwanbiseo.server.global.config.ai.ReceiptParsingExecutorConfig;
import com.segwanbiseo.server.global.exception.GeneralException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientResponseException;

/**
 * 영수증 인식을 비동기로 실행한다. (UPLOADED → PARSING → READY 또는 FAILED)
 *
 * <p>AI 호출이 최대 60초 걸리므로 이 클래스에는 트랜잭션을 걸지 않는다.
 */
@Slf4j
@Service
public class ReceiptParsingService {

    static final String FAILED_MESSAGE = "영수증을 인식하지 못했습니다. 잠시 후 다시 시도해 주세요.";
    static final String BUSY_MESSAGE = "인식 요청이 많습니다. 잠시 후 다시 시도해 주세요.";
    static final String INTERRUPTED_MESSAGE = "서버가 다시 시작되어 인식이 중단되었습니다. 다시 시도해 주세요.";

    private final ObjectProvider<ReceiptParser> receiptParser;  // 영수증 인식을 끈 환경에는 없는 빈
    private final ReceiptImageStorage receiptImageStorage;
    private final ReceiptParsingStore store;
    private final TaskExecutor executor;

    public ReceiptParsingService(
        ObjectProvider<ReceiptParser> receiptParser,
        ReceiptImageStorage receiptImageStorage,
        ReceiptParsingStore store,
        @Qualifier(ReceiptParsingExecutorConfig.RECEIPT_PARSING_EXECUTOR) TaskExecutor executor
    ) {
        this.receiptParser = receiptParser;
        this.receiptImageStorage = receiptImageStorage;
        this.store = store;
        this.executor = executor;
    }

    /**
     * 업로드한 영수증의 인식을 시작한다. 인식을 끈 환경에서는 UPLOADED 상태로 둔다.
     * 업로드가 DB 에 커밋된 뒤에 불러야 한다.
     */
    public void start(Long receiptId) {
        if (receiptParser.getIfAvailable() == null) {
            return;
        }
        store.begin(receiptId);
        submit(receiptId);
    }

    public void retry(Long memberId, Long receiptId) {
        if (receiptParser.getIfAvailable() == null) {
            throw new GeneralException(ReceiptErrorCode.PARSING_UNAVAILABLE);
        }
        store.beginRetry(memberId, receiptId);
        submit(receiptId);
    }

    /**
     * 대기열은 메모리에만 있어, 서버가 꺼지면 PARSING 인 영수증은 끝나지 않는다. 다시 시도할 수 있게 실패로 바꾼다.
     * 서버를 여러 대로 늘리면 다른 서버가 처리 중인 영수증까지 바꾸므로 방식을 바꿔야 한다.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void recoverInterrupted() {
        int count = store.failAllParsing(INTERRUPTED_MESSAGE);
        if (count > 0) {
            log.warn("중단된 영수증 인식 {}건을 실패로 바꿨습니다.", count);
        }
    }

    private void submit(Long receiptId) {
        try {
            executor.execute(() -> parse(receiptId));
        } catch (TaskRejectedException exception) {
            log.warn("영수증 인식 대기열이 가득 찼습니다. receiptId={}", receiptId);
            store.fail(receiptId, BUSY_MESSAGE);
        }
    }

    private void parse(Long receiptId) {
        try {
            store.findTarget(receiptId).ifPresent(target -> {
                byte[] image = receiptImageStorage.load(target.key());
                store.complete(receiptId, receiptParser.getObject().parse(target.contentType(), image));
            });
        } catch (ReceiptParseException exception) {
            store.fail(receiptId, exception.getMessage());
        } catch (RuntimeException exception) {
            // 오류 메시지에 영수증 내용이 섞일 수 있어 종류와 상태 코드만 남긴다
            log.error("영수증 인식 실패: receiptId={} {} {}", receiptId, exception.getClass().getSimpleName(),
                exception instanceof RestClientResponseException response ? response.getStatusCode() : "");
            store.fail(receiptId, FAILED_MESSAGE);
        }
    }
}
