package com.segwanbiseo.server.domain.member.entity;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class MemberTest {

    private final Member member = Member.builder()
        .nickname("테스터")
        .authProvider(AuthProvider.LOCAL)
        .build();

    @Test
    void 탈퇴_후_30일이_되는_시각까지만_철회할_수_있다() {
        member.withdraw();
        LocalDateTime deadline = member.getWithdrawnAt().plusDays(30);

        assertThat(member.isWithdrawalCancelable(deadline)).isTrue();
        assertThat(member.isWithdrawalCancelable(deadline.plusNanos(1))).isFalse();
    }

    @Test
    void 철회하면_탈퇴_전_상태로_돌아간다() {
        member.withdraw();

        member.cancelWithdrawal();

        assertThat(member.isWithdrawn()).isFalse();
        assertThat(member.getWithdrawnAt()).isNull();
        assertThat(member.isWithdrawalCancelable(LocalDateTime.now())).isFalse();
    }

}
