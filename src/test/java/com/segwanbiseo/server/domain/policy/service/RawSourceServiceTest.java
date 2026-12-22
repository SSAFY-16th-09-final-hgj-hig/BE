package com.segwanbiseo.server.domain.policy.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.segwanbiseo.server.domain.policy.entity.CustomsJurisdiction;
import com.segwanbiseo.server.domain.policy.entity.PolicyVersion;
import com.segwanbiseo.server.domain.policy.entity.source.PolicySource;
import com.segwanbiseo.server.domain.policy.entity.source.RawSourceSnapshot;
import com.segwanbiseo.server.domain.policy.entity.source.SourceType;
import com.segwanbiseo.server.domain.policy.exception.PolicyErrorCode;
import com.segwanbiseo.server.domain.policy.repository.CustomsJurisdictionRepository;
import com.segwanbiseo.server.domain.policy.repository.PolicyVersionRepository;
import com.segwanbiseo.server.domain.policy.repository.RawSourceSnapshotRepository;
import com.segwanbiseo.server.domain.policy.storage.RawSourceStorage;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeductionOrder;
import com.segwanbiseo.server.global.exception.GeneralException;
import jakarta.persistence.EntityManager;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@ActiveProfiles("test")
@SpringBootTest
@Transactional
class RawSourceServiceTest {

    private static final String CSV_URL = "https://www.data.gouv.fr/fr/datasets/franchises-douanieres-par-pays/";
    private static final LocalDateTime FETCHED = LocalDateTime.of(2026, 12, 21, 3, 0);

    @Autowired
    private RawSourceService rawSourceService;

    @Autowired
    private RawSourceStorage storage;

    @Autowired
    private RawSourceSnapshotRepository snapshotRepository;

    @Autowired
    private CustomsJurisdictionRepository jurisdictionRepository;

    @Autowired
    private PolicyVersionService versionService;

    @Autowired
    private PolicyVersionRepository versionRepository;

    @Autowired
    private EntityManager em;

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("원본을 보관하면 해시·크기·저장 키가 기록되고, 같은 내용을 다시 읽을 수 있다")
    void captureAndRead() {
        byte[] csv = bytes("pays;alcool\nJapon;3 bouteilles\n");

        RawSourceSnapshot snapshot = rawSourceService.capture(SourceType.VISAMUNDI, CSV_URL, "text/csv", csv, FETCHED);
        em.flush();
        em.clear();
        RawSourceSnapshot loaded = snapshotRepository.findById(snapshot.getId()).orElseThrow();

        assertThat(loaded.getContentHash()).hasSize(64).isEqualTo(RawSourceService.sha256(csv));
        assertThat(loaded.getSizeBytes()).isEqualTo(csv.length);
        assertThat(loaded.getStorageKey()).isNotBlank();
        assertThat(rawSourceService.readContent(loaded)).isEqualTo(csv);
    }

    @Test
    @DisplayName("같은 URL 에서 같은 내용을 다시 수집하면 새로 저장하지 않는다")
    void sameContentIsReused() {
        RawSourceSnapshot first = rawSourceService.capture(SourceType.GAB, CSV_URL, "text/csv", bytes("a"), FETCHED);
        RawSourceSnapshot again = rawSourceService.capture(SourceType.GAB, CSV_URL, "text/csv", bytes("a"),
            FETCHED.plusDays(1));

        assertThat(again.getId()).isEqualTo(first.getId());
        assertThat(snapshotRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("내용이 바뀌면 새 스냅샷으로 보관해 이전 원본도 남는다")
    void changedContentIsKept() {
        RawSourceSnapshot before = rawSourceService.capture(SourceType.GAB, CSV_URL, "text/csv", bytes("v1"), FETCHED);
        RawSourceSnapshot after = rawSourceService.capture(SourceType.GAB, CSV_URL, "text/csv", bytes("v2"),
            FETCHED.plusDays(1));

        assertThat(after.getId()).isNotEqualTo(before.getId());
        assertThat(after.getContentHash()).isNotEqualTo(before.getContentHash());
        assertThat(rawSourceService.readContent(before)).isEqualTo(bytes("v1"));
        assertThat(rawSourceService.readContent(after)).isEqualTo(bytes("v2"));
    }

    @Test
    @DisplayName("저장소에 내용이 없으면 404 오류")
    void missingContent() {
        RawSourceSnapshot orphan = snapshotRepository.save(RawSourceSnapshot.builder()
            .sourceType(SourceType.GAB).url(CSV_URL).contentType("text/csv")
            .contentHash(RawSourceService.sha256(bytes("x"))).sizeBytes(1).storageKey("db:missing")
            .fetchedAt(FETCHED).build());

        assertThatThrownBy(() -> rawSourceService.readContent(orphan))
            .isInstanceOf(GeneralException.class)
            .extracting(e -> ((GeneralException) e).getErrorCode())
            .isEqualTo(PolicyErrorCode.RAW_SOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("저장소가 돌려준 내용을 바꿔도 보관된 원본은 바뀌지 않는다")
    void storageReturnsCopy() {
        String key = storage.save(bytes("abc"));
        storage.load(key).orElseThrow()[0] = 'z';

        assertThat(storage.load(key)).hasValue(bytes("abc"));
    }

    @Test
    @DisplayName("정책 출처에 원본 스냅샷을 연결하면 해시·라이선스·확인일이 함께 저장된다")
    void sourceWithSnapshot() {
        jurisdictionRepository.save(CustomsJurisdiction.builder()
            .code("JP").name("일본").limitCurrency("JPY").taxCurrency("JPY")
            .roundingScale(0).roundingMode(RoundingMode.DOWN).build());
        PolicyVersion version = versionService.createDraft("JP", LocalDate.of(2026, 1, 1), null,
            DeductionOrder.HIGHEST_RATE_FIRST);
        RawSourceSnapshot snapshot = rawSourceService.capture(SourceType.VISAMUNDI, CSV_URL, "text/csv",
            bytes("Japon;3"), FETCHED);
        version.addSource(PolicySource.builder()
            .policyVersion(version)
            .sourceType(SourceType.VISAMUNDI)
            .title("Franchises douanières par pays")
            .url(CSV_URL)
            .providerCheckedOn(LocalDate.of(2026, 12, 21))
            .collectedAt(FETCHED)
            .license("CC BY")
            .attribution("Visamundi / data.gouv.fr")
            .rawSnapshot(snapshot)
            .build());
        em.flush();
        em.clear();

        PolicySource saved = versionRepository.findById(version.getId()).orElseThrow().getSources().getFirst();
        assertThat(saved.getContentHash()).isEqualTo(snapshot.getContentHash());
        assertThat(saved.getLicense()).isEqualTo("CC BY");
        assertThat(saved.getProviderCheckedOn()).isEqualTo(LocalDate.of(2026, 12, 21));
        assertThat(saved.getVerifiedOn()).isNull();
        assertThat(rawSourceService.readContent(saved.getRawSnapshot())).isEqualTo(bytes("Japon;3"));
    }
}
