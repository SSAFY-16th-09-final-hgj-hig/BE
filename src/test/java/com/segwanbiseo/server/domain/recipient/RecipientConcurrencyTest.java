package com.segwanbiseo.server.domain.recipient;

import static com.segwanbiseo.server.global.security.AuthMemberTestSupport.loginAs;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import com.segwanbiseo.server.domain.trip.repository.TripRepository;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * 여러 요청이 각자 커밋하는 상황을 봐야 하므로 @Transactional 로 되돌리지 않고, 끝난 뒤 직접 지운다.
 */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class RecipientConcurrencyTest {

    private static final int REQUESTS = 8;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private TripRepository tripRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Member me;
    private Trip trip;

    @BeforeEach
    void setUp() {
        me = memberRepository.save(Member.builder()
            .email("concurrent@test.com").passwordHash("hash").nickname("인규").authProvider(AuthProvider.LOCAL).build());
        trip = tripRepository.save(Trip.builder()
            .member(me).title("도쿄").departureDate(LocalDate.of(2026, 12, 24)).returnDate(LocalDate.of(2026, 12, 28))
            .build());
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("delete from purchase_item where trip_id = ?", trip.getId());
        jdbcTemplate.update("delete from recipient where member_id = ?", me.getId());
        jdbcTemplate.update("delete from trip where trip_id = ?", trip.getId());
        jdbcTemplate.update("delete from member where member_id = ?", me.getId());
    }

    @Test
    void 새_이름으로_품목을_동시에_등록해도_수취자는_한_명만_생긴다() {
        assertThat(sendTogether(() -> itemRequest("\"recipientName\":\"이모\","))).containsOnly(200);

        assertThat(recipientNames()).containsExactly("이모");
    }

    @Test
    void 수취자_없이_품목을_동시에_등록해도_본인은_한_명만_생긴다() {
        assertThat(sendTogether(() -> itemRequest(""))).containsOnly(200);

        assertThat(recipientNames()).containsExactly("본인");
    }

    @Test
    void 수취자_목록을_동시에_처음_조회해도_본인은_한_명만_생긴다() {
        assertThat(sendTogether(() -> get("/api/v1/recipients"))).containsOnly(200);

        assertThat(recipientNames()).containsExactly("본인");
    }

    @Test
    void 같은_이름의_수취자를_동시에_추가하면_하나만_성공한다() {
        List<Integer> statuses = sendTogether(() -> post("/api/v1/recipients")
            .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"이모\"}"));

        assertThat(statuses).filteredOn(status -> status == 200).hasSize(1);
        assertThat(statuses).filteredOn(status -> status == 409).hasSize(REQUESTS - 1);
        assertThat(recipientNames()).containsExactlyInAnyOrder("본인", "이모");
    }

    private MockHttpServletRequestBuilder itemRequest(String recipient) {
        return post("/api/v1/trips/{tripId}/items", trip.getId())
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {%s"itemName":"키링","category":"GENERAL","currency":"JPY","unitPrice":1000,
                 "purchaseChannel":"LOCAL"}
                """.formatted(recipient));
    }

    private List<Integer> sendTogether(Callable<MockHttpServletRequestBuilder> request) {
        Callable<Integer> task = () -> mockMvc.perform(request.call().with(loginAs(me)))
            .andReturn().getResponse().getStatus();
        try (ExecutorService executor = Executors.newFixedThreadPool(REQUESTS)) {
            return executor.invokeAll(Collections.nCopies(REQUESTS, task)).stream().map(future -> {
                try {
                    return future.get();
                } catch (Exception exception) {
                    throw new IllegalStateException(exception);
                }
            }).toList();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(exception);
        }
    }

    private List<String> recipientNames() {
        return jdbcTemplate.queryForList("select name from recipient where member_id = ?", String.class, me.getId());
    }
}
