package com.segwanbiseo.server.global.security;

import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.recipient.entity.Recipient;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import com.segwanbiseo.server.global.security.jwt.JwtProvider;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MemberIdSpoofingTest {  // X-Member-Id 헤더로 다른 회원을 사칭할 수 있는지 검증 (사칭 방지 테스트)

    private static final String SPOOFED_HEADER = "X-Member-Id";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JwtProvider jwtProvider;

    private Member me;
    private Member other;
    private Trip otherTrip;

    @BeforeEach
    void setUp() {
        me = saveMember("me@test.com", "회원본인");
        other = saveMember("other@test.com", "타인");
        otherTrip = saveTrip(other);
        entityManager.persist(Recipient.builder().member(other).name("타인의 지인").isSelf(false).build());
    }

    @Test
    void 헤더에_다른_회원_id를_넣어도_그_회원의_여행을_조회할_수_없다() throws Exception {
        mockMvc.perform(get("/api/v1/trips/{tripId}", otherTrip.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(me))
                .header(SPOOFED_HEADER, other.getId()))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("TRIP_404"));
    }

    @Test
    void 헤더에_다른_회원_id를_넣어도_그_회원의_품목을_조회할_수_없다() throws Exception {
        mockMvc.perform(get("/api/v1/trips/{tripId}/items", otherTrip.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(me))
                .header(SPOOFED_HEADER, other.getId()))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("TRIP_404"));
    }

    @Test
    void 헤더에_다른_회원_id를_넣어도_내_수취자만_조회된다() throws Exception {
        mockMvc.perform(get("/api/v1/recipients")
                .header(HttpHeaders.AUTHORIZATION, bearer(me))
                .header(SPOOFED_HEADER, other.getId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.length()").value(1))
            .andExpect(jsonPath("$.result[0].name").value("본인"));
    }

    @Test
    void 토큰_없이_회원_id_헤더만_보내면_401을_반환한다() throws Exception {
        mockMvc.perform(get("/api/v1/trips")
                .header(SPOOFED_HEADER, other.getId()))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("COMMON_401"));
    }

    private String bearer(Member member) {  // 실제 JWT를 발급해 필터까지 검증
        return "Bearer " + jwtProvider.createAccessToken(member.getId(), member.getRole());
    }

    private Member saveMember(String email, String nickname) {
        Member member = Member.builder()
            .email(email)
            .passwordHash("hash")
            .nickname(nickname)
            .authProvider(AuthProvider.LOCAL)
            .build();
        entityManager.persist(member);
        return member;
    }

    private Trip saveTrip(Member member) {
        Trip trip = Trip.builder()
            .member(member)
            .title("타인의 여행")
            .departureDate(LocalDate.of(2026, 12, 24))
            .returnDate(LocalDate.of(2026, 12, 28))
            .build();
        entityManager.persist(trip);
        return trip;
    }

}
