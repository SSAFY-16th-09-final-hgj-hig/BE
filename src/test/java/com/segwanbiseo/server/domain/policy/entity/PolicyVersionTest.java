package com.segwanbiseo.server.domain.policy.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.segwanbiseo.server.domain.policy.PolicySources;
import com.segwanbiseo.server.domain.policy.entity.source.PolicySource;
import com.segwanbiseo.server.domain.policy.entity.source.SourceType;
import com.segwanbiseo.server.domain.policy.exception.PolicyErrorCode;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.DeductionOrder;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class PolicyVersionTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 22, 10, 0);
    private static final Long ADMIN = 1L;

    private static PolicyVersion draft(LocalDate from, LocalDate to) {
        return PolicyVersion.builder()
            .versionNo(1)
            .effectiveFrom(from)
            .effectiveTo(to)
            .deductionOrder(DeductionOrder.HIGHEST_RATE_FIRST)
            .build();
    }

    // 공식 출처가 붙은 버전 (승인 가능)
    private static PolicyVersion draft() {
        PolicyVersion version = draft(LocalDate.of(2026, 1, 1), null);
        PolicySources.addOfficial(version);
        return version;
    }

    private static void assertError(Runnable action, PolicyErrorCode code) {
        assertThatThrownBy(action::run)
            .isInstanceOf(GeneralException.class)
            .extracting(e -> ((GeneralException) e).getErrorCode())
            .isEqualTo(code);
    }

    @Nested
    @DisplayName("생성")
    class Create {

        @Test
        void 새_버전은_미검증_상태로_시작한다() {
            assertThat(draft().getStatus()).isEqualTo(VerificationStatus.UNVERIFIED);
        }

        @Test
        void 시행_종료일이_시작일보다_앞서면_만들_수_없다() {
            assertError(() -> draft(LocalDate.of(2026, 5, 1), LocalDate.of(2026, 4, 30)),
                PolicyErrorCode.INVALID_EFFECTIVE_PERIOD);
        }

        @Test
        void 시행_시작일은_필수다() {
            assertError(() -> draft(null, null), PolicyErrorCode.INVALID_EFFECTIVE_PERIOD);
        }

        @Test
        void 시작일과_종료일이_같은_하루짜리_정책은_만들_수_있다() {
            LocalDate day = LocalDate.of(2026, 4, 1);
            assertThat(draft(day, day).isEffectiveOn(day)).isTrue();
        }
    }

    @Nested
    @DisplayName("시행 기간")
    class Effective {

        private final PolicyVersion version = draft(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31));

        @Test
        void 시작일과_종료일_당일을_포함한다() {
            assertThat(version.isEffectiveOn(LocalDate.of(2026, 1, 1))).isTrue();
            assertThat(version.isEffectiveOn(LocalDate.of(2026, 3, 31))).isTrue();
        }

        @Test
        void 기간_밖은_시행_중이_아니다() {
            assertThat(version.isEffectiveOn(LocalDate.of(2025, 12, 31))).isFalse();
            assertThat(version.isEffectiveOn(LocalDate.of(2026, 4, 1))).isFalse();
        }

        @Test
        void 종료일이_없으면_시작일_이후_계속_시행_중이다() {
            assertThat(draft().isEffectiveOn(LocalDate.of(2099, 1, 1))).isTrue();
        }
    }

    @Nested
    @DisplayName("검증 상태 전이")
    class Transition {

        @Test
        void 공식_원문은_검토_요청을_거쳐_승인된다() {
            PolicyVersion version = draft();
            version.submitForReview();
            version.approve(ADMIN, NOW);

            assertThat(version.getStatus()).isEqualTo(VerificationStatus.VERIFIED);
            assertThat(version.getReviewedBy()).isEqualTo(ADMIN);
            assertThat(version.getReviewedAt()).isEqualTo(NOW);
        }

        @Test
        void 외부_수집_데이터는_추출과_검토_요청을_거쳐_반려되고_사유가_남는다() {
            PolicyVersion version = draft();
            version.markExtracted();
            version.submitForReview();
            version.reject(ADMIN, NOW, "공식 원문과 주류 한도가 다름");

            assertThat(version.getStatus()).isEqualTo(VerificationStatus.REJECTED);
            assertThat(version.getReviewNote()).isEqualTo("공식 원문과 주류 한도가 다름");
        }

        @Test
        void 추출_데이터는_검토_없이_바로_승인할_수_없다() {
            PolicyVersion version = draft();
            version.markExtracted();

            assertError(() -> version.approve(ADMIN, NOW), PolicyErrorCode.INVALID_STATUS_TRANSITION);
        }

        @Test
        void 미검증_데이터도_바로_승인할_수_없다() {
            assertError(() -> draft().approve(ADMIN, NOW), PolicyErrorCode.INVALID_STATUS_TRANSITION);
        }

        @Test
        void 승인된_버전만_만료할_수_있다() {
            PolicyVersion version = draft();
            assertError(version::expire, PolicyErrorCode.INVALID_STATUS_TRANSITION);

            version.submitForReview();
            version.approve(ADMIN, NOW);
            version.expire();
            assertThat(version.getStatus()).isEqualTo(VerificationStatus.EXPIRED);
        }

        @Test
        void 반려된_버전은_다시_검토_요청할_수_없다() {
            PolicyVersion version = draft();
            version.submitForReview();
            version.reject(ADMIN, NOW, null);

            assertError(version::submitForReview, PolicyErrorCode.INVALID_STATUS_TRANSITION);
        }

        @Test
        void 승인_반려에는_검토자와_시각이_필요하다() {
            PolicyVersion version = draft();
            version.submitForReview();

            assertError(() -> version.approve(null, NOW), PolicyErrorCode.REVIEWER_REQUIRED);
            assertError(() -> version.reject(ADMIN, null, "x"), PolicyErrorCode.REVIEWER_REQUIRED);
            assertThat(version.getStatus()).isEqualTo(VerificationStatus.PENDING_REVIEW);
        }
    }

    @Nested
    @DisplayName("수정 가능 여부")
    class Editable {

        @ParameterizedTest
        @EnumSource(value = VerificationStatus.class, names = {"UNVERIFIED", "EXTRACTED", "PENDING_REVIEW"})
        void 승인_전_상태에서는_수정할_수_있다(VerificationStatus status) {
            assertThat(status.isEditable()).isTrue();
        }

        @ParameterizedTest
        @EnumSource(value = VerificationStatus.class, names = {"VERIFIED", "REJECTED", "EXPIRED"})
        void 승인_반려_만료_후에는_수정할_수_없다(VerificationStatus status) {
            assertThat(status.isEditable()).isFalse();
        }

        @Test
        void 승인된_버전을_수정하려_하면_새_버전을_만들라는_오류가_난다() {
            PolicyVersion version = draft();
            version.submitForReview();
            version.approve(ADMIN, NOW);

            assertError(version::checkEditable, PolicyErrorCode.POLICY_NOT_EDITABLE);
        }
    }

    @Nested
    @DisplayName("출처와 승인")
    class Sources {

        @Test
        void 외부_데이터셋_출처만_있으면_승인할_수_없다() {
            PolicyVersion version = draft(LocalDate.of(2026, 1, 1), null);
            PolicySources.add(version, SourceType.GAB);
            PolicySources.add(version, SourceType.VISAMUNDI);
            version.markExtracted();
            version.submitForReview();

            assertError(() -> version.approve(ADMIN, NOW), PolicyErrorCode.OFFICIAL_SOURCE_REQUIRED);
            assertThat(version.getStatus()).isEqualTo(VerificationStatus.PENDING_REVIEW);
        }

        @Test
        void 출처가_하나도_없으면_승인할_수_없다() {
            PolicyVersion version = draft(LocalDate.of(2026, 1, 1), null);
            version.submitForReview();

            assertError(() -> version.approve(ADMIN, NOW), PolicyErrorCode.OFFICIAL_SOURCE_REQUIRED);
        }

        @Test
        void 승인하면_공식_출처에만_우리_검증일이_기록된다() {
            PolicyVersion version = draft(LocalDate.of(2026, 1, 1), null);
            PolicySource official = PolicySources.addOfficial(version);
            PolicySource gab = PolicySources.add(version, SourceType.GAB);
            version.submitForReview();
            version.approve(ADMIN, NOW);

            assertThat(official.getVerifiedOn()).isEqualTo(NOW.toLocalDate());
            assertThat(gab.getVerifiedOn()).isNull();
        }

        @Test
        void 승인된_버전에는_출처를_추가할_수_없다() {
            PolicyVersion version = draft();
            version.submitForReview();
            version.approve(ADMIN, NOW);

            assertError(() -> PolicySources.add(version, SourceType.GAB), PolicyErrorCode.POLICY_NOT_EDITABLE);
        }

        @Test
        void 다른_버전의_출처는_추가할_수_없다() {
            PolicyVersion version = draft();
            PolicyVersion other = draft();
            PolicySource foreign = PolicySource.builder()
                .policyVersion(other).sourceType(SourceType.OFFICIAL).title("x").url("https://x.test")
                .collectedAt(NOW).build();

            assertThatThrownBy(() -> version.addSource(foreign)).isInstanceOf(IllegalArgumentException.class);
        }
    }
}
