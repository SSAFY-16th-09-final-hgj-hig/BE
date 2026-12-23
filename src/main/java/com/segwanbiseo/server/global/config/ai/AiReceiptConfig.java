package com.segwanbiseo.server.global.config.ai;

import com.segwanbiseo.server.domain.receipt.parsing.GmsReceiptParser;
import com.segwanbiseo.server.domain.receipt.parsing.ReceiptParser;
import com.segwanbiseo.server.global.config.rag.RagProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * GMS 키가 없는 환경에서도 서버가 뜨도록, 켠 환경에서만 영수증 인식 모델을 연결한다.
 */
@Configuration
@ConditionalOnProperty(prefix = "ai.receipt", name = "enabled", havingValue = "true")
public class AiReceiptConfig {

    private static final String OPENAI_PATH = "/api.openai.com/v1";

    @Bean
    public ReceiptParser receiptParser(RagProperties ragProperties, AiReceiptProperties receiptProperties) {
        return new GmsReceiptParser(
            ragProperties.embedding().gmsUrl() + OPENAI_PATH, ragProperties.embedding().apiKey(), receiptProperties
        );
    }
}
