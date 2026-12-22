package com.segwanbiseo.server.domain.regulation.ingestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.regulation.dto.request.RegulationSearchCondition;
import com.segwanbiseo.server.domain.regulation.dto.response.RegulationSearchResult;
import com.segwanbiseo.server.domain.regulation.entity.IndexStatus;
import com.segwanbiseo.server.domain.regulation.entity.RegulationCategory;
import com.segwanbiseo.server.domain.regulation.entity.RegulationDocument;
import com.segwanbiseo.server.domain.regulation.entity.SourceTier;
import com.segwanbiseo.server.domain.regulation.entity.TravelDirection;
import com.segwanbiseo.server.domain.regulation.entity.VerificationStatus;
import com.segwanbiseo.server.domain.regulation.repository.RegulationDocumentRepository;
import com.segwanbiseo.server.domain.regulation.service.RegulationSearchService;
import com.segwanbiseo.server.global.config.rag.RagConfig;
import java.time.LocalDate;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.health.registry.HealthContributorRegistry;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * 실제 PGVector 컨테이너로 적재와 검색을 함께 확인한다. Docker 가 꺼져 있으면 실패하지 않고 건너뛴다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class RegulationRagIntegrationTest {

    @Container
    private static final PostgreSQLContainer PGVECTOR = new PostgreSQLContainer(
        DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres")
    );

    @DynamicPropertySource
    static void ragProperties(DynamicPropertyRegistry registry) {
        registry.add("rag.enabled", () -> true);
        registry.add("rag.ingestion.on-startup", () -> false);
        registry.add("rag.pgvector.url", PGVECTOR::getJdbcUrl);
        registry.add("rag.pgvector.username", PGVECTOR::getUsername);
        registry.add("rag.pgvector.password", PGVECTOR::getPassword);
        registry.add("rag.embedding.base-url", () -> "http://localhost:1/v1");
        registry.add("rag.embedding.api-key", () -> "test-only");
        registry.add("rag.search.similarity-threshold", () -> 0.0);
    }

    @TestConfiguration
    static class FakeEmbeddingConfig {

        @Bean
        @Primary
        FakeEmbeddingModel fakeEmbeddingModel() {
            return new FakeEmbeddingModel();
        }
    }

    @Autowired
    private RegulationIngestionService ingestionService;

    @Autowired
    private RegulationSearchService searchService;

    @Autowired
    private RegulationDocumentRepository documentRepository;

    @Autowired
    private FakeEmbeddingModel embeddingModel;

    @Autowired
    private HealthContributorRegistry healthContributors;

    @Autowired
    private DataSource mainDataSource;

    @Autowired
    @Qualifier(RagConfig.PGVECTOR_JDBC_TEMPLATE)
    private JdbcTemplate pgVector;

    @BeforeEach
    void setUp() {
        pgVector.update("DELETE FROM " + RagConfig.VECTOR_TABLE);
        documentRepository.deleteAll();
        embeddingModel.broken = false;
        embeddingModel.embeddedTexts = 0;
    }

    @Test
    void RAG를_켜도_메인_DB는_그대로_업무용_DB를_쓴다() throws Exception {
        try (var connection = mainDataSource.getConnection()) {
            assertThat(connection.getMetaData().getDatabaseProductName()).isEqualTo("H2");
        }
    }

    @Test
    void PGVector_연결은_서버_상태_검사_대상에_들어가지_않는다() {
        // DataSource 가 둘로 보이면 db 항목이 묶음(composite)으로 바뀌고, PGVector 장애만으로 전체가 DOWN 이 된다
        assertThat(healthContributors.getContributor("db")).isInstanceOf(HealthIndicator.class);
    }

    @Test
    void 레포지토리의_정제_문서를_적재하고_질문으로_찾는다() {
        IngestionResult result = ingestionService.ingestAll();

        assertThat(result.failed()).isZero();
        assertThat(result.indexed()).isEqualTo((int) documentRepository.count());
        assertThat(documentRepository.findAll())
            .allSatisfy(document -> assertThat(document.getIndexStatus()).isEqualTo(IndexStatus.INDEXED));

        List<RegulationSearchResult> results = searchService.search(
            new RegulationSearchCondition("향수 별도 면세 한도", "KR", TravelDirection.ENTRY, null, List.of(ItemCategory.PERFUME))
        );

        // 가짜 임베딩은 의미를 모르므로 순위는 보지 않는다. 실제 순위는 RegulationGoldenSetEval 로 측정한다.
        assertThat(results).anySatisfy(found -> {
            assertThat(found.content()).contains("100mL");
            assertThat(found.sourceUrl()).startsWith("https://www.customs.go.kr");
            assertThat(found.sourceTier()).isEqualTo(SourceTier.B);
        });
    }

    @Test
    void 바뀌지_않은_문서는_다시_임베딩하지_않는다() {
        ingestionService.ingest(List.of(source("a.md", "향수", "## 한도\n- 100mL")));
        embeddingModel.embeddedTexts = 0;

        IngestionResult result = ingestionService.ingest(List.of(source("a.md", "향수", "## 한도\n- 100mL")));

        assertThat(result).isEqualTo(new IngestionResult(0, 1, 0, 0));
        assertThat(embeddingModel.embeddedTexts).isZero();
    }

    @Test
    void 문서가_바뀌면_이전_내용은_검색되지_않는다() {
        ingestionService.ingest(List.of(source("a.md", "향수", "## 한도\n- 60mL\n## 예외\n- 없음")));
        ingestionService.ingest(List.of(source("a.md", "향수", "## 한도\n- 100mL")));

        assertThat(contents("향수 한도")).containsExactly("[향수 > 한도]\n- 100mL");
        assertThat(documentRepository.findAll()).singleElement()
            .satisfies(document -> assertThat(document.getChunkCount()).isEqualTo(1));
    }

    @Test
    void 레포지토리에서_지운_문서는_검색과_목록에서_사라진다() {
        RegulationSource kept = source("a.md", "향수", "## 한도\n- 100mL");
        ingestionService.ingest(List.of(kept, source("b.md", "담배", "## 한도\n- 200개비")));

        IngestionResult result = ingestionService.ingest(List.of(kept));

        assertThat(result.removed()).isEqualTo(1);
        assertThat(contents("담배 한도")).containsExactly("[향수 > 한도]\n- 100mL");
        assertThat(documentRepository.findAll()).extracting(RegulationDocument::getTitle).containsExactly("향수");
    }

    @Test
    void 임베딩에_실패하면_FAILED로_남고_기존_내용으로_계속_검색된다() {
        ingestionService.ingest(List.of(source("a.md", "향수", "## 한도\n- 60mL")));
        RegulationSource changed = source("a.md", "향수", "## 한도\n- 100mL");

        embeddingModel.broken = true;
        assertThat(ingestionService.ingest(List.of(changed)).failed()).isEqualTo(1);
        assertThat(documentRepository.findAll()).singleElement()
            .satisfies(document -> assertThat(document.getIndexStatus()).isEqualTo(IndexStatus.FAILED));

        embeddingModel.broken = false;
        assertThat(contents("향수 한도")).containsExactly("[향수 > 한도]\n- 60mL");

        // 복구된 뒤 다시 실행하면 새 내용으로 맞춰진다
        assertThat(ingestionService.ingest(List.of(changed)).indexed()).isEqualTo(1);
        assertThat(contents("향수 한도")).containsExactly("[향수 > 한도]\n- 100mL");
    }

    @Test
    void 읽을_문서가_하나도_없으면_저장된_규정을_지우지_않고_실패한다() {
        ingestionService.ingest(List.of(source("a.md", "향수", "## 한도\n- 100mL")));

        assertThatThrownBy(() -> ingestionService.ingest(List.of())).isInstanceOf(IllegalStateException.class);
        assertThat(contents("향수 한도")).hasSize(1);
    }

    @Test
    void 검증되지_않은_문서와_시행_전_규정은_검색되지_않는다() {
        LocalDate today = LocalDate.now();
        ingestionService.ingest(List.of(
            source("pending.md", "미검증", "## 한도\n- 1", VerificationStatus.PENDING, TravelDirection.ENTRY, null, today),
            source("future.md", "시행 전", "## 한도\n- 2", VerificationStatus.VERIFIED, TravelDirection.ENTRY,
                today.plusDays(2), today),
            source("active.md", "시행 중", "## 한도\n- 3", VerificationStatus.VERIFIED, TravelDirection.ENTRY,
                today.minusDays(2), today)
        ));

        assertThat(contents("한도")).containsExactly("[시행 중 > 한도]\n- 3");
    }

    @Test
    void 입국과_출국_규정을_방향으로_구분한다() {
        LocalDate today = LocalDate.now();
        ingestionService.ingest(List.of(
            source("in.md", "입국 외화", "## 신고\n- 입국", VerificationStatus.VERIFIED, TravelDirection.ENTRY, null, today),
            source("out.md", "출국 외화", "## 신고\n- 출국", VerificationStatus.VERIFIED, TravelDirection.EXIT, null, today)
        ));

        assertThat(searchService.search(
            new RegulationSearchCondition("외화 신고", "KR", TravelDirection.EXIT, null, List.of())
        )).extracting(RegulationSearchResult::title).containsExactly("출국 외화");
    }

    @Test
    void 확인한_지_6개월이_지난_규정은_재확인이_필요하다고_표시한다() {
        ingestionService.ingest(List.of(source("old.md", "오래된 규정", "## 한도\n- 1", VerificationStatus.VERIFIED,
            TravelDirection.ENTRY, null, LocalDate.now().minusMonths(7))));

        assertThat(searchService.search(RegulationSearchCondition.of("한도")))
            .singleElement()
            .satisfies(result -> assertThat(result.needsRecheck()).isTrue());
    }

    @Test
    void 필터에_특수문자를_넣어도_다른_나라_규정이_노출되지_않는다() {
        ingestionService.ingest(List.of(source("a.md", "향수", "## 한도\n- 100mL")));

        for (String injected : List.of("' OR '1'='1", "JP\" || \"1\" == \"1", "KR'; DROP TABLE regulation_chunk; --")) {
            assertThat(searchService.search(new RegulationSearchCondition("한도", injected, null, null, List.of())))
                .isEmpty();
        }
        assertThat(contents("한도")).hasSize(1);
    }

    private List<String> contents(String query) {
        return searchService.search(RegulationSearchCondition.of(query)).stream()
            .map(RegulationSearchResult::content)
            .toList();
    }

    private RegulationSource source(String key, String title, String body) {
        return source(key, title, body, VerificationStatus.VERIFIED, TravelDirection.ENTRY, null, LocalDate.now());
    }

    private RegulationSource source(String key, String title, String body, VerificationStatus status,
                                    TravelDirection direction, LocalDate effectiveFrom, LocalDate checkedDate) {
        return new RegulationSource(key, title, RegulationCategory.DUTY_FREE, "KR", direction, List.of(), SourceTier.B,
            status, "ko", "https://example.com/rule", effectiveFrom, checkedDate, body);
    }
}
