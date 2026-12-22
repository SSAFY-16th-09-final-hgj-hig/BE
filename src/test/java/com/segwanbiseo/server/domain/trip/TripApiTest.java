package com.segwanbiseo.server.domain.trip;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
class TripApiTest {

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
    void 여행을_생성하고_상세_조회하면_방문국가와_작성자가_함께_나온다() throws Exception {
        Long tripId = createTrip(me, "도쿄 여행", "2026-12-24", "2026-12-28", "\"JP\",\"KR\"");

        mockMvc.perform(get("/api/v1/trips/{tripId}", tripId).header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.title").value("도쿄 여행"))
            .andExpect(jsonPath("$.result.departureDate").value("2026-12-24"))
            .andExpect(jsonPath("$.result.countries.length()").value(2))
            .andExpect(jsonPath("$.result.countries[0].countryCode").value("JP"))
            .andExpect(jsonPath("$.result.countries[0].countryName").value("일본"))
            .andExpect(jsonPath("$.result.writerNickname").value("인규"));
    }

    @Test
    void 중복된_국가_코드는_하나만_저장된다() throws Exception {
        Long tripId = createTrip(me, "도쿄 여행", "2026-12-24", "2026-12-28", "\"JP\",\"JP\"");

        mockMvc.perform(get("/api/v1/trips/{tripId}", tripId).header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(jsonPath("$.result.countries.length()").value(1));
    }

    @Test
    void 귀국일이_출국일보다_빠르면_예외가_발생한다() throws Exception {
        mockMvc.perform(post("/api/v1/trips")
                .header(MEMBER_ID_HEADER, me.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(tripBody("여행", "2026-12-28", "2026-12-24", "\"JP\"")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("TRIP_400"));
    }

    @Test
    void 존재하지_않는_국가_코드면_예외가_발생한다() throws Exception {
        mockMvc.perform(post("/api/v1/trips")
                .header(MEMBER_ID_HEADER, me.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(tripBody("여행", "2026-12-24", "2026-12-28", "\"ZZ\"")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("TRIP_400_1"));
    }

    @Test
    void 방문국가가_없으면_검증_에러를_반환한다() throws Exception {
        mockMvc.perform(post("/api/v1/trips")
                .header(MEMBER_ID_HEADER, me.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(tripBody("여행", "2026-12-24", "2026-12-28", "")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("COMMON_400_1"))
            .andExpect(jsonPath("$.result[0].field").value("countryCodes"));
    }

    @Test
    void 여행_목록은_본인_여행만_출국일_내림차순으로_조회된다() throws Exception {
        createTrip(me, "첫 여행", "2025-01-01", "2025-01-05", "\"JP\"");
        createTrip(me, "두번째 여행", "2025-06-01", "2025-06-05", "\"US\"");
        createTrip(other, "남의 여행", "2025-03-01", "2025-03-05", "\"FR\"");

        mockMvc.perform(get("/api/v1/trips").header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.totalElements").value(2))
            .andExpect(jsonPath("$.result.content[0].title").value("두번째 여행"))
            .andExpect(jsonPath("$.result.content[0].countries[0].countryCode").value("US"))
            .andExpect(jsonPath("$.result.content[1].title").value("첫 여행"));
    }

    @Test
    void 상태_필터로_진행_중과_지난_여행을_나눠_조회한다() throws Exception {
        LocalDate today = LocalDate.now();
        createTrip(me, "지난 여행", today.minusDays(10).toString(), today.minusDays(1).toString(), "\"JP\"");
        createTrip(me, "오늘 귀국", today.minusDays(3).toString(), today.toString(), "\"JP\"");

        mockMvc.perform(get("/api/v1/trips").param("status", "ONGOING").header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(jsonPath("$.result.totalElements").value(1))
            .andExpect(jsonPath("$.result.content[0].title").value("오늘 귀국"))
            .andExpect(jsonPath("$.result.content[0].ongoing").value(true));

        mockMvc.perform(get("/api/v1/trips").param("status", "PAST").header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(jsonPath("$.result.totalElements").value(1))
            .andExpect(jsonPath("$.result.content[0].title").value("지난 여행"))
            .andExpect(jsonPath("$.result.content[0].ongoing").value(false));
    }

    @Test
    void 여행을_수정하면_값과_방문국가가_교체된다() throws Exception {
        Long tripId = createTrip(me, "도쿄 여행", "2026-12-24", "2026-12-28", "\"JP\"");

        mockMvc.perform(put("/api/v1/trips/{tripId}", tripId)
                .header(MEMBER_ID_HEADER, me.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(tripBody("유럽 여행", "2026-12-25", "2026-12-31", "\"FR\",\"IT\"")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.tripId").value(tripId));

        mockMvc.perform(get("/api/v1/trips/{tripId}", tripId).header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(jsonPath("$.result.title").value("유럽 여행"))
            .andExpect(jsonPath("$.result.returnDate").value("2026-12-31"))
            .andExpect(jsonPath("$.result.countries.length()").value(2))
            .andExpect(jsonPath("$.result.countries[0].countryCode").value("FR"));
    }

    @Test
    void 다른_회원의_여행은_조회_수정_삭제할_수_없다() throws Exception {
        Long tripId = createTrip(other, "남의 여행", "2026-12-24", "2026-12-28", "\"JP\"");

        mockMvc.perform(get("/api/v1/trips/{tripId}", tripId).header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("TRIP_404"));

        mockMvc.perform(put("/api/v1/trips/{tripId}", tripId)
                .header(MEMBER_ID_HEADER, me.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(tripBody("탈취", "2026-12-24", "2026-12-28", "\"JP\"")))
            .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/trips/{tripId}", tripId).header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(status().isNotFound());

        assertThat(em.find(Trip.class, tripId).getTitle()).isEqualTo("남의 여행");
    }

    @Test
    void 여행을_삭제하면_목록에서_제외되고_하위_품목도_soft_delete_된다() throws Exception {
        Long tripId = createTrip(me, "도쿄 여행", "2026-12-24", "2026-12-28", "\"JP\"");
        Long itemId = saveItem(tripId);

        mockMvc.perform(delete("/api/v1/trips/{tripId}", tripId).header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isSuccess").value(true));

        mockMvc.perform(get("/api/v1/trips/{tripId}", tripId).header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/trips").header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(jsonPath("$.result.totalElements").value(0));

        em.flush();
        em.clear();
        assertThat(em.find(Trip.class, tripId).isDeleted()).isTrue();
        assertThat(em.find(PurchaseItem.class, itemId).isDeleted()).isTrue();
    }

    @Test
    void 여행명이_30자를_넘으면_검증_에러를_반환한다() throws Exception {
        mockMvc.perform(post("/api/v1/trips")
                .header(MEMBER_ID_HEADER, me.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(tripBody("가".repeat(31), "2026-12-24", "2026-12-28", "\"JP\"")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("COMMON_400_1"))
            .andExpect(jsonPath("$.result[0].field").value("title"));
    }

    @Test
    void 소문자_국가_코드는_검증_에러를_반환한다() throws Exception {
        mockMvc.perform(post("/api/v1/trips")
                .header(MEMBER_ID_HEADER, me.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(tripBody("여행", "2026-12-24", "2026-12-28", "\"jp\"")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("COMMON_400_1"));
    }

    @Test
    void 수정할_때도_귀국일이_출국일보다_빠르면_예외가_발생하고_값은_그대로다() throws Exception {
        Long tripId = createTrip(me, "도쿄 여행", "2026-12-24", "2026-12-28", "\"JP\"");

        mockMvc.perform(put("/api/v1/trips/{tripId}", tripId)
                .header(MEMBER_ID_HEADER, me.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(tripBody("수정", "2026-12-28", "2026-12-24", "\"JP\"")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("TRIP_400"));

        mockMvc.perform(get("/api/v1/trips/{tripId}", tripId).header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(jsonPath("$.result.title").value("도쿄 여행"));
    }

    @Test
    void 수정_요청에_메모가_없으면_메모가_비워진다() throws Exception {
        Long tripId = createTrip(me, "도쿄 여행", "2026-12-24", "2026-12-28", "\"JP\"");

        mockMvc.perform(put("/api/v1/trips/{tripId}", tripId)
                .header(MEMBER_ID_HEADER, me.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"title":"도쿄 여행","departureDate":"2026-12-24","returnDate":"2026-12-28","countryCodes":["JP"]}
                    """))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/trips/{tripId}", tripId).header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(jsonPath("$.result.memo").doesNotExist());
    }

    @Test
    void 이미_삭제한_여행을_다시_삭제하면_404를_반환한다() throws Exception {
        Long tripId = createTrip(me, "도쿄 여행", "2026-12-24", "2026-12-28", "\"JP\"");

        mockMvc.perform(delete("/api/v1/trips/{tripId}", tripId).header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(status().isOk());
        mockMvc.perform(delete("/api/v1/trips/{tripId}", tripId).header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("TRIP_404"));
    }

    @Test
    void 여행_목록은_페이징된다() throws Exception {
        createTrip(me, "여행1", "2025-01-01", "2025-01-02", "\"JP\"");
        createTrip(me, "여행2", "2025-02-01", "2025-02-02", "\"JP\"");
        createTrip(me, "여행3", "2025-03-01", "2025-03-02", "\"JP\"");

        mockMvc.perform(get("/api/v1/trips").param("page", "1").param("size", "2")
                .header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(jsonPath("$.result.content.length()").value(1))
            .andExpect(jsonPath("$.result.content[0].title").value("여행1"))
            .andExpect(jsonPath("$.result.totalElements").value(3))
            .andExpect(jsonPath("$.result.hasNext").value(false));
    }

    @Test
    void 잘못된_상태_필터_값이면_타입_에러를_반환한다() throws Exception {
        mockMvc.perform(get("/api/v1/trips").param("status", "UNKNOWN").header(MEMBER_ID_HEADER, me.getId()))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("COMMON_400_4"));
    }

    @Test
    void 회원_id_헤더가_없으면_요청이_거부된다() throws Exception {
        mockMvc.perform(get("/api/v1/trips"))
            .andExpect(status().isBadRequest());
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

    private Long saveItem(Long tripId) {
        Recipient recipient = Recipient.builder().member(me).name("본인").isSelf(true).build();
        em.persist(recipient);
        PurchaseItem item = PurchaseItem.builder()
            .trip(em.find(Trip.class, tripId))
            .recipient(recipient)
            .itemName("위스키")
            .category(ItemCategory.LIQUOR)
            .currency("JPY")
            .unitPrice(new BigDecimal("5000.00"))
            .quantity(1)
            .volumeMl(new BigDecimal("700"))
            .purchaseChannel(PurchaseChannel.LOCAL)
            .build();
        em.persist(item);
        em.flush();
        return item.getId();
    }

    private String tripBody(String title, String departureDate, String returnDate, String countryCodes) {
        return """
            {"title":"%s","departureDate":"%s","returnDate":"%s","countryCodes":[%s],"memo":"메모"}
            """.formatted(title, departureDate, returnDate, countryCodes);
    }

    private Long createTrip(Member member, String title, String departureDate, String returnDate,
                            String countryCodes) throws Exception {
        String response = mockMvc.perform(post("/api/v1/trips")
                .header(MEMBER_ID_HEADER, member.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(tripBody(title, departureDate, returnDate, countryCodes)))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

        return ((Number) JsonPath.read(response, "$.result.tripId")).longValue();
    }
}
