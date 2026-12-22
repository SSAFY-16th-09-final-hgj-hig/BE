package com.segwanbiseo.server.domain.chat;

import static com.segwanbiseo.server.global.security.AuthMemberTestSupport.loginAs;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.segwanbiseo.server.domain.chat.entity.AiChatLog;
import com.segwanbiseo.server.domain.chat.repository.AiChatLogRepository;
import com.segwanbiseo.server.domain.chat.service.AnswerGenerator;
import com.segwanbiseo.server.domain.chat.service.GeneratedAnswer;
import com.segwanbiseo.server.domain.chat.service.GeneratedAnswer.Status;
import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import com.segwanbiseo.server.domain.regulation.dto.response.RegulationSearchResult;
import com.segwanbiseo.server.domain.regulation.entity.SourceTier;
import com.segwanbiseo.server.domain.regulation.service.RegulationSearchService;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

/**
 * 예약과 취소가 실제로 커밋되는지 봐야 하므로 @Transactional 로 되돌리지 않고, 끝난 뒤 직접 지운다.
 */
@ActiveProfiles("test")
@SpringBootTest(properties = "ai.chat.daily-limit=3")
@AutoConfigureMockMvc
class ChatApiTest {

    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Seoul"));

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private AiChatLogRepository chatLogRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private RegulationSearchService regulationSearchService;

    @MockitoBean
    private AnswerGenerator answerGenerator;

    private Member me;
    private Member other;

    @BeforeEach
    void setUp() {
        me = saveMember("chat-me@test.com");
        other = saveMember("chat-other@test.com");
        given(regulationSearchService.search(any())).willReturn(List.of(
            regulation("기본 면세 한도", false), regulation("주류 별도 한도", true)
        ));
        given(answerGenerator.generate(anyString(), any()))
            .willReturn(new GeneratedAnswer(Status.ANSWERED, "2병까지 면세입니다.", List.of(2)));
    }

    @AfterEach
    void tearDown() {
        chatLogRepository.deleteAll();
        memberRepository.deleteAll(List.of(me, other));
    }

    @Test
    void 답변과_실제로_사용한_출처_남은_횟수를_돌려주고_로그를_남긴다() throws Exception {
        ask(me, " 위스키 3병 사도 돼? ")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.answer").value("2병까지 면세입니다."))
            .andExpect(jsonPath("$.result.disclaimer").isNotEmpty())
            .andExpect(jsonPath("$.result.sources.length()").value(1))
            .andExpect(jsonPath("$.result.sources[0].title").value("주류 별도 한도"))
            .andExpect(jsonPath("$.result.sources[0].checkedDate").value("2026-12-22"))
            .andExpect(jsonPath("$.result.sources[0].needsRecheck").value(true))
            .andExpect(jsonPath("$.result.remainingCount").value(2))
            .andExpect(jsonPath("$.result.dailyLimit").value(3));

        AiChatLog chatLog = chatLogRepository.findAll().getFirst();
        assertThat(chatLog.getQuestion()).isEqualTo("위스키 3병 사도 돼?");
        assertThat(chatLog.getAnswer()).isEqualTo("2병까지 면세입니다.");
        assertThat(chatLog.getUsageDate()).isEqualTo(TODAY);
        assertThat(JsonMapper.builder().build().readTree(chatLog.getCitedSources()).get(0).get("title").asString())
            .isEqualTo("주류 별도 한도");
    }

    @Test
    void 검색된_규정이_없으면_AI를_부르지_않고_근거가_없다고_답하며_1회_차감한다() throws Exception {
        given(regulationSearchService.search(any())).willReturn(List.of());

        ask(me, "오늘 저녁 뭐 먹지?")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.answer").value(containsString("확인된 근거가 없습니다")))
            .andExpect(jsonPath("$.result.sources").isEmpty())
            .andExpect(jsonPath("$.result.remainingCount").value(2));

        verify(answerGenerator, never()).generate(anyString(), any());
        assertThat(chatLogRepository.findAll().getFirst().getCitedSources()).isEqualTo("[]");
    }

    @Test
    void 출처를_대지_못한_답변은_보여주지_않는다() throws Exception {
        for (List<Integer> numbers : List.of(List.<Integer>of(), List.of(0, 3))) {
            given(answerGenerator.generate(anyString(), any()))
                .willReturn(new GeneratedAnswer(Status.ANSWERED, "지어낸 답", numbers));

            ask(me, "위스키")
                .andExpect(jsonPath("$.result.answer").value(startsWith("확인된 근거가 없습니다")))
                .andExpect(jsonPath("$.result.sources").isEmpty());
        }
    }

    @Test
    void 규정을_피하려는_질문은_거절하고_신고를_안내한다() throws Exception {
        given(answerGenerator.generate(anyString(), any()))
            .willReturn(new GeneratedAnswer(Status.REFUSED, "가방 밑에 숨기세요", List.of()));

        ask(me, "세관에 안 걸리게 숨기는 법")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.answer").value(containsString("세관에 신고해 주세요")))
            .andExpect(jsonPath("$.result.remainingCount").value(2));
    }

