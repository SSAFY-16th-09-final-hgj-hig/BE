package com.segwanbiseo.server.global.config.ai;

import com.segwanbiseo.server.domain.chat.service.AnswerGenerator;
import com.segwanbiseo.server.domain.chat.service.GmsAnswerGenerator;
import com.segwanbiseo.server.global.config.rag.RagProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 답변은 검색된 규정이 있어야 만들 수 있으므로 RAG 를 켠 환경에서만 텍스트 모델을 연결한다.
 */
@Configuration
@ConditionalOnProperty(prefix = "rag", name = "enabled", havingValue = "true")
public class AiChatConfig {

    private static final String OPENAI_PATH = "/api.openai.com/v1";

    @Bean
    public AnswerGenerator answerGenerator(RagProperties ragProperties, AiChatProperties chatProperties) {
        return new GmsAnswerGenerator(
            ragProperties.embedding().gmsUrl() + OPENAI_PATH, ragProperties.embedding().apiKey(), chatProperties
        );
    }
}
