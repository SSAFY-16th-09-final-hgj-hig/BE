package com.segwanbiseo.server.domain.trip;

import static org.assertj.core.api.Assertions.assertThat;

import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import com.segwanbiseo.server.domain.receipt.entity.Receipt;
import com.segwanbiseo.server.domain.receipt.repository.ReceiptRepository;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import com.segwanbiseo.server.domain.trip.repository.TripRepository;
import com.segwanbiseo.server.domain.trip.service.TripService;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * 삭제가 실제로 커밋되는지 확인한다. 테스트에 @Transactional 을 붙이면 서비스의 트랜잭션이 빠져도 통과하므로 붙이지 않는다.
 */
@ActiveProfiles("test")
@SpringBootTest
class TripDeletePersistenceTest {

    @Autowired
    private TripService tripService;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private TripRepository tripRepository;

    @Autowired
    private ReceiptRepository receiptRepository;

    private Member member;
    private Trip trip;
    private Receipt receipt;

    @BeforeEach
    void setUp() {
        member = memberRepository.save(Member.builder()
            .email("trip-delete@test.com")
            .nickname("삭제")
            .authProvider(AuthProvider.LOCAL)
            .build());
        trip = tripRepository.save(Trip.builder()
            .member(member)
            .title("도쿄 여행")
            .departureDate(LocalDate.of(2026, 12, 24))
            .returnDate(LocalDate.of(2026, 12, 28))
            .build());
        receipt = receiptRepository.save(Receipt.builder()
            .trip(trip)
            .s3Key("trip-delete-test")
            .originalFilename("a.jpg")
            .contentType("image/jpeg")
            .fileSize(1L)
            .build());
    }

    @AfterEach
    void tearDown() {
        receiptRepository.delete(receipt);
        tripRepository.delete(trip);
        memberRepository.delete(member);
    }

    @Test
    void 여행을_삭제하면_여행과_영수증의_삭제가_DB에_저장된다() {
        tripService.deleteTrip(member.getId(), trip.getId());

        assertThat(tripRepository.findById(trip.getId()).orElseThrow().isDeleted()).isTrue();
        assertThat(receiptRepository.findById(receipt.getId()).orElseThrow().isDeleted()).isTrue();
    }
}
