package com.segwanbiseo.server.domain.regulation.service;

import com.segwanbiseo.server.domain.regulation.dto.request.RegulationSearchCondition;
import com.segwanbiseo.server.domain.regulation.dto.response.RegulationSearchResult;
import com.segwanbiseo.server.domain.regulation.entity.SourceTier;
import com.segwanbiseo.server.domain.regulation.entity.VerificationStatus;
import com.segwanbiseo.server.domain.regulation.exception.RegulationErrorCode;
import com.segwanbiseo.server.domain.regulation.ingestion.RegulationMetadata;
import com.segwanbiseo.server.global.config.rag.RagProperties;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder.Op;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "rag", name = "enabled", havingValue = "true")
public class RegulationSearchServiceImpl implements RegulationSearchService {

    private static final int MAX_QUERY_LENGTH = 500;
    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    private final VectorStore vectorStore;
    private final RagProperties properties;

    @Override
    public List<RegulationSearchResult> search(RegulationSearchCondition condition) {
        String query = condition.query() == null ? "" : condition.query().strip();

        if (query.isEmpty() || query.length() > MAX_QUERY_LENGTH) {
            throw new GeneralException(RegulationErrorCode.INVALID_QUERY);
        }

        LocalDate today = LocalDate.now(KOREA);
        SearchRequest request = SearchRequest.builder()
            .query(query)
            .topK(properties.search().topK())
            .similarityThreshold(properties.search().similarityThreshold())
            .filterExpression(filter(condition, today))
            .build();

        List<Document> documents;
        try {
            documents = vectorStore.similaritySearch(request);
        } catch (RuntimeException exception) {
            // 질문 원문은 개인정보가 섞일 수 있어 로그에 남기지 않는다.
            log.error("규정 검색 실패", exception);
            throw new GeneralException(RegulationErrorCode.SEARCH_UNAVAILABLE);
        }

        return documents.stream().map(document -> toResult(document, today)).toList();
    }

    // 조건을 문자열로 이어 붙이지 않고 빌더로 만들어, 입력값이 필터 문법으로 해석되지 않게 한다.
    private Filter.Expression filter(RegulationSearchCondition condition, LocalDate today) {
        FilterExpressionBuilder builder = new FilterExpressionBuilder();

        Op filter = builder.and(
            builder.eq(RegulationMetadata.VERIFICATION_STATUS, VerificationStatus.VERIFIED.name()),
            builder.lte(RegulationMetadata.EFFECTIVE_DAY, today.toEpochDay())
        );

        if (condition.countryCode() != null) {
            filter = builder.and(filter, builder.eq(RegulationMetadata.COUNTRY_CODE, condition.countryCode()));
        }
        if (condition.direction() != null) {
            filter = builder.and(filter, builder.eq(RegulationMetadata.DIRECTION, condition.direction().name()));
        }
        if (condition.category() != null) {
            filter = builder.and(filter, builder.eq(RegulationMetadata.CATEGORY, condition.category().name()));
        }
        if (!condition.itemCategories().isEmpty()) {
            Object[] names = condition.itemCategories().stream().map(Enum::name).toArray();
            filter = builder.and(filter, builder.in(RegulationMetadata.ITEM_CATEGORIES, names));
        }
        return filter.build();
    }

    private RegulationSearchResult toResult(Document document, LocalDate today) {
        Map<String, Object> metadata = document.getMetadata();
        Object effectiveFrom = metadata.get(RegulationMetadata.EFFECTIVE_FROM);
        LocalDate checkedDate = LocalDate.parse(text(metadata, RegulationMetadata.CHECKED_DATE));

        return new RegulationSearchResult(
            ((Number) metadata.get(RegulationMetadata.DOCUMENT_ID)).longValue(),
            text(metadata, RegulationMetadata.TITLE),
            text(metadata, RegulationMetadata.SECTION),
            document.getText(),
            text(metadata, RegulationMetadata.COUNTRY_CODE),
            SourceTier.valueOf(text(metadata, RegulationMetadata.SOURCE_TIER)),
            text(metadata, RegulationMetadata.SOURCE_URL),
            effectiveFrom == null ? null : LocalDate.parse(effectiveFrom.toString()),
            checkedDate,
            checkedDate.plusMonths(properties.search().staleAfterMonths()).isBefore(today),
            document.getScore() == null ? 0 : document.getScore()
        );
    }

    private String text(Map<String, Object> metadata, String key) {
        return metadata.get(key).toString();
    }
}
