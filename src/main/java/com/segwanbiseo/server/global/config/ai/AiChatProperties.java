package com.segwanbiseo.server.global.config.ai;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * AI 질의 설정. GMS 주소와 키는 임베딩과 같으므로 rag.embedding 값을 함께 쓴다.
 *
 * @param reasoningEffort 답변 전에 생각하는 정도. 높일수록 느려지고 출력 토큰을 더 쓴다
 */
@ConfigurationProperties(prefix = "ai.chat")
public record AiChatProperties(
    String model,
    String reasoningEffort,
    int maxOutputTokens,
    Duration timeout,
    int dailyLimit
) {
}
