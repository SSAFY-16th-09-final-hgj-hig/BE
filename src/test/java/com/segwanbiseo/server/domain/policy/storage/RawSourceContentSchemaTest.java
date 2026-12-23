package com.segwanbiseo.server.domain.policy.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * 테스트 DB(H2)는 BLOB 크기를 제한하지 않아 MySQL 컬럼 크기 문제를 잡지 못한다.
 * 운영과 같은 MySQL 방언으로 DDL 을 만들어 원문 컬럼 타입을 확인한다.
 */
@ActiveProfiles("test")
@SpringBootTest(properties = {
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MySQLDialect",
    "spring.jpa.properties.jakarta.persistence.schema-generation.scripts.action=create",
    "spring.jpa.properties.jakarta.persistence.schema-generation.scripts.create-target="
        + RawSourceContentSchemaTest.DDL_FILE,
    "spring.jpa.properties.hibernate.hbm2ddl.schema-generation.script.append=false",
    "spring.jpa.hibernate.ddl-auto=none"
})
class RawSourceContentSchemaTest {

    static final String DDL_FILE = "build/schema/mysql-create.sql";

    @Test
    void MySQL에서_원문_컬럼은_최대_크기를_담을_수_있는_MEDIUMBLOB이다() throws IOException {
        String createTable = Files.readAllLines(Path.of(DDL_FILE)).stream()
            .map(line -> line.toLowerCase(Locale.ROOT))
            .filter(line -> line.startsWith("create table raw_source_content "))
            .findFirst()
            .orElseThrow();

        // TINYBLOB 255B, BLOB 64KiB, MEDIUMBLOB 16MiB
        assertThat(createTable).contains("content mediumblob not null");
        assertThat(RawSourceStorage.MAX_CONTENT_BYTES).isLessThan(16 * 1024 * 1024);
    }
}
