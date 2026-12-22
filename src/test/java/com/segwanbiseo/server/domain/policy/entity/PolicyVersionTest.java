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
        @DisplayName("새 버전은 미검증 상태로 시작한다")
        void startsUnverified() {
            assertThat(draft().getStatus()).isEqualTo(VerificationStatus.UNVERIFIED);
        }

        @Test
        @DisplayName("시행 종료일이 시작일보다 앞서면 만들 수 없다")
        void rejectsReversedPeriod() {
            assertError(() -> draft(LocalDate.of(2026, 5, 1), LocalDate.of(2026, 4, 30)),
                PolicyErrorCode.INVALID_EFFECTIVE_PERIOD);
        }

        @Test
        @DisplayName("시행 시작일은 필수다")
        void requiresEffectiveFrom() {
            assertError(() -> draft(null, null), PolicyErrorCode.INVALID_EFFECTIVE_PERIOD);
        }

        @Test
        @DisplayName("시작일과 종료일이 같은 하루짜리 정책은 만들 수 있다")
        void allowsSingleDay() {
            LocalDate day = LocalDate.of(2026, 4, 1);
            assertThat(draft(day, day).isEffectiveOn(day)).isTrue();
        }
    }

    @Nested
    @DisplayName("시행 기간")
    class Effective {

        private final PolicyVersion version = draft(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31));

        @Test
        @DisplayName("시작일과 종료일 당일을 포함한다")
        void inclusiveBounds() {
            assertThat(version.isEffectiveOn(LocalDate.of(2026, 1, 1))).isTrue();
            assertThat(version.isEffectiveOn(LocalDate.of(2026, 3, 31))).isTrue();
        }

        @Test
        @DisplayName("기간 밖은 시행 중이 아니다")
        void outside() {
            assertThat(version.isEffectiveOn(LocalDate.of(2025, 12, 31))).isFalse();
            assertThat(version.isEffectiveOn(LocalDate.of(2026, 4, 1))).isFalse();
        }

        @Test
        @DisplayName("종료일이 없으면 시작일 이후 계속 시행 중이다")
        void openEnded() {
            assertThat(draft().isEffectiveOn(LocalDate.of(2099, 1, 1))).isTrue();
        }
    }

    @Nested
    @DisplayName("검증 상태 전이")
    class Transition {

        @Test
        @DisplayName("공식 원문 입력: 미검증 -> 검토 요청 -> 승인")
        void officialFlow() {
            PolicyVersion version = draft();
            version.submitForReview();
            version.approve(ADMIN, NOW);

            assertThat(version.getStatus()).isEqualTo(VerificationStatus.VERIFIED);
            assertThat(version.getReviewedBy()).isEqualTo(ADMIN);
            assertThat(version.getReviewedAt()).isEqualTo(NOW);
        }

        @Test
        @DisplayName("외부 수집: 미검증 -> 추출 -> 검토 요청 -> 반려 (사유 저장)")
        void externalFlowRejected() {
            PolicyVersion version = draft();
            version.markExtracted();
            version.submitForReview();
            version.reject(ADMIN, NOW, "공식 원문과 주류 한도가 다름");

            assertThat(version.getStatus()).isEqualTo(VerificationStatus.REJECTED);
            assertThat(version.getReviewNote()).isEqualTo("공식 원문과 주류 한도가 다름");
        }

        @Test
        @DisplayName("추출 데이터는 검토 없이 바로 승인할 수 없다")
        void extractedCannotSkipReview() {
            PolicyVersion version = draft();
            version.markExtracted();

            assertError(() -> version.approve(ADMIN, NOW), PolicyErrorCode.INVALID_STATUS_TRANSITION);
        }

        @Test
        @DisplayName("미검증 데이터도 바로 승인할 수 없다")
        void unverifiedCannotSkipReview() {
            assertError(() -> draft().approve(ADMIN, NOW), PolicyErrorCode.INVALID_STATUS_TRANSITION);
        }

        @Test
        @DisplayName("승인된 버전만 만료할 수 있다")
        void expireOnlyVerified() {
            PolicyVersion version = draft();
            assertError(version::expire, PolicyErrorCode.INVALID_STATUS_TRANSITION);

            version.submitForReview();
            version.approve(ADMIN, NOW);
            version.expire();
            assertThat(version.getStatus()).isEqualTo(VerificationStatus.EXPIRED);
        }

        @Test
        @DisplayName("반려된 버전은 다시 검토 요청할 수 없다 (새 버전을 만든다)")
        void rejectedIsFinal() {
            PolicyVersion version = draft();
            version.submitForReview();
            version.reject(ADMIN, NOW, null);

            assertError(version::submitForReview, PolicyErrorCode.INVALID_STATUS_TRANSITION);
        }

        @Test
        @DisplayName("승인·반려에는 검토자와 시각이 필요하다")
        void reviewerRequired() {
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
        @DisplayName("승인 전 상태에서는 수정할 수 있다")
        void editableBeforeApproval(VerificationStatus status) {
            assertThat(status.isEditable()).isTrue();
        }

        @ParameterizedTest
        @EnumSource(value = VerificationStatus.class, names = {"VERIFIED", "REJECTED", "EXPIRED"})
        @DisplayName("승인·반려·만료 후에는 수정할 수 없다")
        void notEditableAfterReview(VerificationStatus status) {
            assertThat(status.isEditable()).isFalse();
        }

        @Test
        @DisplayName("승인된 버전을 수정하려 하면 새 버전을 만들라는 오류가 난다")
        void approvedRejectsEdit() {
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
        @DisplayName("외부 데이터셋(GAB, Visamundi)만 있으면 승인할 수 없다")
        void externalOnlyCannotBeApproved() {
            PolicyVersion version = draft(LocalDate.of(2026, 1, 1), null);
            PolicySources.add(version, SourceType.GAB);
            PolicySources.add(version, SourceType.VISAMUNDI);
            version.markExtracted();
            version.submitForReview();

            assertError(() -> version.approve(ADMIN, NOW), PolicyErrorCode.OFFICIAL_SOURCE_REQUIRED);
            assertThat(version.getStatus()).isEqualTo(VerificationStatus.PENDING_REVIEW);
        }

        @Test
        @DisplayName("출처가 하나도 없으면 승인할 수 없다")
        void noSourceCannotBeApproved() {
            PolicyVersion version = draft(LocalDate.of(2026, 1, 1), null);
            version.submitForReview();

            assertError(() -> version.approve(ADMIN, NOW), PolicyErrorCode.OFFICIAL_SOURCE_REQUIRED);
        }

        @Test
        @DisplayName("승인하면 공식 출처에만 우리 검증일이 기록된다")
        void approvalMarksOfficialSources() {
            PolicyVersion version = draft(LocalDate.of(2026, 1, 1), null);
            PolicySource official = PolicySources.addOfficial(version);
            PolicySource gab = PolicySources.add(version, SourceType.GAB);
            version.submitForReview();
            version.approve(ADMIN, NOW);

            assertThat(official.getVerifiedOn()).isEqualTo(NOW.toLocalDate());
            assertThat(gab.getVerifiedOn()).isNull();
        }

        @Test
        @DisplayName("승인된 버전에는 출처를 추가할 수 없다")
        void approvedRejectsSource() {
            PolicyVersion version = draft();
            version.submitForReview();
            version.approve(ADMIN, NOW);

            assertError(() -> PolicySources.add(version, SourceType.GAB), PolicyErrorCode.POLICY_NOT_EDITABLE);
        }

        @Test
        @DisplayName("다른 버전의 출처는 추가할 수 없다")
        void rejectsForeignSource() {
            PolicyVersion version = draft();
            PolicyVersion other = draft();
            PolicySource foreign = PolicySource.builder()
                .policyVersion(other).sourceType(SourceType.OFFICIAL).title("x").url("https://x.test")
                .collectedAt(NOW).build();

            assertThatThrownBy(() -> version.addSource(foreign)).isInstanceOf(IllegalArgumentException.class);
        }
    }
}
