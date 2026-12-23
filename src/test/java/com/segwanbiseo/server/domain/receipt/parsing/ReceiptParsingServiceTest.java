package com.segwanbiseo.server.domain.receipt.parsing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willDoNothing;
import static org.mockito.BDDMockito.willThrow;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import com.segwanbiseo.server.domain.receipt.entity.Receipt;
import com.segwanbiseo.server.domain.receipt.entity.ReceiptDraftItem;
import com.segwanbiseo.server.domain.receipt.entity.ReceiptStatus;
import com.segwanbiseo.server.domain.receipt.exception.ReceiptErrorCode;
import com.segwanbiseo.server.domain.receipt.repository.ReceiptDraftItemRepository;
import com.segwanbiseo.server.domain.receipt.repository.ReceiptRepository;
import com.segwanbiseo.server.domain.receipt.service.ReceiptService;
import com.segwanbiseo.server.domain.receipt.storage.ReceiptImageStorage;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import com.segwanbiseo.server.domain.trip.repository.TripRepository;
import com.segwanbiseo.server.global.config.ai.ReceiptParsingExecutorConfig;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * 상태가 실제로 커밋되는지 확인해야 하므로 @Transactional 을 붙이지 않는다. 비동기 작업은 바로 실행되게 바꾼다.
 */
@ActiveProfiles("test")
@SpringBootTest
class ReceiptParsingServiceTest {

    private static final byte[] IMAGE = {1, 2, 3};
    private static final ParsedReceipt PARSED = new ParsedReceipt("면세점", LocalDate.of(2026, 12, 25), "JPY", List.of(
        new ParsedReceipt.Item("위스키", ItemCategory.LIQUOR, new BigDecimal("15000.00"), 2, new BigDecimal("700.00"),
            new BigDecimal("0.9500")),
        new ParsedReceipt.Item("과자", ItemCategory.GENERAL, null, 1, null, new BigDecimal("0.9000"))));

    @Autowired
    private ReceiptParsingService parsingService;

    @Autowired
    private ReceiptService receiptService;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private TripRepository tripRepository;

    @Autowired
    private ReceiptRepository receiptRepository;

    @Autowired
    private ReceiptDraftItemRepository draftItemRepository;

    @Autowired
    private ReceiptImageStorage receiptImageStorage;

    @MockitoBean
    private ReceiptParser receiptParser;

    @MockitoBean(name = ReceiptParsingExecutorConfig.RECEIPT_PARSING_EXECUTOR)
    private ThreadPoolTaskExecutor executor;

    private Member member;
    private Trip trip;
    private Long receiptId;

    @BeforeEach
    void setUp() {
        runTasksImmediately();
        member = memberRepository.save(Member.builder()
            .email("parsing@test.com").nickname("인식").authProvider(AuthProvider.LOCAL).build());
        trip = tripRepository.save(Trip.builder().member(member).title("도쿄 여행")
            .departureDate(LocalDate.of(2026, 12, 24)).returnDate(LocalDate.of(2026, 12, 28)).build());
        String key = "parsing-test/" + UUID.randomUUID();
        receiptImageStorage.save(key, IMAGE);
        receiptId = receiptRepository.save(Receipt.builder().trip(trip).s3Key(key).originalFilename("a.jpg")
            .contentType("image/jpeg").fileSize(3L).build()).getId();
    }

    @AfterEach
    void tearDown() {
        draftItemRepository.deleteAll(draftItemRepository.findAllByReceiptIdOrderByIdAsc(receiptId));
        receiptImageStorage.delete(receipt().getS3Key());
        receiptRepository.deleteById(receiptId);
        tripRepository.delete(trip);
        memberRepository.delete(member);
    }

    @Test
    void 인식에_성공하면_품목_초안을_저장하고_READY가_된다() {
        given(receiptParser.parse("image/jpeg", IMAGE)).willReturn(PARSED);

        parsingService.start(receiptId);

        Receipt receipt = receipt();
        assertThat(receipt.getStatus()).isEqualTo(ReceiptStatus.READY);
        assertThat(receipt.getStoreName()).isEqualTo("면세점");
        assertThat(receipt.getDetectedCurrency()).isEqualTo("JPY");
        assertThat(draftItemRepository.findAllByReceiptIdOrderByIdAsc(receiptId))
            .extracting(ReceiptDraftItem::getItemName, ReceiptDraftItem::isLowConfidence)
            .containsExactly(tuple("위스키", false),
                tuple("과자", true));
    }

