package com.segwanbiseo.server.domain.policy.seed;

import static org.assertj.core.api.Assertions.assertThat;

import com.segwanbiseo.server.domain.policy.repository.PolicyVersionRepository;
import com.segwanbiseo.server.domain.policy.service.PolicyReader;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * 서버를 켜면 정책이 등록되고, 다시 실행해도 늘어나지 않는지. 다른 테스트와 섞이지 않게 별도 DB 를 쓴다
 */
@ActiveProfiles("test")
@SpringBootTest(properties = {
    "policy.seed.enabled=true",
    "spring.datasource.url=jdbc:h2:mem:policyseed;MODE=MySQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE"
})
class PolicySeedStartupTest {

    @Autowired
    private PolicySeedRunner runner;

    @Autowired
    private PolicySeedReader reader;

    @Autowired
    private PolicyReader policyReader;

    @Autowired
    private PolicyVersionRepository versionRepository;

    @Test
    void 서버를_켜면_정책_파일을_모두_한_번씩만_등록한다() {
        runner.run(null);

        assertThat(versionRepository.count()).isEqualTo(reader.readAll().size());
        assertThat(policyReader.findApplicableVersion("KR", LocalDate.of(2026, 12, 23))).isPresent();
    }
}
