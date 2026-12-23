package com.segwanbiseo.server.domain.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.segwanbiseo.server.domain.auth.service.RefreshTokenService;
import com.segwanbiseo.server.domain.member.dto.request.PasswordChangeRequest;
import com.segwanbiseo.server.domain.member.dto.request.WithdrawalRequest;
import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.exception.MemberErrorCode;
import com.segwanbiseo.server.domain.member.mapper.MemberMapper;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import com.segwanbiseo.server.domain.member.service.MemberServiceImpl;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * 비밀번호 확인(BCrypt)을 트랜잭션 밖에서 하므로, 확인과 저장 사이에 비밀번호가 바뀐 경우를 막는지 본다.
 */
@ExtendWith(MockitoExtension.class)
class MemberServiceImplTest {

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private MemberMapper memberMapper;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock  // 트랜잭션 없이 콜백만 실행된다
    private PlatformTransactionManager transactionManager;

    private MemberServiceImpl memberService;

    @BeforeEach
    void setUp() {
        memberService = new MemberServiceImpl(memberRepository, memberMapper, passwordEncoder, refreshTokenService,
            transactionManager);
    }

    @Test
    void 확인한_비밀번호가_그대로면_새_비밀번호로_바꾸고_토큰을_폐기한다() {
        Member member = member("{bcrypt}old");
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));
        given(memberRepository.findByIdForUpdate(1L)).willReturn(Optional.of(member));
        given(passwordEncoder.matches("Old1234!", "{bcrypt}old")).willReturn(true);
        given(passwordEncoder.encode("New1234!")).willReturn("{bcrypt}new");

        memberService.changePassword(1L, new PasswordChangeRequest("Old1234!", "New1234!", "New1234!"));

        assertThat(member.getPasswordHash()).isEqualTo("{bcrypt}new");
        verify(refreshTokenService).revokeAll(1L);
    }

    @Test
    void 확인한_뒤_다른_요청이_비밀번호를_바꿨으면_변경을_거절한다() {
        given(memberRepository.findById(1L)).willReturn(Optional.of(member("{bcrypt}old")));
        // 잠그고 다시 읽었을 때는 다른 요청이 이미 바꾼 비밀번호
        given(memberRepository.findByIdForUpdate(1L)).willReturn(Optional.of(member("{bcrypt}changed")));
        given(passwordEncoder.matches("Old1234!", "{bcrypt}old")).willReturn(true);
        given(passwordEncoder.encode("New1234!")).willReturn("{bcrypt}new");

        assertThatThrownBy(() -> memberService.changePassword(1L,
            new PasswordChangeRequest("Old1234!", "New1234!", "New1234!")))
            .isInstanceOf(GeneralException.class)
            .extracting(e -> ((GeneralException) e).getErrorCode())
            .isEqualTo(MemberErrorCode.INVALID_CURRENT_PASSWORD);
        verify(refreshTokenService, never()).revokeAll(anyLong());
    }

    @Test
    void 탈퇴도_확인한_뒤_비밀번호가_바뀌었으면_거절한다() {
        given(memberRepository.findById(1L)).willReturn(Optional.of(member("{bcrypt}old")));
        Member changed = member("{bcrypt}changed");
        given(memberRepository.findByIdForUpdate(1L)).willReturn(Optional.of(changed));
        given(passwordEncoder.matches("Old1234!", "{bcrypt}old")).willReturn(true);

        assertThatThrownBy(() -> memberService.withdraw(1L, new WithdrawalRequest("Old1234!", null)))
            .isInstanceOf(GeneralException.class);
        assertThat(changed.isWithdrawn()).isFalse();
        verify(refreshTokenService, never()).revokeAll(anyLong());
    }

    private static Member member(String passwordHash) {
        return Member.builder()
            .email("me@test.com")
            .passwordHash(passwordHash)
            .nickname("me")
            .authProvider(AuthProvider.LOCAL)
            .build();
    }
}
