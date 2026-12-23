package com.segwanbiseo.server.domain.receipt;

import static com.segwanbiseo.server.global.security.AuthMemberTestSupport.loginAs;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.item.entity.PurchaseItem;
import com.segwanbiseo.server.domain.item.repository.PurchaseItemRepository;
import com.segwanbiseo.server.domain.receipt.entity.Receipt;
import com.segwanbiseo.server.domain.receipt.entity.ReceiptDraftItem;
import com.segwanbiseo.server.domain.receipt.entity.ReceiptStatus;
import com.segwanbiseo.server.domain.receipt.storage.ReceiptImageStorage;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReceiptApiTest {

    private static final String UPLOAD_URL = "/api/v1/trips/{tripId}/receipts";
    private static final String IMAGE_URL = "/api/v1/receipts/{receiptId}/image";
    private static final String RECEIPT_URL = "/api/v1/receipts/{receiptId}";
    private static final String IMG_ACCEPT = "image/avif,image/webp,image/*,*/*;q=0.8";  // <img> 태그가 보내는 Accept
    private static final String WHISKY = """
        {"recipientName":"엄마","itemName":"위스키","category":"LIQUOR","currency":"JPY","unitPrice":15000,
         "volumeMl":700,"purchaseChannel":"DUTY_FREE"}""";
    private static final String SNACK = """
        {"itemName":"과자","category":"GENERAL","currency":"JPY","unitPrice":300,"purchaseChannel":"LOCAL"}""";
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3};

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private PurchaseItemRepository purchaseItemRepository;

    @Autowired
    private ReceiptImageStorage receiptImageStorage;

    private Member me;
    private Member other;
    private Trip myTrip;
    private Trip otherTrip;

    @BeforeEach
    void setUp() {
        me = saveMember("me@test.com", "규진");
        myTrip = saveTrip(me);
        other = saveMember("other@test.com", "남");
        otherTrip = saveTrip(other);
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

    @Test
    void 영수증_목록을_최근에_올린_순서로_조회한다() throws Exception {
        Long first = upload("first.jpg", "image/jpeg");
        Long second = upload("second.jpg", "image/jpeg");

        mockMvc.perform(get(UPLOAD_URL, myTrip.getId()).with(loginAs(me)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.length()").value(2))
            .andExpect(jsonPath("$.result[0].receiptId").value(second))
            .andExpect(jsonPath("$.result[1].receiptId").value(first))
            .andExpect(jsonPath("$.result[1].originalFilename").value("first.jpg"))
            .andExpect(jsonPath("$.result[1].status").value("UPLOADED"))
            .andExpect(jsonPath("$.result[1].createdAt").isNotEmpty())
            .andExpect(jsonPath("$.result[1].s3Key").doesNotExist());  // 저장 위치는 노출하지 않는다
    }

    @Test
    void 다른_회원의_여행이면_목록을_조회할_수_없다() throws Exception {
        mockMvc.perform(get(UPLOAD_URL, otherTrip.getId()).with(loginAs(me)))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("TRIP_404"));
    }

    @Test
    void 인식이_끝난_영수증의_초안을_순서대로_조회한다() throws Exception {
        Long receiptId = upload("a.jpg", "image/jpeg");
        Receipt receipt = em.find(Receipt.class, receiptId);
        receipt.startParsing();
        receipt.completeParsing("돈키호테", LocalDate.of(2026, 12, 25), "JPY");
        saveDraftItem(receipt, "山崎 12年", ItemCategory.LIQUOR, new BigDecimal("15000"), false);
        saveDraftItem(receipt, "알 수 없음", null, null, true);

        mockMvc.perform(get(RECEIPT_URL, receiptId).with(loginAs(me)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.status").value("READY"))
            .andExpect(jsonPath("$.result.storeName").value("돈키호테"))
            .andExpect(jsonPath("$.result.paymentDate").value("2026-12-25"))
            .andExpect(jsonPath("$.result.currency").value("JPY"))
            .andExpect(jsonPath("$.result.canRetry").value(false))
            .andExpect(jsonPath("$.result.items.length()").value(2))
            .andExpect(jsonPath("$.result.items[0].draftItemId").isNumber())
            .andExpect(jsonPath("$.result.items[0].itemName").value("山崎 12年"))
            .andExpect(jsonPath("$.result.items[0].suggestedCategory").value("LIQUOR"))
            .andExpect(jsonPath("$.result.items[0].unitPrice").value(15000))
            .andExpect(jsonPath("$.result.items[0].quantity").value(1))
            .andExpect(jsonPath("$.result.items[0].lowConfidence").value(false))
            .andExpect(jsonPath("$.result.items[1].suggestedCategory").isEmpty())
            .andExpect(jsonPath("$.result.items[1].lowConfidence").value(true));
    }

    @Test
    void 인식_전에는_빈_초안을_반환한다() throws Exception {
        mockMvc.perform(get(RECEIPT_URL, upload("a.jpg", "image/jpeg")).with(loginAs(me)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.status").value("UPLOADED"))
            .andExpect(jsonPath("$.result.canRetry").value(false))
            .andExpect(jsonPath("$.result.items").isEmpty());
    }

    @Test
    void 실패하면_이유와_재시도_가능_여부를_반환한다() throws Exception {
        Long receiptId = upload("a.jpg", "image/jpeg");
        Receipt receipt = em.find(Receipt.class, receiptId);
        receipt.startParsing();
        receipt.failParsing("인식하지 못했습니다.");

        mockMvc.perform(get(RECEIPT_URL, receiptId).with(loginAs(me)))
            .andExpect(jsonPath("$.result.status").value("FAILED"))
            .andExpect(jsonPath("$.result.failReason").value("인식하지 못했습니다."))
            .andExpect(jsonPath("$.result.canRetry").value(true));

        for (int i = 0; i < Receipt.MAX_RETRY_COUNT; i++) {
            receipt.startParsing();
            receipt.failParsing("인식하지 못했습니다.");
        }

        mockMvc.perform(get(RECEIPT_URL, receiptId).with(loginAs(me)))
            .andExpect(jsonPath("$.result.canRetry").value(false));
    }

    @Test
    void 다른_회원의_영수증이나_삭제한_영수증은_초안을_조회할_수_없다() throws Exception {
        Long receiptId = upload("a.jpg", "image/jpeg");

        mockMvc.perform(get(RECEIPT_URL, receiptId).with(loginAs(other)))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("RECEIPT_404"));

        em.find(Receipt.class, receiptId).delete();

        mockMvc.perform(get(RECEIPT_URL, receiptId).with(loginAs(me)))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("RECEIPT_404"));
    }

    @Test
    void 인식을_끈_환경에서_다시_시도하면_503을_반환한다() throws Exception {
        Long receiptId = upload("a.jpg", "image/jpeg");

        mockMvc.perform(post(RECEIPT_URL + "/retry", receiptId).with(loginAs(me)))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.code").value("RECEIPT_503"));
        mockMvc.perform(post(RECEIPT_URL + "/retry", receiptId))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void 검수한_품목을_한_번에_등록하고_영수증과_연결한다() throws Exception {
        Long receiptId = readyReceipt();

        confirm(receiptId, WHISKY, SNACK)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.length()").value(2))
            .andExpect(jsonPath("$.result[0].itemId").isNumber());

        List<PurchaseItem> items = purchaseItemRepository.findAllByTripIdAndDeletedAtIsNull(myTrip.getId());
        assertThat(items).extracting(PurchaseItem::getItemName).containsExactlyInAnyOrder("위스키", "과자");
        assertThat(items).allSatisfy(item -> assertThat(item.getReceipt().getId()).isEqualTo(receiptId));
        assertThat(items).extracting(item -> item.getRecipient().getName()).containsExactlyInAnyOrder("엄마", "본인");
        assertThat(em.find(Receipt.class, receiptId).getStatus()).isEqualTo(ReceiptStatus.CONFIRMED);
    }

    @Test
    void 이미_확정한_영수증은_다시_확정할_수_없다() throws Exception {
        Long receiptId = readyReceipt();
        confirm(receiptId, SNACK).andExpect(status().isOk());

        confirm(receiptId, SNACK)
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("RECEIPT_409_4"));

        assertThat(purchaseItemRepository.findAllByTripIdAndDeletedAtIsNull(myTrip.getId())).hasSize(1);
    }

    @Test
    void 인식이_끝나지_않았거나_내_영수증이_아니면_확정할_수_없다() throws Exception {
        confirm(upload("a.jpg", "image/jpeg"), SNACK)
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("RECEIPT_409_3"));

        mockMvc.perform(post(RECEIPT_URL + "/confirm", readyReceipt()).with(loginAs(other))
                .contentType(MediaType.APPLICATION_JSON).content("{\"items\":[" + SNACK + "]}"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("RECEIPT_404"));
    }

    @Test
    void 품목이_없거나_잘못된_품목이_있으면_확정하지_않는다() throws Exception {
        Long receiptId = readyReceipt();

        confirm(receiptId).andExpect(status().isBadRequest());
        confirm(receiptId, "null").andExpect(status().isBadRequest());
        confirm(receiptId, SNACK.replace("300", "-1")).andExpect(status().isBadRequest());
        confirm(receiptId, SNACK, WHISKY.replace("700", "null"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("ITEM_400"));

        assertThat(purchaseItemRepository.findAllByTripIdAndDeletedAtIsNull(myTrip.getId())).isEmpty();
        assertThat(em.find(Receipt.class, receiptId).getStatus()).isEqualTo(ReceiptStatus.READY);
    }

    @Test
    void 원본_이미지를_판별한_형식으로_반환한다() throws Exception {
        Long receiptId = upload("a.png", "text/html");

        mockMvc.perform(get(IMAGE_URL, receiptId).with(loginAs(me))
                .header(HttpHeaders.ACCEPT, IMG_ACCEPT))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.IMAGE_JPEG))
            .andExpect(content().bytes(JPEG))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"));

        // Swagger 는 Accept 로 application/json 을 보낸다
        mockMvc.perform(get(IMAGE_URL, receiptId).with(loginAs(me)).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.IMAGE_JPEG));
    }

    @Test
    void 다른_회원의_이미지는_조회할_수_없다() throws Exception {
        Long receiptId = upload("a.jpg", "image/jpeg");

        mockMvc.perform(get(IMAGE_URL, receiptId).with(loginAs(other)).header(HttpHeaders.ACCEPT, IMG_ACCEPT))
            .andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.code").value("RECEIPT_404"));
        mockMvc.perform(get(IMAGE_URL, receiptId))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void 삭제한_영수증은_목록과_이미지에서_조회되지_않는다() throws Exception {
        Long receiptId = upload("a.jpg", "image/jpeg");

        mockMvc.perform(delete(RECEIPT_URL, receiptId).with(loginAs(me))).andExpect(status().isOk());

        assertDeleted(receiptId);
        mockMvc.perform(get(UPLOAD_URL, myTrip.getId()).with(loginAs(me)))
            .andExpect(jsonPath("$.result.length()").value(0));
        mockMvc.perform(delete(RECEIPT_URL, receiptId).with(loginAs(me))).andExpect(status().isNotFound());
    }

    @Test
    void 확정한_영수증은_삭제할_수_없다() throws Exception {
        Long receiptId = upload("a.jpg", "image/jpeg");
        em.find(Receipt.class, receiptId).confirm();

        mockMvc.perform(delete(RECEIPT_URL, receiptId).with(loginAs(me)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("RECEIPT_409"));
    }

    @Test
    void 다른_회원의_영수증은_삭제할_수_없다() throws Exception {
        Long receiptId = upload("a.jpg", "image/jpeg");

        mockMvc.perform(delete(RECEIPT_URL, receiptId).with(loginAs(other)))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("RECEIPT_404"));
        assertThat(em.find(Receipt.class, receiptId).isDeleted()).isFalse();
    }

    @Test
    void 여행을_삭제하면_영수증도_함께_삭제된다() throws Exception {
        Long receiptId = upload("a.jpg", "image/jpeg");

        mockMvc.perform(delete("/api/v1/trips/{tripId}", myTrip.getId()).with(loginAs(me))).andExpect(status().isOk());

        assertDeleted(receiptId);
    }

    private void assertDeleted(Long receiptId) throws Exception {
        assertThat(em.find(Receipt.class, receiptId).isDeleted()).isTrue();
        mockMvc.perform(get(IMAGE_URL, receiptId).with(loginAs(me))).andExpect(status().isNotFound());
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

    private Long readyReceipt() throws Exception {
        Long receiptId = upload("a.jpg", "image/jpeg");
        Receipt receipt = em.find(Receipt.class, receiptId);
        receipt.startParsing();
        receipt.completeParsing("돈키호테", LocalDate.of(2026, 12, 25), "JPY");
        return receiptId;
    }

    private ResultActions confirm(Long receiptId, String... items) throws Exception {
        return mockMvc.perform(post(RECEIPT_URL + "/confirm", receiptId).with(loginAs(me))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"items\":[" + String.join(",", items) + "]}"));
    }

    private void saveDraftItem(Receipt receipt, String itemName, ItemCategory category, BigDecimal unitPrice,
                               boolean lowConfidence) {
        em.persist(ReceiptDraftItem.builder()
            .receipt(receipt)
            .itemName(itemName)
            .suggestedCategory(category)
            .unitPrice(unitPrice)
            .quantity(1)
            .confidenceScore(BigDecimal.ONE)
            .lowConfidence(lowConfidence)
            .build());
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
