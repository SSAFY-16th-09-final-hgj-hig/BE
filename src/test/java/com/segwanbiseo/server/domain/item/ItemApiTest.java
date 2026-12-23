package com.segwanbiseo.server.domain.item;

import static com.segwanbiseo.server.global.security.AuthMemberTestSupport.loginAs;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ItemApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    private Member me;
    private Member other;
    private Trip myTrip;
    private Trip otherTrip;
    private Recipient mom;

    @BeforeEach
    void setUp() {
        me = saveMember("me@test.com", "인규");
        other = saveMember("other@test.com", "남");
        myTrip = saveTrip(me);
        otherTrip = saveTrip(other);
        mom = saveRecipient(me, "엄마");
    }

    @Test
    void 품목을_등록하면_단건_조회로_확인할_수_있다() throws Exception {
        Long itemId = createItem(myTrip, """
            {"recipientId":%d,"itemName":" 조니워커 블루 ","category":"LIQUOR","currency":"JPY",
             "unitPrice":25000.50,"quantity":2,"volumeMl":750,"purchaseChannel":"DUTY_FREE",
             "purchaseDate":"2026-12-25","memo":"아빠 선물"}
            """.formatted(mom.getId()));

        mockMvc.perform(get("/api/v1/items/{itemId}", itemId).with(loginAs(me)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.tripId").value(myTrip.getId()))
            .andExpect(jsonPath("$.result.recipientId").value(mom.getId()))
            .andExpect(jsonPath("$.result.recipientName").value("엄마"))
            .andExpect(jsonPath("$.result.itemName").value("조니워커 블루"))
            .andExpect(jsonPath("$.result.category").value("LIQUOR"))
            .andExpect(jsonPath("$.result.currency").value("JPY"))
            .andExpect(jsonPath("$.result.unitPrice").value(25000.50))
            .andExpect(jsonPath("$.result.quantity").value(2))
            .andExpect(jsonPath("$.result.totalPrice").value(50001.00))
            .andExpect(jsonPath("$.result.volumeMl").value(750))
            .andExpect(jsonPath("$.result.purchaseChannel").value("DUTY_FREE"))
            .andExpect(jsonPath("$.result.purchaseDate").value("2026-12-25"))
            .andExpect(jsonPath("$.result.memo").value("아빠 선물"));
    }

    @Test
    void 수취자와_수량을_생략하면_본인_수취자와_수량_1로_저장한다() throws Exception {
        Long itemId = createItem(myTrip, generalItem("키링"));

        mockMvc.perform(get("/api/v1/items/{itemId}", itemId).with(loginAs(me)))
            .andExpect(jsonPath("$.result.recipientName").value("본인"))
            .andExpect(jsonPath("$.result.quantity").value(1));

        // 본인 수취자는 하나만 만들어진다
        createItem(myTrip, generalItem("자석"));
        mockMvc.perform(get("/api/v1/recipients").with(loginAs(me)))
            .andExpect(jsonPath("$.result.length()").value(2));
    }

    @Test
    void 수취자_이름을_직접_입력하면_새로_추가하고_같은_이름은_다시_쓴다() throws Exception {
        Long first = createItem(myTrip, itemFor("  회사   김대리님 "));
        Long second = createItem(myTrip, itemFor("회사 김대리님"));
        Long existing = createItem(myTrip, itemFor(mom.getName()));

        for (Long itemId : new Long[]{first, second}) {
            mockMvc.perform(get("/api/v1/items/{itemId}", itemId).with(loginAs(me)))
                .andExpect(jsonPath("$.result.recipientName").value("회사 김대리님"));
        }
        mockMvc.perform(get("/api/v1/items/{itemId}", existing).with(loginAs(me)))
            .andExpect(jsonPath("$.result.recipientId").value(mom.getId()));
        // 본인, 엄마, 회사 김대리님
        mockMvc.perform(get("/api/v1/recipients").with(loginAs(me)))
            .andExpect(jsonPath("$.result.length()").value(3));
    }

    @Test
    void 수취자_이름이_본인이거나_공백이면_본인_수취자로_등록한다() throws Exception {
        for (String name : new String[]{"본인", "  "}) {
            Long itemId = createItem(myTrip, itemFor(name));

            mockMvc.perform(get("/api/v1/items/{itemId}", itemId).with(loginAs(me)))
                .andExpect(jsonPath("$.result.recipientName").value("본인"));
        }
        mockMvc.perform(get("/api/v1/recipients").with(loginAs(me)))
            .andExpect(jsonPath("$.result.length()").value(2));
    }

    @Test
    void 다른_회원의_수취자와_이름이_같아도_내_수취자를_새로_만든다() throws Exception {
        Recipient others = saveRecipient(other, "이모");
        Long itemId = createItem(myTrip, itemFor("이모"));

        mockMvc.perform(get("/api/v1/items/{itemId}", itemId).with(loginAs(me)))
            .andExpect(jsonPath("$.result.recipientName").value("이모"))
            .andExpect(jsonPath("$.result.recipientId").value(not(others.getId().intValue())));
    }

    @Test
    void 품목을_수정할_때도_수취자_이름을_직접_입력할_수_있다() throws Exception {
        Long itemId = createItem(myTrip, generalItem("키링"));

        mockMvc.perform(put("/api/v1/items/{itemId}", itemId)
                .with(loginAs(me))
                .contentType(MediaType.APPLICATION_JSON)
                .content(itemFor("대학 동기 지수")))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/items/{itemId}", itemId).with(loginAs(me)))
            .andExpect(jsonPath("$.result.recipientName").value("대학 동기 지수"));
    }

    @Test
    void 수취자_id와_이름을_함께_보내거나_이름이_30자를_넘으면_400을_반환한다() throws Exception {
        String both = """
            {"recipientId":%d,"recipientName":"이모","itemName":"상품","category":"GENERAL","currency":"USD",
             "unitPrice":10,"purchaseChannel":"LOCAL"}
            """.formatted(mom.getId());
        expectBadRequest(both, "ITEM_400_6");
        expectBadRequest(itemFor("가".repeat(31)), "COMMON_400_1");
        createItem(myTrip, itemFor("가".repeat(30)));
    }

    private void expectBadRequest(String body, String code) throws Exception {
        mockMvc.perform(post("/api/v1/trips/{tripId}/items", myTrip.getId())
                .with(loginAs(me))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value(code));
    }

    private static String itemFor(String recipientName) {
        return """
            {"recipientName":"%s","itemName":"상품","category":"GENERAL","currency":"USD","unitPrice":10,
             "purchaseChannel":"LOCAL"}
            """.formatted(recipientName);
    }

    @Test
    void 주류와_향수는_용량이_없으면_등록할_수_없다() throws Exception {
        for (String category : new String[]{"LIQUOR", "PERFUME"}) {
            mockMvc.perform(post("/api/v1/trips/{tripId}/items", myTrip.getId())
                    .with(loginAs(me))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {"itemName":"상품","category":"%s","currency":"USD","unitPrice":10,"purchaseChannel":"LOCAL"}
                        """.formatted(category)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ITEM_400"));
        }
    }

    @Test
    void 존재하지_않는_통화면_400을_반환한다() throws Exception {
        mockMvc.perform(post("/api/v1/trips/{tripId}/items", myTrip.getId())
                .with(loginAs(me))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"itemName":"상품","category":"GENERAL","currency":"ABC","unitPrice":10,"purchaseChannel":"LOCAL"}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("ITEM_400_1"));
    }

    @Test
    void 금액과_수량이_범위를_벗어나면_검증_에러를_반환한다() throws Exception {
        String[] invalidBodies = {
            """
            {"itemName":"상품","category":"GENERAL","currency":"USD","unitPrice":0,"purchaseChannel":"LOCAL"}
            """,
            """
            {"itemName":"상품","category":"GENERAL","currency":"USD","unitPrice":10.123,"purchaseChannel":"LOCAL"}
            """,
            """
            {"itemName":"상품","category":"GENERAL","currency":"USD","unitPrice":10,"quantity":0,"purchaseChannel":"LOCAL"}
            """,
            """
            {"itemName":"상품","category":"GENERAL","currency":"usd","unitPrice":10,"purchaseChannel":"LOCAL"}
            """,
            """
            {"itemName":" ","category":"GENERAL","currency":"USD","unitPrice":10,"purchaseChannel":"LOCAL"}
            """
        };
        for (String body : invalidBodies) {
            mockMvc.perform(post("/api/v1/trips/{tripId}/items", myTrip.getId())
                    .with(loginAs(me))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_400_1"));
        }
    }

    @Test
    void 다른_회원의_수취자는_지정할_수_없다() throws Exception {
        Recipient othersRecipient = saveRecipient(other, "남의 엄마");

        mockMvc.perform(post("/api/v1/trips/{tripId}/items", myTrip.getId())
                .with(loginAs(me))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"recipientId":%d,"itemName":"상품","category":"GENERAL","currency":"USD","unitPrice":10,"purchaseChannel":"LOCAL"}
                    """.formatted(othersRecipient.getId())))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("RECIPIENT_404"));
    }

    @Test
    void 다른_회원의_여행에는_품목을_등록하거나_조회할_수_없다() throws Exception {
        mockMvc.perform(post("/api/v1/trips/{tripId}/items", otherTrip.getId())
                .with(loginAs(me))
                .contentType(MediaType.APPLICATION_JSON)
                .content(generalItem("상품")))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("TRIP_404"));

        mockMvc.perform(get("/api/v1/trips/{tripId}/items", otherTrip.getId()).with(loginAs(me)))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("TRIP_404"));
    }

    @Test
    void 목록은_여행의_품목을_등록순으로_보여주고_필터는_AND_조건이다() throws Exception {
        createItem(myTrip, """
            {"recipientId":%d,"itemName":"위스키","category":"LIQUOR","currency":"JPY","unitPrice":10000,"volumeMl":700,"purchaseChannel":"DUTY_FREE"}
            """.formatted(mom.getId()));
        createItem(myTrip, """
            {"recipientId":%d,"itemName":"과자","category":"GENERAL","currency":"JPY","unitPrice":500,"purchaseChannel":"LOCAL"}
            """.formatted(mom.getId()));
        createItem(myTrip, """
            {"itemName":"향수","category":"PERFUME","currency":"USD","unitPrice":80,"volumeMl":50,"purchaseChannel":"DUTY_FREE"}
            """);
        createItem(otherTrip, other, generalItem("남의 여행 품목"));

        mockMvc.perform(get("/api/v1/trips/{tripId}/items", myTrip.getId()).with(loginAs(me)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.length()").value(3))
            .andExpect(jsonPath("$.result[0].itemName").value("위스키"))
            .andExpect(jsonPath("$.result[2].itemName").value("향수"));

        mockMvc.perform(get("/api/v1/trips/{tripId}/items", myTrip.getId())
                .with(loginAs(me))
                .param("recipientId", mom.getId().toString())
                .param("currency", "JPY"))
            .andExpect(jsonPath("$.result.length()").value(2));

        mockMvc.perform(get("/api/v1/trips/{tripId}/items", myTrip.getId())
                .with(loginAs(me))
                .param("purchaseChannel", "DUTY_FREE")
                .param("category", "PERFUME"))
            .andExpect(jsonPath("$.result.length()").value(1))
            .andExpect(jsonPath("$.result[0].itemName").value("향수"))
            .andExpect(jsonPath("$.result[0].recipientName").value("본인"));
    }

    @Test
    void 잘못된_필터_값이면_400을_반환한다() throws Exception {
        mockMvc.perform(get("/api/v1/trips/{tripId}/items", myTrip.getId())
                .with(loginAs(me))
                .param("category", "FOOD"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("COMMON_400_4"));
    }

    @Test
    void 품목을_수정하면_전체가_교체되고_수취자를_생략하면_본인으로_바뀐다() throws Exception {
        Long itemId = createItem(myTrip, """
            {"recipientId":%d,"itemName":"위스키","category":"LIQUOR","currency":"JPY","unitPrice":10000,"volumeMl":700,"purchaseChannel":"DUTY_FREE","memo":"메모"}
            """.formatted(mom.getId()));

        mockMvc.perform(put("/api/v1/items/{itemId}", itemId)
                .with(loginAs(me))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"itemName":"티셔츠","category":"GENERAL","currency":"USD","unitPrice":30,"quantity":3,"purchaseChannel":"LOCAL"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.itemId").value(itemId));

        mockMvc.perform(get("/api/v1/items/{itemId}", itemId).with(loginAs(me)))
            .andExpect(jsonPath("$.result.itemName").value("티셔츠"))
            .andExpect(jsonPath("$.result.category").value("GENERAL"))
            .andExpect(jsonPath("$.result.currency").value("USD"))
            .andExpect(jsonPath("$.result.quantity").value(3))
            .andExpect(jsonPath("$.result.volumeMl").doesNotExist())
            .andExpect(jsonPath("$.result.memo").doesNotExist())
            .andExpect(jsonPath("$.result.recipientName").value("본인"));
    }

    @Test
    void 수정_검증에_실패하면_기존_값이_유지된다() throws Exception {
        Long itemId = createItem(myTrip, generalItem("키링"));

        mockMvc.perform(put("/api/v1/items/{itemId}", itemId)
                .with(loginAs(me))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"itemName":"향수","category":"PERFUME","currency":"USD","unitPrice":80,"purchaseChannel":"DUTY_FREE"}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("ITEM_400"));

        mockMvc.perform(get("/api/v1/items/{itemId}", itemId).with(loginAs(me)))
            .andExpect(jsonPath("$.result.itemName").value("키링"));
    }

    @Test
    void 다른_회원의_품목은_조회_수정_삭제할_수_없다() throws Exception {
        Long othersItemId = createItem(otherTrip, other, generalItem("남의 품목"));

        mockMvc.perform(get("/api/v1/items/{itemId}", othersItemId).with(loginAs(me)))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("ITEM_404"));

        mockMvc.perform(put("/api/v1/items/{itemId}", othersItemId)
                .with(loginAs(me))
                .contentType(MediaType.APPLICATION_JSON)
                .content(generalItem("바꿔치기")))
            .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/items/{itemId}", othersItemId).with(loginAs(me)))
            .andExpect(status().isNotFound());

        assertThat(em.find(PurchaseItem.class, othersItemId).getItemName()).isEqualTo("남의 품목");
        assertThat(em.find(PurchaseItem.class, othersItemId).isDeleted()).isFalse();
    }

    @Test
    void 품목을_삭제하면_목록에서_빠지고_다시_조회하면_404를_반환한다() throws Exception {
        Long itemId = createItem(myTrip, generalItem("키링"));

        mockMvc.perform(delete("/api/v1/items/{itemId}", itemId).with(loginAs(me)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isSuccess").value(true));

        mockMvc.perform(get("/api/v1/trips/{tripId}/items", myTrip.getId()).with(loginAs(me)))
            .andExpect(jsonPath("$.result.length()").value(0));
        mockMvc.perform(get("/api/v1/items/{itemId}", itemId).with(loginAs(me)))
            .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/items/{itemId}", itemId).with(loginAs(me)))
            .andExpect(status().isNotFound());

        em.flush();
        em.clear();
        assertThat(em.find(PurchaseItem.class, itemId).isDeleted()).isTrue();
    }

    @Test
    void 품목을_삭제하면_그_품목에만_쓰인_수취자를_삭제할_수_있다() throws Exception {
        Long itemId = createItem(myTrip, """
            {"recipientId":%d,"itemName":"과자","category":"GENERAL","currency":"JPY","unitPrice":500,"purchaseChannel":"LOCAL"}
            """.formatted(mom.getId()));

        mockMvc.perform(delete("/api/v1/recipients/{recipientId}", mom.getId()).with(loginAs(me)))
            .andExpect(status().isConflict());

        mockMvc.perform(delete("/api/v1/items/{itemId}", itemId).with(loginAs(me)))
            .andExpect(status().isOk());
        em.flush();

        mockMvc.perform(delete("/api/v1/recipients/{recipientId}", mom.getId()).with(loginAs(me)))
            .andExpect(status().isOk());
    }

    @Test
    void 로그인하지_않으면_품목_목록을_조회할_수_없다() throws Exception {
        mockMvc.perform(get("/api/v1/trips/{tripId}/items", myTrip.getId()))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("COMMON_401"));
    }

    @Test
    void 계산용_속성을_함께_등록하고_조회할_수_있다() throws Exception {
        Long liquorId = createItem(myTrip, """
            {"itemName":"야마자키 12년","category":"LIQUOR","currency":"JPY","unitPrice":15000,"quantity":2,
             "volumeMl":700,"subcategory":"SPIRIT","alcoholPercent":43,"purchaseChannel":"DUTY_FREE"}
            """);
        Long tobaccoId = createItem(myTrip, """
            {"itemName":"말보로 1보루","category":"TOBACCO","currency":"JPY","unitPrice":6000,
             "subcategory":"CIGARETTE","piecesPerUnit":200,"purchaseChannel":"DUTY_FREE"}
            """);
        Long coatId = createItem(myTrip, """
            {"itemName":"코트","category":"GENERAL","currency":"JPY","unitPrice":30000,"taxClass":"CLOTHING",
             "massGram":1200,"purchaseChannel":"LOCAL"}
            """);

        mockMvc.perform(get("/api/v1/items/{itemId}", liquorId).with(loginAs(me)))
            .andExpect(jsonPath("$.result.subcategory").value("SPIRIT"))
            .andExpect(jsonPath("$.result.alcoholPercent").value(43))
            .andExpect(jsonPath("$.result.volumeMl").value(700))
            .andExpect(jsonPath("$.result.quantity").value(2));
        mockMvc.perform(get("/api/v1/items/{itemId}", tobaccoId).with(loginAs(me)))
            .andExpect(jsonPath("$.result.subcategory").value("CIGARETTE"))
            .andExpect(jsonPath("$.result.piecesPerUnit").value(200));
        mockMvc.perform(get("/api/v1/items/{itemId}", coatId).with(loginAs(me)))
            .andExpect(jsonPath("$.result.taxClass").value("CLOTHING"))
            .andExpect(jsonPath("$.result.massGram").value(1200))
            .andExpect(jsonPath("$.result.subcategory").doesNotExist());
    }

    @Test
    void 입국장_면세점에서_산_내국물품을_구분해_등록할_수_있다() throws Exception {
        Long domesticId = createItem(myTrip, """
            {"itemName":"홍삼","category":"GENERAL","currency":"USD","unitPrice":100,
             "purchaseChannel":"ARRIVAL_DUTY_FREE","domesticProduct":true}
            """);
        Long defaultId = createItem(myTrip, generalItem("초콜릿"));

        mockMvc.perform(get("/api/v1/items/{itemId}", domesticId).with(loginAs(me)))
            .andExpect(jsonPath("$.result.purchaseChannel").value("ARRIVAL_DUTY_FREE"))
            .andExpect(jsonPath("$.result.domesticProduct").value(true));
        mockMvc.perform(get("/api/v1/items/{itemId}", defaultId).with(loginAs(me)))
            .andExpect(jsonPath("$.result.domesticProduct").value(false));
    }

    @Test
    void 그룹_키를_생략하면_정규화한_품목명을_쓰고_지정하면_그_값을_쓴다() throws Exception {
        Long byName = createItem(myTrip, generalItem("  Tokyo   Banana "));
        Long explicit = createItem(myTrip, """
            {"itemName":"도쿄바나나 8개입","groupKey":" Tokyo Banana ","category":"GENERAL","currency":"JPY",
             "unitPrice":1000,"purchaseChannel":"LOCAL"}
            """);

        mockMvc.perform(get("/api/v1/items/{itemId}", byName).with(loginAs(me)))
            .andExpect(jsonPath("$.result.groupKey").doesNotExist())
            .andExpect(jsonPath("$.result.effectiveGroupKey").value("tokyo banana"));
        mockMvc.perform(get("/api/v1/items/{itemId}", explicit).with(loginAs(me)))
            .andExpect(jsonPath("$.result.groupKey").value("tokyo banana"))
            .andExpect(jsonPath("$.result.effectiveGroupKey").value("tokyo banana"));
    }

    @Test
    void 카테고리에_맞지_않는_속성은_등록할_수_없다() throws Exception {
        String[][] cases = {
            {"{\"itemName\":\"와인\",\"category\":\"LIQUOR\",\"volumeMl\":750,\"subcategory\":\"CIGAR\"", "ITEM_400_2"},
            {"{\"itemName\":\"초콜릿\",\"category\":\"GENERAL\",\"subcategory\":\"WINE\"", "ITEM_400_2"},
            {"{\"itemName\":\"향수\",\"category\":\"PERFUME\",\"volumeMl\":50,\"alcoholPercent\":80", "ITEM_400_3"},
            {"{\"itemName\":\"과자\",\"category\":\"GENERAL\",\"piecesPerUnit\":20", "ITEM_400_4"},
            {"{\"itemName\":\"위스키\",\"category\":\"LIQUOR\",\"volumeMl\":700,\"taxClass\":\"CLOTHING\"", "ITEM_400_5"},
        };
        for (String[] c : cases) {
            mockMvc.perform(post("/api/v1/trips/{tripId}/items", myTrip.getId())
                    .with(loginAs(me))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(c[0] + ",\"currency\":\"USD\",\"unitPrice\":10,\"purchaseChannel\":\"LOCAL\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(c[1]));
        }
    }

    @Test
    void 계산용_속성이_범위를_벗어나면_검증_에러를_반환한다() throws Exception {
        String[] invalid = {
            "\"category\":\"LIQUOR\",\"volumeMl\":700,\"alcoholPercent\":0",
            "\"category\":\"LIQUOR\",\"volumeMl\":700,\"alcoholPercent\":100.5",
            "\"category\":\"TOBACCO\",\"piecesPerUnit\":0",
            "\"category\":\"GENERAL\",\"massGram\":-1",
            "\"category\":\"GENERAL\",\"subcategory\":\"SAKE\"",
            "\"category\":\"GENERAL\",\"groupKey\":\"" + "a".repeat(101) + "\"",
        };
        for (String fields : invalid) {
            mockMvc.perform(post("/api/v1/trips/{tripId}/items", myTrip.getId())
                    .with(loginAs(me))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"itemName\":\"상품\"," + fields
                        + ",\"currency\":\"USD\",\"unitPrice\":10,\"purchaseChannel\":\"LOCAL\"}"))
                .andExpect(status().isBadRequest());
        }
    }

    @Test
    void 수정할_때_속성을_생략하면_비워진다() throws Exception {
        Long itemId = createItem(myTrip, """
            {"itemName":"와인","category":"LIQUOR","currency":"EUR","unitPrice":20,"volumeMl":750,
             "subcategory":"WINE","alcoholPercent":13.5,"groupKey":"보르도","purchaseChannel":"LOCAL"}
            """);

        mockMvc.perform(put("/api/v1/items/{itemId}", itemId)
                .with(loginAs(me))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"itemName":"와인","category":"LIQUOR","currency":"EUR","unitPrice":20,"volumeMl":750,"purchaseChannel":"LOCAL"}
                    """))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/items/{itemId}", itemId).with(loginAs(me)))
            .andExpect(jsonPath("$.result.subcategory").doesNotExist())
            .andExpect(jsonPath("$.result.alcoholPercent").doesNotExist())
            .andExpect(jsonPath("$.result.groupKey").doesNotExist())
            .andExpect(jsonPath("$.result.effectiveGroupKey").value("와인"));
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

    private Recipient saveRecipient(Member member, String name) {
        Recipient recipient = Recipient.builder().member(member).name(name).isSelf(false).build();
        em.persist(recipient);
        return recipient;
    }

    private String generalItem(String itemName) {
        return """
            {"itemName":"%s","category":"GENERAL","currency":"USD","unitPrice":10,"purchaseChannel":"LOCAL"}
            """.formatted(itemName);
    }

    private Long createItem(Trip trip, String body) throws Exception {
        return createItem(trip, me, body);
    }

    private Long createItem(Trip trip, Member member, String body) throws Exception {
        String response = mockMvc.perform(post("/api/v1/trips/{tripId}/items", trip.getId())
                .with(loginAs(member))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

        return ((Number) JsonPath.read(response, "$.result.itemId")).longValue();
    }
}