    @Test
    void 실패하면_세_번까지_다시_시도할_수_있다() {
        given(receiptParser.parse(any(), any())).willThrow(new IllegalStateException("영수증 내용이 담긴 오류"));

        parsingService.start(receiptId);
        assertThat(receipt().getRetryCount()).isZero();
        assertThat(receipt().getFailReason()).isEqualTo(ReceiptParsingService.FAILED_MESSAGE);

        for (int count = 1; count <= 3; count++) {
            parsingService.retry(member.getId(), receiptId);
            assertThat(receipt().getStatus()).isEqualTo(ReceiptStatus.FAILED);
            assertThat(receipt().getRetryCount()).isEqualTo(count);
        }
        assertRetryRejected(member.getId(), ReceiptErrorCode.RETRY_LIMIT_EXCEEDED);
    }

    @Test
    void 다시_시도하면_상태를_커밋한_뒤_다른_스레드에서_인식한다() {
        given(receiptParser.parse(any(), any())).willThrow(new IllegalStateException()).willReturn(PARSED);
        parsingService.start(receiptId);
        willAnswer(invocation -> {  // 커밋 전에 시작하면 다른 스레드에는 아직 FAILED 로 보여 인식하지 않는다
            CompletableFuture.runAsync(invocation.getArgument(0, Runnable.class)).join();
            return null;
        }).given(executor).execute(any());

        receiptService.retryReceipt(member.getId(), receiptId);

        assertThat(receipt().getStatus()).isEqualTo(ReceiptStatus.READY);
    }

    @Test
    void 품목을_찾지_못하면_이유를_저장한다() {
        given(receiptParser.parse(any(), any())).willThrow(new ReceiptParseException("품목 없음"));

        parsingService.start(receiptId);

        assertThat(receipt().getStatus()).isEqualTo(ReceiptStatus.FAILED);
        assertThat(receipt().getFailReason()).isEqualTo("품목 없음");
    }

    @Test
    void 다른_회원이거나_이미_인식한_영수증은_다시_시도할_수_없다() {
        assertRetryRejected(member.getId() + 1, ReceiptErrorCode.RECEIPT_NOT_FOUND);

        given(receiptParser.parse(any(), any())).willReturn(PARSED);
        parsingService.start(receiptId);
        assertRetryRejected(member.getId(), ReceiptErrorCode.RETRY_NOT_ALLOWED);
    }

    @Test
    void 인식하는_동안_삭제한_영수증의_결과는_버린다() {
        given(receiptParser.parse(any(), any())).willAnswer(invocation -> {
            Receipt receipt = receipt();
            assertThat(receipt.getStatus()).isEqualTo(ReceiptStatus.PARSING);  // 기다리는 동안 화면에 보일 상태
            receipt.delete();
            receiptRepository.save(receipt);
            return PARSED;
        });

        parsingService.start(receiptId);

        assertThat(receipt().getStatus()).isEqualTo(ReceiptStatus.PARSING);
        assertThat(draftItemRepository.findAllByReceiptIdOrderByIdAsc(receiptId)).isEmpty();
    }

    @Test
    void 대기열이_가득_차면_실패로_바꾼다() {
        willThrow(new TaskRejectedException("가득 참")).given(executor).execute(any());

        parsingService.start(receiptId);

        assertThat(receipt().getStatus()).isEqualTo(ReceiptStatus.FAILED);
        assertThat(receipt().getFailReason()).isEqualTo(ReceiptParsingService.BUSY_MESSAGE);
    }

    @Test
    void 서버가_꺼져_중단된_인식은_다시_시도할_수_있게_한다() {
        willDoNothing().given(executor).execute(any());  // 실행되기 전에 서버가 꺼진 상황
        parsingService.start(receiptId);
        assertThat(receipt().getStatus()).isEqualTo(ReceiptStatus.PARSING);

        parsingService.recoverInterrupted();

        assertThat(receipt().getStatus()).isEqualTo(ReceiptStatus.FAILED);
        given(receiptParser.parse(any(), any())).willReturn(PARSED);
        runTasksImmediately();
        parsingService.retry(member.getId(), receiptId);
        assertThat(receipt().getStatus()).isEqualTo(ReceiptStatus.READY);
    }

    private void assertRetryRejected(Long memberId, ReceiptErrorCode errorCode) {
        assertThatThrownBy(() -> parsingService.retry(memberId, receiptId))
            .isInstanceOfSatisfying(GeneralException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(errorCode));
    }

    private void runTasksImmediately() {
        willAnswer(invocation -> {
            invocation.getArgument(0, Runnable.class).run();
            return null;
        }).given(executor).execute(any());
    }

    private Receipt receipt() {
        return receiptRepository.findById(receiptId).orElseThrow();
    }
}
