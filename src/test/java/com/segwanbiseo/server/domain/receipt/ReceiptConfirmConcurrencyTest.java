package com.segwanbiseo.server.domain.receipt;

import static org.assertj.core.api.Assertions.assertThat;

import com.segwanbiseo.server.domain.item.dto.request.ItemRequest;
import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.item.entity.PurchaseChannel;
import com.segwanbiseo.server.domain.item.entity.PurchaseItem;
import com.segwanbiseo.server.domain.item.repository.PurchaseItemRepository;
import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import com.segwanbiseo.server.domain.receipt.dto.request.ReceiptConfirmRequest;
import com.segwanbiseo.server.domain.receipt.entity.Receipt;
import com.segwanbiseo.server.domain.receipt.entity.ReceiptStatus;
import com.segwanbiseo.server.domain.receipt.repository.ReceiptRepository;
import com.segwanbiseo.server.domain.receipt.service.ReceiptService;
import com.segwanbiseo.server.domain.recipient.entity.Recipient;
import com.segwanbiseo.server.domain.recipient.repository.RecipientRepository;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import com.segwanbiseo.server.domain.trip.repository.TripRepository;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * 확정 버튼을 동시에 여러 번 눌러도 품목이 한 번만 저장되는지 확인한다. 실제로 커밋되어야 하므로 @Transactional 을 붙이지 않는다.
 */
@ActiveProfiles("test")
@SpringBootTest
class ReceiptConfirmConcurrencyTest {

    private static final int REQUESTS = 4;

    @Autowired
    private ReceiptService receiptService;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private TripRepository tripRepository;

    @Autowired
    private ReceiptRepository receiptRepository;

    @Autowired
    private RecipientRepository recipientRepository;

    @Autowired
    private PurchaseItemRepository purchaseItemRepository;

    private Member member;
    private Recipient recipient;
    private Trip trip;
    private Receipt receipt;

    @BeforeEach
    void setUp() {
        member = memberRepository.save(Member.builder()
            .email("receipt-confirm@test.com").nickname("확정").authProvider(AuthProvider.LOCAL).build());
        recipient = recipientRepository.save(Recipient.self(member));
        trip = tripRepository.save(Trip.builder().member(member).title("도쿄 여행")
            .departureDate(LocalDate.of(2026, 12, 24)).returnDate(LocalDate.of(2026, 12, 28)).build());
        Receipt ready = Receipt.builder().trip(trip).s3Key("receipt-confirm-test").originalFilename("a.jpg")
            .contentType("image/jpeg").fileSize(1L).build();
        ready.startParsing();
        ready.completeParsing("돈키호테", LocalDate.of(2026, 12, 25), "JPY");
        receipt = receiptRepository.save(ready);
    }

    @AfterEach
    void tearDown() {
        purchaseItemRepository.deleteAll(items());
        receiptRepository.deleteById(receipt.getId());
        tripRepository.delete(trip);
        recipientRepository.delete(recipient);
        memberRepository.delete(member);
    }

    @Test
    void 동시에_확정해도_품목은_한_번만_등록된다() {
        List<CompletableFuture<Boolean>> results = IntStream.range(0, REQUESTS)
            .mapToObj(index -> CompletableFuture.supplyAsync(this::confirm))
            .toList();

        assertThat(results.stream().map(CompletableFuture::join)).containsOnlyOnce(true);
        assertThat(items()).hasSize(1);
        assertThat(receiptRepository.findById(receipt.getId()).orElseThrow().getStatus())
            .isEqualTo(ReceiptStatus.CONFIRMED);
    }

    private boolean confirm() {
        ItemRequest item = new ItemRequest(null, null, "과자", ItemCategory.GENERAL, "JPY", new BigDecimal("300"), 1,
            null, null, null, null, null, null, null, PurchaseChannel.LOCAL, null, null, null);
        try {
            receiptService.confirmReceipt(member.getId(), receipt.getId(), new ReceiptConfirmRequest(List.of(item)));
            return true;
        } catch (GeneralException exception) {
            return false;
        }
    }

    private List<PurchaseItem> items() {
        return purchaseItemRepository.findAllByTripIdAndDeletedAtIsNull(trip.getId());
    }
}
