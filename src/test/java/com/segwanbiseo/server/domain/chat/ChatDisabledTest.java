package com.segwanbiseo.server.domain.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.segwanbiseo.server.domain.chat.exception.ChatErrorCode;
import com.segwanbiseo.server.domain.chat.service.ChatService;
import com.segwanbiseo.server.global.exception.GeneralException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
@SpringBootTest
class ChatDisabledTest {

    @Autowired
    private ChatService chatService;

    @Test
    void RAG를_끈_환경에서도_서버는_뜨고_질의만_503이_된다() {
        assertThatThrownBy(() -> chatService.ask(1L, "위스키"))
            .isInstanceOfSatisfying(GeneralException.class, exception ->
                assertThat(exception.getErrorCode())
                    .isEqualTo(ChatErrorCode.ANSWER_UNAVAILABLE));
    }
}
