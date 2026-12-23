package com.segwanbiseo.server.global.config.ai;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 영수증 인식 설정. GMS 주소와 키는 임베딩과 같으므로 rag.embedding 값을 함께 쓴다.
 */
@ConfigurationProperties(prefix = "ai.receipt")
public record AiReceiptProperties(
    boolean enabled,
    String model,
    String reasoningEffort,
    int maxOutputTokens,
    Duration timeout
) {
}
