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
import java.util.Random;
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
    void 원본을_보관하면_해시_크기_저장_키가_기록되고_같은_내용을_다시_읽을_수_있다() {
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
    void 같은_URL에서_같은_내용을_다시_수집하면_새로_저장하지_않는다() {
        RawSourceSnapshot first = rawSourceService.capture(SourceType.GAB, CSV_URL, "text/csv", bytes("a"), FETCHED);
        RawSourceSnapshot again = rawSourceService.capture(SourceType.GAB, CSV_URL, "text/csv", bytes("a"),
            FETCHED.plusDays(1));

        assertThat(again.getId()).isEqualTo(first.getId());
        assertThat(snapshotRepository.count()).isEqualTo(1);
    }

    @Test
    void 내용이_바뀌면_새_스냅샷으로_보관해_이전_원본도_남는다() {
        RawSourceSnapshot before = rawSourceService.capture(SourceType.GAB, CSV_URL, "text/csv", bytes("v1"), FETCHED);
        RawSourceSnapshot after = rawSourceService.capture(SourceType.GAB, CSV_URL, "text/csv", bytes("v2"),
            FETCHED.plusDays(1));

        assertThat(after.getId()).isNotEqualTo(before.getId());
        assertThat(after.getContentHash()).isNotEqualTo(before.getContentHash());
        assertThat(rawSourceService.readContent(before)).isEqualTo(bytes("v1"));
        assertThat(rawSourceService.readContent(after)).isEqualTo(bytes("v2"));
    }

    @Test
    void 수_MB_크기의_원문도_그대로_보관하고_다시_읽을_수_있다() {
        byte[] html = new byte[3 * 1024 * 1024];
        new Random(27).nextBytes(html);

        RawSourceSnapshot snapshot = rawSourceService.capture(SourceType.OFFICIAL, CSV_URL, "text/html", html,
            FETCHED);
        em.flush();
        em.clear();

        assertThat(rawSourceService.readContent(snapshotRepository.findById(snapshot.getId()).orElseThrow()))
            .isEqualTo(html);
    }

    @Test
    void 최대_크기를_넘는_원문은_저장하지_않고_400_오류가_발생한다() {
        byte[] tooLarge = new byte[RawSourceStorage.MAX_CONTENT_BYTES + 1];

        assertThatThrownBy(() -> rawSourceService.capture(SourceType.OFFICIAL, CSV_URL, "text/html", tooLarge,
            FETCHED))
            .isInstanceOf(GeneralException.class)
            .extracting(e -> ((GeneralException) e).getErrorCode())
            .isEqualTo(PolicyErrorCode.RAW_SOURCE_TOO_LARGE);
        assertThat(snapshotRepository.count()).isZero();
    }

    @Test
    void 저장소에_내용이_없으면_404_오류가_발생한다() {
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
    void 저장소가_돌려준_내용을_바꿔도_보관된_원본은_바뀌지_않는다() {
        String key = storage.save(bytes("abc"));
        storage.load(key).orElseThrow()[0] = 'z';

        assertThat(storage.load(key)).hasValue(bytes("abc"));
    }

    @Test
    void 정책_출처에_원본_스냅샷을_연결하면_해시_라이선스_확인일이_함께_저장된다() {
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