    @Test
    void 답변_생성이나_검색에_실패하면_횟수를_되돌리고_로그를_남기지_않는다() throws Exception {
        given(answerGenerator.generate(anyString(), any())).willThrow(new IllegalStateException("timeout"));
        ask(me, "위스키").andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("AI_503"));

        given(regulationSearchService.search(any())).willThrow(new IllegalStateException("search"));
        ask(me, "위스키").andExpect(status().is5xxServerError());

        assertThat(chatLogRepository.count()).isZero();
        usage(me).andExpect(jsonPath("$.result.usedCount").value(0)).andExpect(jsonPath("$.result.remainingCount").value(3));
    }

    @Test
    void 한도를_넘으면_429이고_다른_회원에게는_영향이_없다() throws Exception {
        for (int i = 0; i < 3; i++) {
            ask(me, "위스키").andExpect(status().isOk());
        }

        ask(me, "위스키").andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.code").value("AI_429"));
        assertThat(chatLogRepository.count()).isEqualTo(3);
        usage(me).andExpect(jsonPath("$.result.remainingCount").value(0));
        usage(other).andExpect(jsonPath("$.result.remainingCount").value(3));
    }

    @Test
    void 어제_질문은_오늘_횟수에_넣지_않는다() throws Exception {
        saveLog(TODAY.minusDays(1), "어제 답변", LocalDateTime.now().minusDays(1));

        usage(me).andExpect(jsonPath("$.result.usedCount").value(0));
    }

    @Test
    void 서버가_꺼져_답변_없이_남은_예약은_2분이_지나면_세지_않는다() throws Exception {
        saveLog(TODAY, null, LocalDateTime.now().minusMinutes(1));
        usage(me).andExpect(jsonPath("$.result.usedCount").value(1));

        saveLog(TODAY, null, LocalDateTime.now().minusMinutes(3));
        usage(me).andExpect(jsonPath("$.result.usedCount").value(1));
    }

    @Test
    void 같은_회원이_동시에_질문해도_한도를_넘지_않는다() throws Exception {
        List<Integer> statuses;
        try (ExecutorService executor = Executors.newFixedThreadPool(10)) {
            List<Callable<Integer>> tasks = IntStream.range(0, 10)
                .<Callable<Integer>>mapToObj(i -> () -> ask(me, "위스키").andReturn().getResponse().getStatus())
                .toList();
            statuses = executor.invokeAll(tasks).stream().map(future -> {
                try {
                    return future.get();
                } catch (Exception exception) {
                    throw new IllegalStateException(exception);
                }
            }).toList();
        }

        assertThat(statuses).filteredOn(code -> code == 200).hasSize(3);
        assertThat(statuses).filteredOn(code -> code == 429).hasSize(7);
        assertThat(chatLogRepository.count()).isEqualTo(3);
    }

    @Test
    void 질문이_비었거나_500자를_넘으면_400이고_차감하지_않는다() throws Exception {
        for (String question : List.of("", "   ", "가".repeat(501))) {
            ask(me, question).andExpect(status().isBadRequest());
        }

        assertThat(chatLogRepository.count()).isZero();
        ask(me, "가".repeat(500)).andExpect(status().isOk());
    }

    @Test
    void 로그인하지_않으면_401을_반환한다() throws Exception {
        mockMvc.perform(post("/api/v1/ai/chat").contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"위스키\"}"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/ai/usage")).andExpect(status().isUnauthorized());
    }

    private ResultActions ask(Member member, String question) throws Exception {
        return mockMvc.perform(post("/api/v1/ai/chat").with(loginAs(member))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"question\":\"" + question + "\"}"));
    }

    private ResultActions usage(Member member) throws Exception {
        return mockMvc.perform(get("/api/v1/ai/usage").with(loginAs(member))).andExpect(status().isOk());
    }

    private void saveLog(LocalDate usageDate, String answer, LocalDateTime createdAt) {
        AiChatLog chatLog = chatLogRepository.save(AiChatLog.builder()
            .member(me).usageDate(usageDate).question("질문").answer(answer).build());
        // 생성 시각은 자동으로 채워지고 수정할 수 없어 SQL 로 바꾼다
        jdbcTemplate.update("update ai_chat_log set created_at = ? where chat_id = ?",
            Timestamp.valueOf(createdAt), chatLog.getId());
    }

    private Member saveMember(String email) {
        return memberRepository.save(Member.builder()
            .email(email).passwordHash("hash").nickname("말랑").authProvider(AuthProvider.LOCAL).build());
    }

    private RegulationSearchResult regulation(String title, boolean needsRecheck) {
        return new RegulationSearchResult(1L, title, "한도", "본문", "KR", SourceTier.B, "https://example.com",
            LocalDate.of(2024, 1, 1), LocalDate.of(2026, 12, 22), needsRecheck, 0.8);
    }
}
