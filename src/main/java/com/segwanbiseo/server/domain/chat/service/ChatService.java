package com.segwanbiseo.server.domain.chat.service;

import com.segwanbiseo.server.domain.chat.dto.response.ChatResponse;
import com.segwanbiseo.server.domain.chat.dto.response.ChatSourceResponse;
import com.segwanbiseo.server.domain.chat.exception.ChatErrorCode;
import com.segwanbiseo.server.domain.chat.service.ChatUsageService.Reservation;
import com.segwanbiseo.server.domain.regulation.dto.request.RegulationSearchCondition;
import com.segwanbiseo.server.domain.regulation.dto.response.RegulationSearchResult;
import com.segwanbiseo.server.domain.regulation.service.RegulationSearchService;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.json.JsonMapper;

/**
 * 세관 질문에 규정을 근거로 답한다. (횟수 예약 → 규정 검색 → 답변 생성 → 로그 저장)
 *
 * <p>AI 호출이 최대 30초 걸리므로 이 클래스에는 트랜잭션을 걸지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatService {

    static final String DISCLAIMER = "참고용 안내이며, 최종 판단은 세관에 있습니다.";
    static final String NO_EVIDENCE_ANSWER =
        "확인된 근거가 없습니다. 정확한 내용은 관세청 상담(국번 없이 125)에서 확인해 주세요.";
    static final String REFUSED_ANSWER = "규정을 피하는 방법은 안내해 드릴 수 없습니다. "
        + "면세 한도를 넘거나 신고가 필요한 물품은 입국할 때 세관에 신고해 주세요. "
        + "신고 방법은 관세청 상담(국번 없이 125)에서 확인할 수 있습니다.";

    // RAG 를 끈 환경에는 없는 빈이라, 서버는 뜨고 질의만 503 이 되게 한다
    private final ObjectProvider<RegulationSearchService> regulationSearchService;
    private final ObjectProvider<AnswerGenerator> answerGenerator;
    private final ChatUsageService usageService;
    private final JsonMapper jsonMapper;

    public ChatResponse ask(Long memberId, String rawQuestion) {
        RegulationSearchService search = regulationSearchService.getIfAvailable();
        AnswerGenerator generator = answerGenerator.getIfAvailable();
        if (search == null || generator == null) {
            throw new GeneralException(ChatErrorCode.ANSWER_UNAVAILABLE);
        }

        String question = rawQuestion.strip();
        Reservation reservation = usageService.reserve(memberId, question);
        boolean completed = false;

        try {
            Answer answer = answer(search, generator, question);
            usageService.complete(reservation.chatId(), answer.text(), jsonMapper.writeValueAsString(answer.sources()));
            completed = true;

            return new ChatResponse(
                answer.text(), DISCLAIMER, answer.sources(),
                reservation.usage().remainingCount(), reservation.usage().dailyLimit()
            );
        } finally {
            if (!completed) {
                cancel(reservation);
            }
        }
    }

    private Answer answer(RegulationSearchService search, AnswerGenerator generator, String question) {
        List<RegulationSearchResult> regulations = search.search(RegulationSearchCondition.of(question));
        if (regulations.isEmpty()) {
            return new Answer(NO_EVIDENCE_ANSWER, List.of());
        }

        GeneratedAnswer generated = generate(generator, question, regulations);
        // 모델이 목록에 없는 번호를 답할 수 있어, 실제로 검색된 규정만 출처로 인정한다
        List<ChatSourceResponse> sources = generated.sourceNumbers().stream()
            .filter(number -> number != null && number >= 1 && number <= regulations.size())
            .distinct()
            .map(number -> ChatSourceResponse.from(regulations.get(number - 1)))
            .toList();

        if (generated.status() == GeneratedAnswer.Status.REFUSED) {
            return new Answer(REFUSED_ANSWER, sources);
        }
        // 출처를 대지 못한 답변은 지어낸 내용일 수 있어 보여주지 않는다
        if (generated.status() != GeneratedAnswer.Status.ANSWERED || sources.isEmpty()
            || generated.answer() == null || generated.answer().isBlank()) {
            return new Answer(NO_EVIDENCE_ANSWER, List.of());
        }
        return new Answer(generated.answer().strip(), sources);
    }

    private GeneratedAnswer generate(
        AnswerGenerator generator, String question, List<RegulationSearchResult> regulations
    ) {
        try {
            return generator.generate(question, regulations);
        } catch (RuntimeException exception) {
            // 오류 메시지에 질문이나 답변이 섞일 수 있어 종류와 상태 코드만 남긴다
            log.error("AI 답변 생성 실패: {} {}", exception.getClass().getSimpleName(),
                exception instanceof RestClientResponseException response ? response.getStatusCode() : "");
            throw new GeneralException(ChatErrorCode.ANSWER_UNAVAILABLE);
        }
    }

    // 취소까지 실패해도 원래 오류를 돌려준다. 남은 예약은 2분 뒤 횟수에서 빠진다
    private void cancel(Reservation reservation) {
        try {
            usageService.cancel(reservation.chatId());
        } catch (RuntimeException exception) {
            log.error("질문 횟수 예약 취소 실패: chatId={}", reservation.chatId(), exception);
        }
    }

    private record Answer(String text, List<ChatSourceResponse> sources) {
    }
}
