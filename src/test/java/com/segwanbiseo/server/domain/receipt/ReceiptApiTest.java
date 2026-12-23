package com.segwanbiseo.server.domain.receipt;

import static com.segwanbiseo.server.global.security.AuthMemberTestSupport.loginAs;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.receipt.entity.Receipt;
import com.segwanbiseo.server.domain.receipt.entity.ReceiptStatus;
import com.segwanbiseo.server.domain.receipt.storage.ReceiptImageStorage;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReceiptApiTest {

    private static final String UPLOAD_URL = "/api/v1/trips/{tripId}/receipts";
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3};

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private ReceiptImageStorage receiptImageStorage;

    private Member me;
    private Trip myTrip;
    private Trip otherTrip;

    @BeforeEach
    void setUp() {
        me = saveMember("me@test.com", "규진");
        myTrip = saveTrip(me);
        otherTrip = saveTrip(saveMember("other@test.com", "남"));
    }

    @Test
    void 영수증을_업로드하면_이미지와_정보를_저장한다() throws Exception {
        Receipt receipt = em.find(Receipt.class, upload("../../영수증.png", "image/png"));

        assertThat(receipt.getStatus()).isEqualTo(ReceiptStatus.UPLOADED);
        assertThat(receipt.getContentType()).isEqualTo("image/jpeg");  // 헤더가 아니라 파일 내용 기준
        assertThat(receipt.getFileSize()).isEqualTo(JPEG.length);
        assertThat(receipt.getS3Key())
            .matches(me.getId() + "/" + myTrip.getId() + "/[0-9a-f-]{36}");  // 원본 파일명이 들어가지 않는다
        assertThat(receiptImageStorage.load(receipt.getS3Key())).isEqualTo(JPEG);
    }

    @Test
    void 파일명이_없거나_너무_길어도_업로드할_수_있다() throws Exception {
        assertThat(em.find(Receipt.class, upload("", "image/jpeg")).getOriginalFilename()).isEqualTo("receipt");
        assertThat(em.find(Receipt.class, upload("a".repeat(300), "image/jpeg")).getOriginalFilename()).hasSize(255);
    }

    @Test
    void 이미지가_아니면_400을_반환한다() throws Exception {
        mockMvc.perform(multipart(UPLOAD_URL, myTrip.getId())
                .file(new MockMultipartFile("image", "a.jpg", "image/jpeg", "<html>".getBytes()))
                .with(loginAs(me)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("RECEIPT_400_2"));
    }

    @Test
    void 이미지를_보내지_않으면_400을_반환한다() throws Exception {
        mockMvc.perform(multipart(UPLOAD_URL, myTrip.getId()).with(loginAs(me)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("COMMON_400_3"));
    }

    @Test
    void 다른_회원의_여행에는_업로드할_수_없다() throws Exception {
        mockMvc.perform(multipart(UPLOAD_URL, otherTrip.getId()).file(jpeg("a.jpg", "image/jpeg")).with(loginAs(me)))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("TRIP_404"));
    }

    @Test
    void 로그인하지_않으면_401을_반환한다() throws Exception {
        mockMvc.perform(multipart(UPLOAD_URL, myTrip.getId()).file(jpeg("a.jpg", "image/jpeg")))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("COMMON_401"));
    }

    private Long upload(String filename, String contentType) throws Exception {
        String response = mockMvc.perform(multipart(UPLOAD_URL, myTrip.getId())
                .file(jpeg(filename, contentType))
                .with(loginAs(me)))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        Number receiptId = JsonPath.read(response, "$.result.receiptId");
        return receiptId.longValue();
    }

    private MockMultipartFile jpeg(String filename, String contentType) {
        return new MockMultipartFile("image", filename, contentType, JPEG);
    }

    private Member saveMember(String email, String nickname) {
        Member member = Member.builder()
            .email(email)
            .nickname(nickname)
            .authProvider(AuthProvider.LOCAL)
            .build();
        em.persist(member);
        return member;
    }

    private Trip saveTrip(Member member) {
        Trip trip = Trip.builder()
            .member(member)
            .title("도쿄 여행")
            .departureDate(LocalDate.of(2026, 12, 24))
            .returnDate(LocalDate.of(2026, 12, 28))
            .build();
        em.persist(trip);
        return trip;
    }
}
