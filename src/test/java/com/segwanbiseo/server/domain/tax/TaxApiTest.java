package com.segwanbiseo.server.domain.tax;

import static com.segwanbiseo.server.global.security.AuthMemberTestSupport.loginAs;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.segwanbiseo.server.domain.exchange.entity.ExchangeRate;
import com.segwanbiseo.server.domain.exchange.entity.RateSource;
import com.segwanbiseo.server.domain.item.entity.ItemAttributes;
import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.item.entity.ItemSubcategory;
import com.segwanbiseo.server.domain.item.entity.PurchaseChannel;
import com.segwanbiseo.server.domain.item.entity.PurchaseItem;
import com.segwanbiseo.server.domain.item.entity.TaxClass;
import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.policy.entity.CoverageLevel;
import com.segwanbiseo.server.domain.policy.event.PolicyChangedEvent;
import com.segwanbiseo.server.domain.policy.repository.JurisdictionCoverageRepository;
import com.segwanbiseo.server.domain.policy.seed.PolicySeedReader;
import com.segwanbiseo.server.domain.policy.seed.PolicySeedRegistrar;
import com.segwanbiseo.server.domain.policy.service.PolicyReader;
import com.segwanbiseo.server.domain.recipient.entity.Recipient;
import com.segwanbiseo.server.domain.recipient.repository.RecipientRepository;
import com.segwanbiseo.server.domain.tax.service.TaxPolicyCache;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import com.segwanbiseo.server.domain.trip.entity.TripTraveler;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * 면세 한도·예상 세액·수취자별 분배 API (#28). 실제 등록하는 한국 정책으로 계산하며,
 * 세액 기댓값은 관세청 예상세액 계산기 결과와 같다 (1 USD = 1,337.88 KRW, KcsCalculatorComparisonTest).
 */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TaxApiTest {

    private static final LocalDate RETURN_DATE = LocalDate.of(2026, 12, 28);
    private static final String SELF_REPORTED = "$.result.scenarios[?(@.scenario=='SELF_REPORTED')]";
    private static final String UNDECLARED = "$.result.scenarios[?(@.scenario=='UNDECLARED')]";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private PolicySeedReader seedReader;

    @Autowired
    private PolicySeedRegistrar seedRegistrar;

    @Autowired
    private PolicyReader policyReader;

    @Autowired
    private TaxPolicyCache policyCache;

    @Autowired
    private JurisdictionCoverageRepository coverageRepository;

    @Autowired
    private RecipientRepository recipientRepository;

    private Member me;
    private Recipient self;
    private Trip trip;

    @BeforeEach
    void setUp() {
        seedReader.readAll().forEach(seedRegistrar::register);
        // 테스트는 커밋하지 않고 되돌리므로 커밋 후 비우는 이벤트가 오지 않는다. 앞 테스트에서 채운 정책 캐시를 직접 비운다
        policyCache.evict(new PolicyChangedEvent());
        saveRate("USD", "1337.88", LocalDate.of(2026, 12, 27));
        saveRate("JPY", "10", LocalDate.of(2026, 12, 27));
        me = saveMember("me@test.com", "KR");
        self = save(Recipient.self(me));
        trip = saveTrip(me, RETURN_DATE);
    }

    // ---- X1 면세 한도 ----

    @Test
    void 기본_한도의_사용량과_초과_여부를_보여준다() throws Exception {
        PurchaseItem coat = item("코트", ItemCategory.GENERAL, "1000", taxClass(TaxClass.CLOTHING));

        call("allowance")
            .andExpect(jsonPath("$.result.basis.status").value("AVAILABLE"))
            .andExpect(jsonPath("$.result.basis.confirmed").value(true))
            .andExpect(jsonPath("$.result.basis.jurisdiction.code").value("KR"))
            .andExpect(jsonPath("$.result.rules[?(@.code=='KR_GENERAL')].status").value("EXCEEDED"))
            .andExpect(jsonPath("$.result.rules[?(@.code=='KR_GENERAL')].usages[0].limits[0].limit").value(800.0))
            .andExpect(jsonPath("$.result.rules[?(@.code=='KR_LIQUOR')].status").value("NO_ITEMS"))
            .andExpect(jsonPath("$.result.items[0].itemId").value(coat.getId()))
            .andExpect(jsonPath("$.result.items[0].value").value(1000.0))
            .andExpect(jsonPath("$.result.items[0].taxableValue").value(200.0));
    }

    @Test
    void 다른_통화의_품목은_입국일_세관_환율로_환산한다() throws Exception {
        save(purchase("가방", ItemCategory.GENERAL, "JPY", "66894", 2, self, ItemAttributes.none()));

        call("allowance")
            .andExpect(jsonPath("$.result.items[0].value").value(1000.0))
            .andExpect(jsonPath("$.result.basis.exchangeRates", hasSize(2)))
            .andExpect(jsonPath("$.result.basis.exchangeRates[0].official").value(true));
    }

    // ---- X2 예상 세액 ----

    @Test
    void 신고_상황별_예상_세액과_계산_근거를_보여준다() throws Exception {
        PurchaseItem coat = item("코트", ItemCategory.GENERAL, "1000", taxClass(TaxClass.CLOTHING));

        call("tax-estimate")
            .andExpect(jsonPath(SELF_REPORTED + ".total").value(33710))
            .andExpect(jsonPath(SELF_REPORTED + ".taxBeforeAdjustment").value(48160))
            .andExpect(jsonPath(SELF_REPORTED + ".adjustments[0].code").value("SELF_REPORT"))
            .andExpect(jsonPath(UNDECLARED + ".total").value(67420))
            .andExpect(jsonPath("$.result.summary.totalValue").value(1337880))
            .andExpect(jsonPath("$.result.summary.exemptValue").value(1070304))
            .andExpect(jsonPath("$.result.summary.taxableValue").value(267576))
            .andExpect(jsonPath("$.result.summary.deductedItemIds", contains(coat.getId().intValue())))
            .andExpect(jsonPath("$.result.items[0].rates[0].component").value("SIMPLE"))
            .andExpect(jsonPath("$.result.items[0].rates[0].rate").value(0.18))
            .andExpect(jsonPath("$.result.basis.confirmed").value(true))
            .andExpect(jsonPath("$.result.basis.policy.verifiedOn").value("2026-12-23"))
            .andExpect(jsonPath("$.result.basis.policy.sources[*].title", hasItem("관세법 시행규칙")))
            .andExpect(jsonPath("$.result.basis.exchangeRates[0].rate").value(1337.88))
            .andExpect(jsonPath("$.result.basis.disclaimer", containsString("참고용")));
    }

    @Test
    void 품목이_없으면_세액은_0원이다() throws Exception {
        call("tax-estimate")
            .andExpect(jsonPath("$.result.basis.confirmed").value(true))
            .andExpect(jsonPath(SELF_REPORTED + ".total").value(0));
    }

    @Test
    void 삭제한_품목은_계산하지_않는다() throws Exception {
        item("코트", ItemCategory.GENERAL, "1000", ItemAttributes.none()).delete();

        call("tax-estimate").andExpect(jsonPath("$.result.items", empty()));
    }

    // ---- 확정할 수 없는 경우 ----

    @Test
    void 술이_있는데_생년월일을_모르면_입력을_안내하고_입력하면_확정한다() throws Exception {
        PurchaseItem whisky = whisky("500", ItemSubcategory.WHISKY);

        for (String api : new String[] {"allowance", "tax-estimate", "tax-split"}) {
            call(api)
                .andExpect(jsonPath("$.result.basis.confirmed").value(false))
                .andExpect(jsonPath("$.result.basis.notices[0].code").value("MISSING_TRAVELER_INPUT"))
                .andExpect(jsonPath("$.result.basis.notices[0].fields", contains("birthDate")))
                .andExpect(jsonPath("$.result.basis.notices[0].ruleCodes", contains("KR_LIQUOR")));
        }

        saveTraveler(LocalDate.of(1998, 3, 15), "KR");

        call("tax-estimate")
            .andExpect(jsonPath("$.result.basis.confirmed").value(true))
            .andExpect(jsonPath("$.result.items[0].itemId").value(whisky.getId()))
            .andExpect(jsonPath(SELF_REPORTED + ".total").value(955050));
    }

    @Test
    void 미성년자의_술은_한도_이내여도_과세한다() throws Exception {
        whisky("100", ItemSubcategory.WHISKY);
        saveTraveler(LocalDate.of(2010, 1, 1), "KR");

        call("allowance")
            .andExpect(jsonPath("$.result.basis.confirmed").value(true))
            .andExpect(jsonPath("$.result.rules[?(@.code=='KR_LIQUOR')].status").value("INELIGIBLE"))
            .andExpect(jsonPath("$.result.items[0].taxableValue").value(100.0));
    }

    @Test
    void 담배_개비_수를_모르면_면세로_확정하지_않는다() throws Exception {
        saveTraveler(LocalDate.of(1998, 3, 15), "KR");
        PurchaseItem carton = item("담배 2보루", ItemCategory.TOBACCO, "100", subcategory(ItemSubcategory.CIGARETTE));

        for (String api : new String[] {"allowance", "tax-estimate"}) {
            call(api)
                .andExpect(jsonPath("$.result.basis.confirmed").value(false))
                .andExpect(jsonPath("$.result.basis.notices[0].code").value("MISSING_ITEM_INPUT"))
                .andExpect(jsonPath("$.result.basis.notices[0].fields", contains("piecesPerUnit")))
                .andExpect(jsonPath("$.result.basis.notices[0].itemIds", contains(carton.getId().intValue())));
        }
    }

    @Test
    void 과세되는_시가의_중량을_모르면_중량_입력을_안내한다() throws Exception {
        saveTraveler(LocalDate.of(1998, 3, 15), "KR");
        item("시가", ItemCategory.TOBACCO, "100",
            new ItemAttributes(ItemSubcategory.CIGAR, null, null, 60, null, null, false));

        call("allowance").andExpect(jsonPath("$.result.basis.confirmed").value(true));
        call("tax-estimate")
            .andExpect(jsonPath("$.result.basis.confirmed").value(false))
            .andExpect(jsonPath("$.result.basis.notices", hasSize(1)))
            .andExpect(jsonPath("$.result.basis.notices[0].fields", contains("massGram")));
    }

    @Test
    void 술의_종류를_모르거나_고가품이면_세액을_확정하지_않는다() throws Exception {
        saveTraveler(LocalDate.of(1998, 3, 15), "KR");
        whisky("500", null);
        item("명품 시계", ItemCategory.GENERAL, "9000", taxClass(TaxClass.WATCH));

        call("tax-estimate")
            .andExpect(jsonPath("$.result.basis.confirmed").value(false))
            .andExpect(jsonPath("$.result.basis.notices[*].code",
                containsInAnyOrder("UNKNOWN_TAX_RATE", "OVER_RATE_LIMIT")));
    }

    // ---- 지원 수준 ----

    @Test
    void 지원하지_않는_카테고리의_품목은_빼고_따로_알린다() throws Exception {
        saveTraveler(LocalDate.of(1998, 3, 15), "KR");
        changeCoverage(ItemCategory.LIQUOR, CoverageLevel.GUIDE_ONLY);
        PurchaseItem whisky = whisky("500", ItemSubcategory.WHISKY);
        item("코트", ItemCategory.GENERAL, "1000", taxClass(TaxClass.CLOTHING));

        call("allowance")
            .andExpect(jsonPath("$.result.rules[*].code", not(hasItem("KR_LIQUOR"))))
            .andExpect(jsonPath("$.result.basis.excludedItems", hasSize(1)));
        call("tax-estimate")
            .andExpect(jsonPath("$.result.basis.confirmed").value(false))
            .andExpect(jsonPath("$.result.basis.coverages.LIQUOR").value("GUIDE_ONLY"))
            .andExpect(jsonPath("$.result.basis.excludedItems[0].itemId").value(whisky.getId()))
            .andExpect(jsonPath("$.result.basis.excludedItems[0].reason").value("NOT_SUPPORTED"))
            .andExpect(jsonPath(SELF_REPORTED + ".total").value(33710));
    }

    @Test
    void 한도_판정까지만_지원하는_카테고리는_한도만_보여주고_세액에서는_뺀다() throws Exception {
        saveTraveler(LocalDate.of(1998, 3, 15), "KR");
        changeCoverage(ItemCategory.LIQUOR, CoverageLevel.ALLOWANCE_CHECK);
        whisky("500", ItemSubcategory.WHISKY);

        call("allowance")
            .andExpect(jsonPath("$.result.basis.confirmed").value(true))
            .andExpect(jsonPath("$.result.rules[?(@.code=='KR_LIQUOR')].status").value("EXCEEDED"));
        call("tax-estimate")
            .andExpect(jsonPath("$.result.items", empty()))
            .andExpect(jsonPath("$.result.basis.excludedItems[0].coverage").value("ALLOWANCE_CHECK"));
    }

    @Test
    void 환율이_없는_통화의_품목은_빼고_따로_알린다() throws Exception {
        save(purchase("기념품", ItemCategory.GENERAL, "MNT", "1000", 1, self, ItemAttributes.none()));

        call("allowance")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.basis.confirmed").value(false))
            .andExpect(jsonPath("$.result.basis.excludedItems[0].reason").value("EXCHANGE_RATE_NOT_FOUND"));
    }

    @Test
    void 입국일_환율이_아직_없으면_최근_환율로_계산했다고_알린다() throws Exception {
        trip = saveTrip(me, LocalDate.of(2026, 12, 31));
        em.flush();
        em.createQuery("update ExchangeRate r set r.validTo = :date").setParameter("date", RETURN_DATE).executeUpdate();
        em.clear();
        item("코트", ItemCategory.GENERAL, "1000", taxClass(TaxClass.CLOTHING));

        call("tax-estimate")
            .andExpect(jsonPath("$.result.basis.confirmed").value(true))
            .andExpect(jsonPath("$.result.basis.notices[0].code").value("EXCHANGE_RATE_SUBSTITUTED"));
    }

    // ---- 계산할 수 없는 관할 ----

    @ParameterizedTest
    @ValueSource(strings = {"allowance", "tax-estimate", "tax-split"})
    void 등록되지_않은_나라에_입국하면_계산하지_않는다(String api) throws Exception {
        item("코트", ItemCategory.GENERAL, "1000", ItemAttributes.none());
        saveTraveler(null, "JP");

        call(api)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.basis.status").value("JURISDICTION_NOT_SUPPORTED"))
            .andExpect(jsonPath("$.result.basis.confirmed").value(false))
            .andExpect(jsonPath("$.result.basis.entryCountry").value("JP"));
    }

    @Test
    void 입국일에_시행_중인_정책이_없으면_계산하지_않는다() throws Exception {
        trip = saveTrip(me, LocalDate.of(2027, 1, 1));

        call("tax-estimate")
            .andExpect(jsonPath("$.result.basis.status").value("POLICY_NOT_AVAILABLE"))
            .andExpect(jsonPath("$.result.basis.jurisdiction.code").value("KR"))
            .andExpect(jsonPath("$.result.scenarios", empty()));
    }

    @Test
    void 승인이_끝난_정책은_쓰지_않는다() throws Exception {
        policyReader.findApplicableVersion("KR", RETURN_DATE).orElseThrow().expire();

        call("allowance").andExpect(jsonPath("$.result.basis.status").value("POLICY_NOT_AVAILABLE"));
    }

    @Test
    void 입국_국가를_모르면_입력이_필요하다고_알린다() throws Exception {
        me = saveMember("unknown@test.com", null);
        trip = saveTrip(me, RETURN_DATE);

        call("allowance").andExpect(jsonPath("$.result.basis.status").value("ENTRY_COUNTRY_REQUIRED"));
    }

    // ---- X3 수취자별 분배 ----

    @Test
    void 세액을_수취자별_과세_대상_비율로_나누고_청구_내역을_만든다() throws Exception {
        Recipient mother = save(Recipient.builder().member(me).name("엄마").build());
        item("코트", ItemCategory.GENERAL, "1000", taxClass(TaxClass.CLOTHING));
        save(purchase("스카프", ItemCategory.GENERAL, "USD", "500", 1, mother, taxClass(TaxClass.CLOTHING)));

        // 의류 1,500 중 코트 1,000 에서 800 을 공제 -> 과세 200 : 500
        // 물품마다 10원 미만 버림: 33,710 + 84,280 = 117,990. 2 : 5 로 나눠 10원 미만을 버리고 끝전 10원은 본인이 낸다
        call("tax-split")
            .andExpect(jsonPath("$.result.basis.confirmed").value(true))
            .andExpect(jsonPath("$.result.recipients[0].self").value(true))
            .andExpect(jsonPath("$.result.recipients[0].taxableValue").value(267576))
            .andExpect(jsonPath("$.result.recipients[1].name").value("엄마"))
            .andExpect(jsonPath("$.result.recipients[1].itemTotal").value(668940))
            .andExpect(jsonPath("$.result.recipients[1].taxableValue").value(668940))
            .andExpect(jsonPath("$.result.scenarios[0].scenario").value("SELF_REPORTED"))
            .andExpect(jsonPath("$.result.scenarios[0].total").value(117990))
            .andExpect(jsonPath("$.result.scenarios[0].shares[0].taxShare").value(33720))
            .andExpect(jsonPath("$.result.scenarios[0].shares[1].taxShare").value(84270))
            .andExpect(jsonPath("$.result.scenarios[0].shares[1].billingAmount").value(753210))
            .andExpect(jsonPath("$.result.scenarios[0].shares[1].billingText").value("""
                [도쿄 여행] 엄마 청구 내역
                - 스카프 x 1: 668,940원
                품목 합계: 668,940원
                분담 세금 (자진신고): 84,270원
                청구 금액: 753,210원
                ※ 세관 환율로 계산한 예상 금액입니다."""));
    }

    @Test
    void 본인_수취자가_없어도_조회하면서_만들지_않는다() throws Exception {
        me = saveMember("noself@test.com", "KR");
        trip = saveTrip(me, RETURN_DATE);
        Recipient friend = save(Recipient.builder().member(me).name("친구").build());
        save(purchase("코트", ItemCategory.GENERAL, "USD", "1000", 1, friend, taxClass(TaxClass.CLOTHING)));

        call("tax-split")
            .andExpect(jsonPath("$.result.recipients[0].recipientId").doesNotExist())
            .andExpect(jsonPath("$.result.recipients[0].name").value("본인"))
            .andExpect(jsonPath("$.result.recipients[0].self").value(true))
            .andExpect(jsonPath("$.result.scenarios[0].shares[1].taxShare").value(33710));
        assertThat(recipientRepository.findFirstByMemberIdAndIsSelfTrueAndDeletedAtIsNullOrderByIdAsc(me.getId()))
            .isEmpty();
    }

    // ---- 권한 ----

    @ParameterizedTest
    @ValueSource(strings = {"allowance", "tax-estimate", "tax-split"})
    void 다른_회원의_여행은_404_이고_로그인하지_않으면_401_이다(String api) throws Exception {
        Member other = saveMember("other@test.com", "KR");

        mockMvc.perform(get("/api/v1/trips/{tripId}/" + api, trip.getId()).with(loginAs(other)))
            .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/trips/{tripId}/" + api, trip.getId()))
            .andExpect(status().isUnauthorized());
    }

    // ---- 준비 ----

    private ResultActions call(String api) throws Exception {
        em.flush();
        em.clear();
        return mockMvc.perform(get("/api/v1/trips/{tripId}/" + api, trip.getId()).with(loginAs(me)));
    }

    private <T> T save(T entity) {
        em.persist(entity);
        return entity;
    }

    private static ItemAttributes taxClass(TaxClass taxClass) {
        return new ItemAttributes(null, null, null, null, null, taxClass, false);
    }

    private static ItemAttributes subcategory(ItemSubcategory subcategory) {
        return new ItemAttributes(subcategory, null, null, null, null, null, false);
    }

    private PurchaseItem item(String name, ItemCategory category, String usd, ItemAttributes attributes) {
        return save(purchase(name, category, "USD", usd, 1, self, attributes));
    }

    private PurchaseItem whisky(String usd, ItemSubcategory subcategory) {
        return item("위스키", ItemCategory.LIQUOR, usd, subcategory(subcategory));
    }

    private PurchaseItem purchase(String name, ItemCategory category, String currency, String price, int quantity,
                                  Recipient recipient, ItemAttributes attributes) {
        return PurchaseItem.builder()
            .trip(trip).recipient(recipient).itemName(name).category(category).currency(currency)
            .unitPrice(new BigDecimal(price)).quantity(quantity)
            .volumeMl(category == ItemCategory.LIQUOR ? BigDecimal.valueOf(700) : null)
            .purchaseChannel(PurchaseChannel.values()[0]).attributes(attributes)
            .build();
    }

    private void saveTraveler(LocalDate birthDate, String entryCountry) {
        save(TripTraveler.builder().trip(em.getReference(Trip.class, trip.getId())).entryCountry(entryCountry)
            .birthDate(birthDate).build());
    }

    private void changeCoverage(ItemCategory category, CoverageLevel level) {
        coverageRepository.findByJurisdictionAndCategory(policyReader.getJurisdiction("KR"), category)
            .orElseThrow().changeLevel(level);
    }

    private void saveRate(String currency, String rate, LocalDate validFrom) {
        save(ExchangeRate.builder().source(RateSource.KCS).baseCurrency(currency).quoteCurrency("KRW")
            .rate(new BigDecimal(rate)).validFrom(validFrom).validTo(validFrom.plusDays(6))
            .fetchedAt(LocalDateTime.of(2026, 12, 26, 6, 0)).build());
    }

    private Member saveMember(String email, String residenceCountry) {
        return save(Member.builder().email(email).passwordHash("hash").nickname("인규")
            .authProvider(AuthProvider.LOCAL).residenceCountry(residenceCountry).build());
    }

    private Trip saveTrip(Member member, LocalDate returnDate) {
        return save(Trip.builder().member(member).title("도쿄 여행")
            .departureDate(LocalDate.of(2026, 12, 24)).returnDate(returnDate).build());
    }
}
