package com.segwanbiseo.server.global.schema;

import static org.assertj.core.api.Assertions.assertThat;

import com.segwanbiseo.server.domain.policy.storage.RawSourceStorage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * 테스트 DB(H2)로는 MySQL 에서만 생기는 문제를 잡지 못한다.
 * 운영과 같은 MySQL 방언으로 DDL 을 만들어 컬럼 타입과 배포용 SQL 을 확인한다.
 */
@ActiveProfiles("test")
@SpringBootTest(properties = {
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MySQLDialect",
    "spring.jpa.properties.jakarta.persistence.schema-generation.scripts.action=create",
    "spring.jpa.properties.jakarta.persistence.schema-generation.scripts.create-target=" + MySqlSchemaTest.DDL_FILE,
    "spring.jpa.properties.hibernate.hbm2ddl.schema-generation.script.append=false",
    "spring.jpa.hibernate.ddl-auto=none"
})
class MySqlSchemaTest {

    static final String DDL_FILE = "build/schema/mysql-create.sql";
    private static final String DEPLOY_FILE = "docs/db/schema.sql";

    @Test
    void 배포용_SQL은_엔티티와_같다() throws IOException {
        assertThat(statements(DEPLOY_FILE))
            .as("엔티티를 바꿨다면 %s 를 %s 에 맞춰 고친다", DEPLOY_FILE, DDL_FILE)
            .containsExactlyInAnyOrderElementsOf(statements(DDL_FILE));
    }

    @Test
    void MySQL에서_원문_컬럼은_최대_크기를_담을_수_있는_MEDIUMBLOB이다() throws IOException {
        String createTable = statements(DDL_FILE).stream()
            .filter(statement -> statement.startsWith("create table raw_source_content"))
            .findFirst()
            .orElseThrow();

        // TINYBLOB 255B, BLOB 64KiB, MEDIUMBLOB 16MiB
        assertThat(createTable).contains("content mediumblob not null");
        assertThat(RawSourceStorage.MAX_CONTENT_BYTES).isLessThan(16 * 1024 * 1024);
    }

    /**
     * 주석과 줄바꿈 차이를 없앤 SQL 문 목록
     */
    private static List<String> statements(String file) throws IOException {
        String sql = Files.readAllLines(Path.of(file)).stream()
            .filter(line -> !line.startsWith("--"))
            .collect(Collectors.joining(" "));
        return Arrays.stream(sql.split(";"))
            .map(statement -> statement.replaceAll("\\s+", " ").replaceAll(" ?([(),]) ?", "$1").strip())
            .map(statement -> statement.toLowerCase(Locale.ROOT))
            .filter(statement -> !statement.isEmpty())
            .toList();
    }
}
