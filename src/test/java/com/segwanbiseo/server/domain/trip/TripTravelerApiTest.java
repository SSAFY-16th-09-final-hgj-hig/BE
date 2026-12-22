package com.segwanbiseo.server.domain.trip;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import com.segwanbiseo.server.domain.trip.entity.TripCountry;
import com.segwanbiseo.server.domain.trip.entity.TripTraveler;
import com.segwanbiseo.server.domain.trip.repository.TripTravelerRepository;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

// TODO(#32): X-Member-Id 대신 인증 회원으로 테스트하도록 교체
@WithMockUser
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TripTravelerApiTest {

    private static final String MEMBER_ID_HEADER = "X-Member-Id";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private TripTravelerRepository travelerRepository;

    private Member me;
    private Member other;
    private Trip tokyo;

    @BeforeEach
    void setUp() {
        me = saveMember("me@test.com", "인규", "KR");
        other = saveMember("other@test.com", "남", "US");
        tokyo = saveTrip(me, "JP");
    }

    @Test
    void 저장_전에는_회원_정보와_여행_정보로_만든_기본값을_보여준다() throws Exception {
        getTraveler(tokyo, me)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.configured").value(false))
            .andExpect(jsonPath("$.result.self").value(true))
            .andExpect(jsonPath("$.result.entryCountry").value("KR"))
            .andExpect(jsonPath("$.result.departureCountry").value("JP"))
            .andExpect(jsonPath("$.result.residenceCountry").doesNotExist())
            .andExpect(jsonPath("$.result.effectiveResidenceCountry").value("KR"))
            .andExpect(jsonPath("$.result.birthDate").doesNotExist());

        // 기본값을 보여줘도 저장되지는 않는다
        assertThat(travelerRepository.findByTripId(tokyo.getId())).isEmpty();
    }

    @Test
    void 방문국이_여러_개면_출발_국가_기본값은_비워_둔다() throws Exception {
        Trip europe = saveTrip(me, "FR", "IT");

        getTraveler(europe, me)
            .andExpect(jsonPath("$.result.departureCountry").doesNotExist());
    }

    @Test
    void 여행자_조건을_저장하면_조회로_확인할_수_있다() throws Exception {
        saveTraveler(tokyo, me, """
            {"entryCountry":"KR","departureCountry":"JP","birthDate":"1998-03-15",
             "departedAt":"2026-12-24T10:30:00+09:00","arrivedAt":"2026-12-28T18:10:00+09:00",
             "transportMode":"AIR","lastExemptionDate":"2026-10-03"}
            """)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.configured").value(true));

        getTraveler(tokyo, me)
            .andExpect(jsonPath("$.result.configured").value(true))
            .andExpect(jsonPath("$.result.self").value(true))
            .andExpect(jsonPath("$.result.entryCountry").value("KR"))
            .andExpect(jsonPath("$.result.departureCountry").value("JP"))
            .andExpect(jsonPath("$.result.effectiveResidenceCountry").value("KR"))
            .andExpect(jsonPath("$.result.birthDate").value("1998-03-15"))
            .andExpect(jsonPath("$.result.transportMode").value("AIR"))
            .andExpect(jsonPath("$.result.lastExemptionDate").value("2026-10-03"));
    }

    @Test
    void 입력한_시간대를_그대로_보존한다() throws Exception {
        saveTraveler(tokyo, me, """
            {"entryCountry":"KR","departedAt":"2026-12-24T10:30:00+09:00","arrivedAt":"2026-12-28T09:10:00-05:00"}
            """).andExpect(status().isOk());
        em.flush();
        em.clear();

        TripTraveler saved = travelerRepository.findByTripId(tokyo.getId()).orElseThrow();
        assertThat(saved.getDepartedAt()).isEqualTo(OffsetDateTime.parse("2026-12-24T10:30:00+09:00"));
        assertThat(saved.getArrivedAt()).isEqualTo(OffsetDateTime.parse("2026-12-28T09:10:00-05:00"));
    }

    @Test
    void 다른_사람이_여행자이면_이름과_거주국을_따로_저장한다() throws Exception {
        saveTraveler(tokyo, me, """
            {"travelerName":" 엄마 ","entryCountry":"KR","residenceCountry":"US"}
            """);

        getTraveler(tokyo, me)
            .andExpect(jsonPath("$.result.self").value(false))
            .andExpect(jsonPath("$.result.travelerName").value("엄마"))
            .andExpect(jsonPath("$.result.residenceCountry").value("US"))
            .andExpect(jsonPath("$.result.effectiveResidenceCountry").value("US"));
    }

    @Test
    void 다시_저장하면_전체가_교체되고_생략한_값은_비워진다() throws Exception {
        saveTraveler(tokyo, me, """
            {"travelerName":"엄마","entryCountry":"KR","birthDate":"1965-01-01","transportMode":"SEA"}
            """);
        saveTraveler(tokyo, me, """
            {"entryCountry":"JP"}
            """).andExpect(status().isOk());

        getTraveler(tokyo, me)
            .andExpect(jsonPath("$.result.self").value(true))
            .andExpect(jsonPath("$.result.entryCountry").value("JP"))
            .andExpect(jsonPath("$.result.birthDate").doesNotExist())
            .andExpect(jsonPath("$.result.transportMode").doesNotExist());
        assertThat(travelerRepository.count()).isEqualTo(1);
    }

    @Test
    void 입국_국가가_없거나_형식이_잘못되면_검증_에러를_반환한다() throws Exception {
        String[] invalid = {
            "{}",
            "{\"entryCountry\":\"kr\"}",
            "{\"entryCountry\":\"KOR\"}",
            "{\"entryCountry\":\"KR\",\"departureCountry\":\"j\"}",
            "{\"entryCountry\":\"KR\",\"birthDate\":\"2999-01-01\"}",
            "{\"entryCountry\":\"KR\",\"transportMode\":\"TRAIN\"}",
            "{\"entryCountry\":\"KR\",\"travelerName\":\"" + "가".repeat(31) + "\"}",
        };
        for (String body : invalid) {
            saveTraveler(tokyo, me, body).andExpect(status().isBadRequest());
        }
    }

    @Test
    void 존재하지_않는_국가_코드면_400을_반환한다() throws Exception {
        saveTraveler(tokyo, me, "{\"entryCountry\":\"XX\"}")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("TRIP_400_1"));
        saveTraveler(tokyo, me, "{\"entryCountry\":\"KR\",\"residenceCountry\":\"ZZ\"}")
            .andExpect(jsonPath("$.code").value("TRIP_400_1"));
    }

    @Test
    void 입국_시각이_출국_시각보다_빠르거나_같으면_400을_반환한다() throws Exception {
        saveTraveler(tokyo, me, """
            {"entryCountry":"KR","departedAt":"2026-12-28T10:00:00+09:00","arrivedAt":"2026-12-28T01:00:00Z"}
            """)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("TRIP_400_2"));
    }

    @Test
    void 마지막_면세_입국일이_이번_출국일보다_뒤면_400을_반환한다() throws Exception {
        saveTraveler(tokyo, me, """
            {"entryCountry":"KR","lastExemptionDate":"2026-12-25"}
            """)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("TRIP_400_3"));
    }

    @Test
    void 다른_회원의_여행에는_조회_저장할_수_없다() throws Exception {
        getTraveler(tokyo, other).andExpect(status().isNotFound());
        saveTraveler(tokyo, other, "{\"entryCountry\":\"KR\"}").andExpect(status().isNotFound());
        assertThat(travelerRepository.findByTripId(tokyo.getId())).isEmpty();
    }

    @Test
    void 삭제된_여행에는_조회할_수_없다() throws Exception {
        tokyo.delete();

        getTraveler(tokyo, me)
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("TRIP_404"));
    }

    private ResultActions getTraveler(Trip trip, Member member) throws Exception {
        return mockMvc.perform(get("/api/v1/trips/{tripId}/traveler", trip.getId())
            .header(MEMBER_ID_HEADER, member.getId()));
    }

    private ResultActions saveTraveler(Trip trip, Member member, String body) throws Exception {
        return mockMvc.perform(put("/api/v1/trips/{tripId}/traveler", trip.getId())
            .header(MEMBER_ID_HEADER, member.getId())
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
    }

    private Member saveMember(String email, String nickname, String residenceCountry) {
        Member member = Member.builder()
            .email(email)
            .passwordHash("hash")
            .nickname(nickname)
            .authProvider(AuthProvider.LOCAL)
            .residenceCountry(residenceCountry)
            .build();
        em.persist(member);
        return member;
    }

    private Trip saveTrip(Member member, String... countryCodes) {
        Trip trip = Trip.builder()
            .member(member)
            .title("여행")
            .departureDate(LocalDate.of(2026, 12, 24))
            .returnDate(LocalDate.of(2026, 12, 28))
            .build();
        em.persist(trip);
        for (String code : countryCodes) {
            em.persist(TripCountry.builder().trip(trip).countryCode(code).countryName(code).build());
        }
        return trip;
    }
}
