package com.segwanbiseo.server.domain.policy.admin;

import static com.segwanbiseo.server.global.security.AuthMemberTestSupport.loginAs;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.entity.Role;
import com.segwanbiseo.server.domain.policy.PolicySources;
import com.segwanbiseo.server.domain.policy.entity.CoverageLevel;
import com.segwanbiseo.server.domain.policy.entity.PolicyVersion;
import com.segwanbiseo.server.domain.policy.entity.VerificationStatus;
import com.segwanbiseo.server.domain.policy.entity.source.PolicySource;
import com.segwanbiseo.server.domain.policy.entity.source.RawSourceSnapshot;
import com.segwanbiseo.server.domain.policy.entity.source.SourceType;
import com.segwanbiseo.server.domain.policy.repository.PolicyVersionRepository;
import com.segwanbiseo.server.domain.policy.seed.PolicySeed;
import com.segwanbiseo.server.domain.policy.seed.PolicySeedReader;
import com.segwanbiseo.server.domain.policy.seed.PolicySeedRegistrar;
import com.segwanbiseo.server.domain.policy.service.PolicyReader;
import com.segwanbiseo.server.domain.policy.service.PolicyVersionService;
import com.segwanbiseo.server.domain.policy.service.RawSourceService;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * 정책 후보 검증·승인 관리자 API (#29). 등록된 한국 정책(2026-04-24 ~ 2026-12-31)에 새 후보를 올려 확인한다.
 */
@ActiveProfiles("test")
@SpringBootTest(properties = {
    "policy.admin.enabled=true",
    "spring.datasource.url=jdbc:h2:mem:policyadmin;MODE=MySQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE"
})
@AutoConfigureMockMvc
@Transactional
class PolicyAdminApiTest {

    private static final LocalDate OLD_START = LocalDate.of(2026, 4, 24);
    private static final LocalDate NEW_START = LocalDate.of(2026, 12, 28);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private PolicySeedReader seedReader;

    @Autowired
    private PolicySeedRegistrar seedRegistrar;

    @Autowired
    private PolicyVersionService versionService;

    @Autowired
    private PolicyReader policyReader;

    @Autowired
    private PolicyVersionRepository versionRepository;

    @Autowired
    private RawSourceService rawSourceService;

    private Member admin;
    private PolicySeed korea;
    private Long oldId;

    @BeforeEach
    void setUp() {
        admin = saveMember("admin@test.com", Role.ROLE_ADMIN);
        korea = seedReader.readAll().stream().filter(seed -> seed.key().equals("KR-2026-04")).findFirst()
            .orElseThrow();
        seedRegistrar.register(korea);
        oldId = policyReader.findApplicableVersion("KR", OLD_START).orElseThrow().getId();
    }

    // ---- 권한 ----

    @Test
    void 관리자가_아니면_403_이고_로그인하지_않으면_401_이다() throws Exception {
        Member user = saveMember("user@test.com", Role.ROLE_USER);
        Long id = candidate(NEW_START, SourceType.OFFICIAL);

        mockMvc.perform(get("/api/v1/admin/policies").with(loginAs(user))).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/admin/policies/{id}/review-request", id).with(loginAs(user)))
            .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/policies")).andExpect(status().isUnauthorized());
        assertThat(reload(id).getStatus()).isEqualTo(VerificationStatus.EXTRACTED);
    }

    // ---- 조회 ----

    @Test
    void 목록을_관할과_상태로_거른다() throws Exception {
        Long id = candidate(NEW_START, SourceType.GAB);

        read("").andExpect(jsonPath("$.result.content[*].policyVersionId",
            contains(id.intValue(), oldId.intValue())));
        read("?status=EXTRACTED").andExpect(jsonPath("$.result.content[*].policyVersionId", contains(id.intValue())));
        read("?jurisdiction=JP").andExpect(jsonPath("$.result.content", empty()));
        read("?status=NOPE").andExpect(status().isBadRequest());
        read("?size=1000").andExpect(status().isBadRequest());
    }

    @Test
    void 상세에서_지금_정책과_다른_점만_보여준다() throws Exception {
        PolicySnapshot policy = korea.toSnapshot();
        TaxStep first = policy.taxSteps().getFirst();
        List<TaxStep> steps = new ArrayList<>(policy.taxSteps());
        steps.removeFirst();
        Long id = candidate(NEW_START, SourceType.GAB, withSteps(policy, steps));

        read("/" + id)
            .andExpect(jsonPath("$.result.comparedWith.policyVersionId").value(oldId))
            .andExpect(jsonPath("$.result.changes", hasSize(1)))
            .andExpect(jsonPath("$.result.changes[0].section").value("TAX_STEP"))
            .andExpect(jsonPath("$.result.changes[0].type").value("REMOVED"))
            .andExpect(jsonPath("$.result.changes[0].before.component").value(first.component()))
            .andExpect(jsonPath("$.result.changes[0].after").doesNotExist())
            .andExpect(jsonPath("$.result.calculationError").doesNotExist())
            .andExpect(jsonPath("$.result.coverages.LIQUOR").value("TAX_CALCULATION"));
        read("/" + oldId)
            .andExpect(jsonPath("$.result.comparedWith").doesNotExist())
            .andExpect(jsonPath("$.result.changes", empty()));
        read("/999999").andExpect(status().isNotFound());
    }

    @Test
    void 수집한_원본은_화면에_열리지_않게_파일로_내려준다() throws Exception {
        byte[] html = "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8);
        RawSourceSnapshot raw = rawSourceService.capture(SourceType.GAB, "https://example.test/gab", "text/html", html,
            LocalDateTime.of(2026, 12, 1, 9, 0));
        Long id = candidate(NEW_START, SourceType.OFFICIAL);
        PolicyVersion version = reload(id);
        version.addSource(PolicySource.builder().policyVersion(version).sourceType(SourceType.GAB).title("GAB")
            .url("https://example.test/gab").collectedAt(LocalDateTime.of(2026, 12, 1, 9, 0)).rawSnapshot(raw)
            .build());
        em.flush();
        Long withoutRaw = version.getSources().get(0).getId();
        Long withRaw = version.getSources().get(1).getId();

        read("/" + id + "/sources/" + withRaw + "/raw")
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_OCTET_STREAM))
            .andExpect(header().string("Content-Disposition", containsString("attachment")))
            .andExpect(content().bytes(html));
        read("/" + id + "/sources/" + withoutRaw + "/raw").andExpect(status().isNotFound());
        read("/" + oldId + "/sources/" + withRaw + "/raw").andExpect(status().isNotFound());
    }

    // ---- 승인 ----

    @Test
    void 외부_출처만_있는_후보는_공식_원문을_붙여야_승인된다() throws Exception {
        Long id = candidate(NEW_START, SourceType.GAB);
        act(id, "review-request", null).andExpect(jsonPath("$.result.summary.status").value("PENDING_REVIEW"));

        act(id, "approve", "{}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("POLICY_400_3"));
        assertThat(applicable(NEW_START)).isEqualTo(oldId);

        act(id, "sources", "{\"title\": \"원문\", \"url\": \"javascript:alert(1)\"}").andExpect(status().isBadRequest());
        act(id, "sources", "{\"title\": \"관세법 시행규칙\", \"url\": \"https://www.law.go.kr\"}")
            .andExpect(status().isOk());
        act(id, "approve", "{\"note\": \"원문 대조함\"}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.summary.status").value("VERIFIED"))
            .andExpect(jsonPath("$.result.summary.reviewedBy").value(admin.getId()))
            .andExpect(jsonPath("$.result.summary.reviewNote").value("원문 대조함"))
            .andExpect(jsonPath("$.result.sources[0].verifiedOn").doesNotExist())
            .andExpect(jsonPath("$.result.sources[1].verifiedOn").exists())
            .andExpect(jsonPath("$.result.auditLogs[*].action",
                contains("REVIEW_REQUESTED", "SOURCE_ADDED", "APPROVED")));
        assertThat(applicable(NEW_START)).isEqualTo(id);
    }

    @Test
    void 승인하면_이전_버전은_전날까지만_쓰고_내용은_그대로_남는다() throws Exception {
        Long id = pending(NEW_START);
        int rules = reload(oldId).getAllowanceRules().size();

        act(id, "approve", "{}").andExpect(status().isOk());

        assertThat(applicable(NEW_START.minusDays(1))).isEqualTo(oldId);
        assertThat(applicable(NEW_START)).isEqualTo(id);
        PolicyVersion old = reload(oldId);
        assertThat(old.getStatus()).isEqualTo(VerificationStatus.VERIFIED);
        assertThat(old.getEffectiveTo()).isEqualTo(NEW_START.minusDays(1));
        assertThat(old.getAllowanceRules()).hasSize(rules);
        read("/" + oldId)
            .andExpect(jsonPath("$.result.auditLogs[0].action").value("PERIOD_CLOSED"))
            .andExpect(jsonPath("$.result.auditLogs[0].detail")
                .value("버전 2 승인, 시행 종료일 2026-12-31 -> 2026-12-27"));
    }

    @Test
    void 같은_날_시작하는_버전을_승인하면_이전_버전을_대신한다() throws Exception {
        Long id = pending(OLD_START);

        act(id, "approve", "{}").andExpect(status().isOk());

        assertThat(applicable(OLD_START)).isEqualTo(id);
        assertThat(reload(oldId).getStatus()).isEqualTo(VerificationStatus.EXPIRED);
    }

    @Test
    void 이어서_시행하거나_더_늦게_시작하는_버전은_건드리지_않는다() throws Exception {
        act(pending(LocalDate.of(2027, 1, 1)), "approve", "{}").andExpect(status().isOk());
        assertThat(reload(oldId).getEffectiveTo()).isEqualTo(LocalDate.of(2026, 12, 31));

        act(pending(OLD_START.minusDays(10)), "approve", "{}").andExpect(status().isOk());
        assertThat(applicable(OLD_START)).isEqualTo(oldId);
        assertThat(reload(oldId).getStatus()).isEqualTo(VerificationStatus.VERIFIED);
    }

    @Test
    void 승인하면서_지원_수준을_바꾸고_기록한다() throws Exception {
        String body = """
            {"coverages": {"LIQUOR": "GUIDE_ONLY", "TOBACCO": "TAX_CALCULATION"}}""";

        act(pending(NEW_START), "approve", body)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.coverages.LIQUOR").value("GUIDE_ONLY"))
            .andExpect(jsonPath("$.result.auditLogs[*].action",
                contains("REVIEW_REQUESTED", "APPROVED", "COVERAGE_CHANGED")))
            .andExpect(jsonPath("$.result.auditLogs[2].detail").value("LIQUOR TAX_CALCULATION -> GUIDE_ONLY"));
        assertThat(policyReader.coverageOf(policyReader.getJurisdiction("KR"), ItemCategory.LIQUOR))
            .isEqualTo(CoverageLevel.GUIDE_ONLY);
    }

    @Test
    void 규칙이_없는_카테고리를_계산한다고_승인할_수_없다() throws Exception {
        Long id = candidate(NEW_START, SourceType.OFFICIAL, withSteps(korea.toSnapshot(), List.of()));
        act(id, "review-request", null).andExpect(status().isOk());

        act(id, "approve", "{}").andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("POLICY_400_6"));
    }

    @Test
    void 계산_엔진이_받지_못하는_정책은_이유를_보여주고_승인하지_않는다() throws Exception {
        PolicySnapshot policy = korea.toSnapshot();
        List<TaxStep> steps = new ArrayList<>(policy.taxSteps());
        steps.add(TaxStep.rate("BROKEN", 99, policy.taxSteps().getFirst().selector(), new BigDecimal("0.1"),
            "NOWHERE"));
        Long id = candidate(NEW_START, SourceType.OFFICIAL, withSteps(policy, steps));

        act(id, "review-request", null)
            .andExpect(jsonPath("$.result.calculationError", containsString("정책 검증 실패")));
        act(id, "approve", "{}").andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("POLICY_400_5"));
    }

    // ---- 반려·사용 중지·상태 전이 ----

    @Test
    void 반려하려면_사유가_필요하고_반려한_후보는_쓰이지_않는다() throws Exception {
        Long id = pending(NEW_START);

        act(id, "reject", "{\"reason\": \" \"}").andExpect(status().isBadRequest());
        act(id, "reject", "{\"reason\": \"주류 한도가 다름\"}")
            .andExpect(jsonPath("$.result.summary.status").value("REJECTED"))
            .andExpect(jsonPath("$.result.summary.reviewNote").value("주류 한도가 다름"))
            .andExpect(jsonPath("$.result.auditLogs[1].detail").value("주류 한도가 다름"));
        assertThat(applicable(NEW_START)).isEqualTo(oldId);
        act(id, "approve", "{}").andExpect(status().isConflict());
    }

    @Test
    void 검토_요청_전에는_승인하거나_반려할_수_없다() throws Exception {
        Long id = candidate(NEW_START, SourceType.OFFICIAL);

        act(id, "approve", "{}").andExpect(status().isConflict());
        act(id, "reject", "{\"reason\": \"x\"}").andExpect(status().isConflict());
        act(id, "expire", "{\"reason\": \"x\"}").andExpect(status().isConflict());
        act(999999L, "approve", "{}").andExpect(status().isNotFound());
    }

    @Test
    void 사용을_중지하면_계산에_쓰이지_않는다() throws Exception {
        act(oldId, "expire", "{\"reason\": \"세율 오류 발견\"}")
            .andExpect(jsonPath("$.result.summary.status").value("EXPIRED"))
            .andExpect(jsonPath("$.result.auditLogs[0].adminId").value(admin.getId()));

        assertThat(policyReader.findApplicableVersion("KR", NEW_START)).isEmpty();
        assertThat(seedRegistrar.register(korea)).as("서버를 다시 켜도 되살아나지 않는다").isFalse();
    }

    // ---- 준비 ----

    private ResultActions read(String path) throws Exception {
        clear();
        return mockMvc.perform(get("/api/v1/admin/policies" + path).with(loginAs(admin)));
    }

    /**
     * 테스트가 하나의 트랜잭션이라, 실패한 요청의 변경은 실제처럼 되돌아가도록 버린다
     */
    private ResultActions act(Long id, String action, String body) throws Exception {
        clear();
        var request = post("/api/v1/admin/policies/{id}/" + action, id).with(loginAs(admin));
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        ResultActions result = mockMvc.perform(request);
        if (result.andReturn().getResponse().getStatus() >= 400) {
            em.clear();
        }
        return result;
    }

    private void clear() {
        em.flush();
        em.clear();
    }

    private Long applicable(LocalDate date) {
        clear();
        return policyReader.findApplicableVersion("KR", date).orElseThrow().getId();
    }

    private PolicyVersion reload(Long id) {
        clear();
        return versionRepository.findById(id).orElseThrow();
    }

    private Long pending(LocalDate from) throws Exception {
        Long id = candidate(from, SourceType.OFFICIAL);
        act(id, "review-request", null).andExpect(status().isOk());
        return id;
    }

    private Long candidate(LocalDate from, SourceType source) {
        return candidate(from, source, korea.toSnapshot());
    }

    private Long candidate(LocalDate from, SourceType source, PolicySnapshot policy) {
        PolicyVersion version = versionService.createDraft("KR", from, null, policy.deductionOrder());
        PolicySources.add(version, source);
        versionService.addRules(version, policy);
        version.markExtracted();
        em.flush();
        return version.getId();
    }

    private static PolicySnapshot withSteps(PolicySnapshot policy, List<TaxStep> steps) {
        return new PolicySnapshot(policy.jurisdictionCode(), policy.memberCountries(), policy.limitCurrency(),
            policy.taxCurrency(), policy.rounding(), policy.deductionOrder(), policy.allowanceRules(), steps,
            steps.isEmpty() ? List.of() : policy.adjustments());
    }

    private Member saveMember(String email, Role role) {
        Member member = Member.builder().email(email).passwordHash("hash").nickname("인규")
            .authProvider(AuthProvider.LOCAL).build();
        ReflectionTestUtils.setField(member, "role", role);
        em.persist(member);
        return member;
    }
}
