package com.segwanbiseo.server.global.config.ai;

import java.util.Map;
import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * 영수증 인식 전용 스레드 풀. AI 응답을 오래 기다려도 요청을 처리하는 스레드를 붙잡지 않는다.
 */
@Configuration
public class ReceiptParsingExecutorConfig {

    public static final String RECEIPT_PARSING_EXECUTOR = "receiptParsingExecutor";

    // defaultCandidate = false: 이름으로만 주입되게 해 Spring 이 만드는 기본 Executor 를 바꾸지 않는다
    @Bean(name = RECEIPT_PARSING_EXECUTOR, defaultCandidate = false)
    public ThreadPoolTaskExecutor receiptParsingExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(50);  // 영수증 id 만 대기하므로 이미지가 메모리에 쌓이지 않는다
        executor.setThreadNamePrefix("receipt-parsing-");
        executor.setTaskDecorator(ReceiptParsingExecutorConfig::withTraceId);
        return executor;
    }

    // 업로드 요청과 인식 로그를 같은 traceId 로 찾을 수 있게 한다
    private static Runnable withTraceId(Runnable task) {
        Map<String, String> context = MDC.getCopyOfContextMap();
        return () -> {
            if (context != null) {
                MDC.setContextMap(context);
            }
            try {
                task.run();
            } finally {
                MDC.clear();
            }
        };
    }
}
