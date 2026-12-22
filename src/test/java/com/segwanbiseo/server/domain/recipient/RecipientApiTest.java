package com.segwanbiseo.server.domain.recipient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.item.entity.PurchaseChannel;
import com.segwanbiseo.server.domain.item.entity.PurchaseItem;
import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.recipient.entity.Recipient;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

// TODO: JWT 필터 도입 후 X-Member-Id 대신 인증 회원으로 테스트하도록 교체
@WithMockUser  // Security 적용으로 인증이 필요해져 인증된 사용자로 실행 (회원 구분은 X-Member-Id 헤더)
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RecipientApiTest {

    private static final String MEMBER_ID_HEADER = "X-Member-Id";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    private Member me;
    private Member other;

    @BeforeEach
    void setUp() {
        me = saveMember("me@test.com", "인규");
        other = saveMember("other@test.com", "남");
    }

    @Test
    void 처음_목록을_조회하면_본인_수취자가_자동으로_만들어진다() throws Exception {
        mockMvc.perform(get("/api/v1/recipients").header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.length()").value(1))
            .andExpect(jsonPath("$.result[0].name").value("본인"))
            .andExpect(jsonPath("$.result[0].isSelf").value(true));

        // 다시 조회해도 본인 수취자는 하나만 있다
        mockMvc.perform(get("/api/v1/recipients").header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(jsonPath("$.result.length()").value(1));
    }

    @Test
    void 수취자를_추가하면_본인_다음에_등록순으로_조회된다() throws Exception {
        createRecipient(me, "엄마");
        createRecipient(me, "팀장님");

        mockMvc.perform(get("/api/v1/recipients").header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(jsonPath("$.result.length()").value(3))
            .andExpect(jsonPath("$.result[0].isSelf").value(true))
            .andExpect(jsonPath("$.result[1].name").value("엄마"))
            .andExpect(jsonPath("$.result[1].isSelf").value(false))
            .andExpect(jsonPath("$.result[2].name").value("팀장님"));
    }

    @Test
    void 이름_앞뒤_공백은_제거하고_저장한다() throws Exception {
        createRecipient(me, "  엄마  ");

        mockMvc.perform(get("/api/v1/recipients").header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(jsonPath("$.result[1].name").value("엄마"));
    }

    @Test
    void 다른_회원의_수취자는_목록에_나오지_않는다() throws Exception {
        createRecipient(other, "남의 엄마");

        mockMvc.perform(get("/api/v1/recipients").header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(jsonPath("$.result.length()").value(1))
            .andExpect(jsonPath("$.result[0].name").value("본인"));
    }

    @Test
    void 같은_회원_안에서_이름이_중복되면_409를_반환한다() throws Exception {
        createRecipient(me, "엄마");

        mockMvc.perform(post("/api/v1/recipients")
                .header(MEMBER_ID_HEADER, me.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(" 엄마 ")))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("RECIPIENT_409"));
    }

    @Test
    void 본인이라는_이름으로는_수취자를_추가할_수_없다() throws Exception {
        mockMvc.perform(post("/api/v1/recipients")
                .header(MEMBER_ID_HEADER, me.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(" 본인 ")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("RECIPIENT_400_1"));
    }

    @Test
    void 목록_조회_전에_수취자를_추가해도_본인_수취자는_하나만_만들어진다() throws Exception {
        createRecipient(me, "엄마");

        mockMvc.perform(get("/api/v1/recipients").header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(jsonPath("$.result.length()").value(2))
            .andExpect(jsonPath("$.result[0].name").value("본인"))
            .andExpect(jsonPath("$.result[0].isSelf").value(true))
            .andExpect(jsonPath("$.result[1].name").value("엄마"));
    }

    @Test
    void 다른_회원과는_이름이_같아도_추가할_수_있다() throws Exception {
        createRecipient(other, "엄마");
        createRecipient(me, "엄마");
    }

    @Test
    void 이름이_비었거나_10자를_넘으면_검증_에러를_반환한다() throws Exception {
        mockMvc.perform(post("/api/v1/recipients")
                .header(MEMBER_ID_HEADER, me.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body("  ")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("COMMON_400_1"));

        mockMvc.perform(post("/api/v1/recipients")
                .header(MEMBER_ID_HEADER, me.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body("가".repeat(11))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.result[0].field").value("name"));
    }

    @Test
    void 수취자를_삭제하면_목록에서_빠지고_같은_이름으로_다시_추가할_수_있다() throws Exception {
        Long recipientId = createRecipient(me, "엄마");

        mockMvc.perform(delete("/api/v1/recipients/{recipientId}", recipientId).header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isSuccess").value(true));

        mockMvc.perform(get("/api/v1/recipients").header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(jsonPath("$.result.length()").value(1));

        createRecipient(me, "엄마");
    }

    @Test
    void 본인_수취자는_삭제할_수_없다() throws Exception {
        String response = mockMvc.perform(get("/api/v1/recipients").header(MEMBER_ID_HEADER, me.getId()))
            .andReturn().getResponse().getContentAsString();
        Long selfId = ((Number) JsonPath.read(response, "$.result[0].recipientId")).longValue();

        mockMvc.perform(delete("/api/v1/recipients/{recipientId}", selfId).header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("RECIPIENT_400"));
    }

    @Test
    void 품목에_쓰인_수취자는_삭제할_수_없다() throws Exception {
        Long recipientId = createRecipient(me, "엄마");
        saveItem(recipientId, false);

        mockMvc.perform(delete("/api/v1/recipients/{recipientId}", recipientId).header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("RECIPIENT_409_1"));
    }

    @Test
    void 삭제된_품목에만_쓰인_수취자는_삭제할_수_있다() throws Exception {
        Long recipientId = createRecipient(me, "엄마");
        saveItem(recipientId, true);

        mockMvc.perform(delete("/api/v1/recipients/{recipientId}", recipientId).header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(status().isOk());

        em.flush();
        em.clear();
        assertThat(em.find(Recipient.class, recipientId).isDeleted()).isTrue();
    }

    @Test
    void 다른_회원의_수취자는_삭제할_수_없다() throws Exception {
        Long recipientId = createRecipient(other, "남의 엄마");

        mockMvc.perform(delete("/api/v1/recipients/{recipientId}", recipientId).header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("RECIPIENT_404"));

        assertThat(em.find(Recipient.class, recipientId).isDeleted()).isFalse();
    }

    @Test
    void 이미_삭제한_수취자를_다시_삭제하면_404를_반환한다() throws Exception {
        Long recipientId = createRecipient(me, "엄마");

        mockMvc.perform(delete("/api/v1/recipients/{recipientId}", recipientId).header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(status().isOk());
        mockMvc.perform(delete("/api/v1/recipients/{recipientId}", recipientId).header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(status().isNotFound());
    }

    private Member saveMember(String email, String nickname) {
        Member member = Member.builder()
            .email(email)
            .passwordHash("hash")
            .nickname(nickname)
            .authProvider(AuthProvider.LOCAL)
            .build();
        em.persist(member);
        return member;
    }

    private void saveItem(Long recipientId, boolean deleted) {
        Trip trip = Trip.builder()
            .member(me)
            .title("도쿄 여행")
            .departureDate(LocalDate.of(2026, 12, 24))
            .returnDate(LocalDate.of(2026, 12, 28))
            .build();
        em.persist(trip);
        PurchaseItem item = PurchaseItem.builder()
            .trip(trip)
            .recipient(em.find(Recipient.class, recipientId))
            .itemName("향수")
            .category(ItemCategory.PERFUME)
            .currency("JPY")
            .unitPrice(new BigDecimal("12000.00"))
            .quantity(1)
            .volumeMl(new BigDecimal("50"))
            .purchaseChannel(PurchaseChannel.DUTY_FREE)
            .build();
        if (deleted) {
            item.delete();
        }
        em.persist(item);
        em.flush();
    }

    private String body(String name) {
        return """
            {"name":"%s"}
            """.formatted(name);
    }

    private Long createRecipient(Member member, String name) throws Exception {
        String response = mockMvc.perform(post("/api/v1/recipients")
                .header(MEMBER_ID_HEADER, member.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(name)))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

        return ((Number) JsonPath.read(response, "$.result.recipientId")).longValue();
    }
}
