package com.segwanbiseo.server.domain.auth.service;

import com.segwanbiseo.server.domain.auth.dto.request.LoginRequest;
import com.segwanbiseo.server.domain.auth.dto.request.SignupRequest;
import com.segwanbiseo.server.domain.auth.exception.AuthErrorCode;
import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.entity.Role;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import com.segwanbiseo.server.global.exception.GeneralException;
import com.segwanbiseo.server.global.security.jwt.JwtProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtProvider jwtProvider;

    @Mock
    private RefreshTokenService refreshTokenService;

    @InjectMocks
    private AuthServiceImpl authService;

    @Test
    void 가입되지_않은_이메일이면_사용할_수_있다() {
        given(memberRepository.existsByEmail("new@test.com")).willReturn(false);

        assertThat(authService.checkEmailAvailability("new@test.com").available()).isTrue();
    }

    @Test
    void 이미_가입된_이메일이면_사용할_수_없다() {
        given(memberRepository.existsByEmail("me@test.com")).willReturn(true);

        assertThat(authService.checkEmailAvailability("me@test.com").available()).isFalse();
    }

    @Test
    void 대소문자와_앞뒤_공백이_달라도_같은_이메일로_조회한다() {
        authService.checkEmailAvailability("  Me@Test.COM ");

        verify(memberRepository).existsByEmail("me@test.com");  // 정규화된 값으로 조회했는지 확인
    }

    @Test
    void 회원가입하면_정규화한_이메일과_암호화한_비밀번호로_저장하고_토큰을_발급한다() {
        given(memberRepository.existsByEmail("new@test.com")).willReturn(false);
        given(passwordEncoder.encode("Passw0rd!")).willReturn("{bcrypt}hashed");
        given(jwtProvider.createAccessToken(any(), eq(Role.ROLE_USER))).willReturn("access-token");
        given(refreshTokenService.issue(any())).willReturn("refresh-token");

        AuthTokens tokens = authService.signup(signupRequest(" New@Test.com "));

        ArgumentCaptor<Member> captor = ArgumentCaptor.forClass(Member.class);
        verify(memberRepository).saveAndFlush(captor.capture());  // 저장하려던 Member를 붙잡아서 확인
        Member saved = captor.getValue();

        assertThat(saved.getEmail()).isEqualTo("new@test.com");
        assertThat(saved.getPasswordHash()).isEqualTo("{bcrypt}hashed");  // 평문 저장 방지
        assertThat(saved.getAuthProvider()).isEqualTo(AuthProvider.LOCAL);
        assertThat(tokens.accessToken()).isEqualTo("access-token");
        assertThat(tokens.refreshToken()).isEqualTo("refresh-token");
    }

    @Test
    void 이미_가입된_이메일이면_저장하지_않고_중복_예외가_발생한다() {
        given(memberRepository.existsByEmail("me@test.com")).willReturn(true);

        assertThatThrownBy(() -> authService.signup(signupRequest("me@test.com")))
            .isInstanceOf(GeneralException.class)
            .hasFieldOrPropertyWithValue("errorCode", AuthErrorCode.DUPLICATED_EMAIL);

        verify(memberRepository, never()).saveAndFlush(any());
    }

    @Test
    void 동시_가입으로_DB_유니크_제약에_걸려도_중복_예외로_바꿔서_응답한다() {
        given(memberRepository.existsByEmail("me@test.com")).willReturn(false);  // 사전 검사는 통과했으나
        given(passwordEncoder.encode(any())).willReturn("{bcrypt}hashed");
        given(memberRepository.saveAndFlush(any())).willThrow(new DataIntegrityViolationException("uk"));  // 그 사이 다른 요청이 먼저 저장된 경우

        assertThatThrownBy(() -> authService.signup(signupRequest("me@test.com")))
            .isInstanceOf(GeneralException.class)
            .hasFieldOrPropertyWithValue("errorCode", AuthErrorCode.DUPLICATED_EMAIL);
    }

    private SignupRequest signupRequest(String email) {
        return new SignupRequest(email, "Passw0rd!", "Passw0rd!", "테스터", null, null);
    }

    @Test
    void 비밀번호가_맞으면_토큰을_발급한다() {
        Member member = localMember("{bcrypt}hashed");
        given(memberRepository.findByEmail("me@test.com")).willReturn(Optional.of(member));
        given(passwordEncoder.matches("Passw0rd!", "{bcrypt}hashed")).willReturn(true);
        given(jwtProvider.createAccessToken(any(), eq(Role.ROLE_USER))).willReturn("access-token");
        given(refreshTokenService.issue(any())).willReturn("refresh-token");

        AuthTokens tokens = authService.login(new LoginRequest(" Me@Test.com ", "Passw0rd!"));  // 정규화 확인

        assertThat(tokens.accessToken()).isEqualTo("access-token");
        assertThat(tokens.refreshToken()).isEqualTo("refresh-token");
    }

    @Test
    void 없는_이메일이어도_비밀번호_검증을_한_번_실행하고_401_예외가_발생한다() {
        given(memberRepository.findByEmail("none@test.com")).willReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("none@test.com", "Passw0rd!")))
            .isInstanceOf(GeneralException.class)
            .hasFieldOrPropertyWithValue("errorCode", AuthErrorCode.INVALID_CREDENTIALS);

        verify(passwordEncoder).matches(eq("Passw0rd!"), any());  // 타이밍 공격 대비 (더미 해시)
        verify(refreshTokenService, never()).issue(any());  // 로그인 실패 시 토큰 발급 안 함
    }

    @Test
    void 탈퇴_유예_계정은_비밀번호가_맞으면_403_예외가_발생한다() {
        Member member = localMember("{bcrypt}hashed");
        member.withdraw();
        given(memberRepository.findByEmail("me@test.com")).willReturn(Optional.of(member));
        given(passwordEncoder.matches("Passw0rd!", "{bcrypt}hashed")).willReturn(true);

        assertThatThrownBy(() -> authService.login(new LoginRequest("me@test.com", "Passw0rd!")))
            .isInstanceOf(GeneralException.class)
            .hasFieldOrPropertyWithValue("errorCode", AuthErrorCode.WITHDRAWN_MEMBER);

        verify(refreshTokenService, never()).issue(any());  // 로그인 실패 시 토큰 발급 안 함
    }

    @Test
    void 탈퇴_유예_계정이라도_비밀번호가_틀리면_탈퇴_여부를_알려주지_않는다() {
        Member member = localMember("{bcrypt}hashed");
        member.withdraw();
        given(memberRepository.findByEmail("me@test.com")).willReturn(Optional.of(member));
        given(passwordEncoder.matches("wrong!123", "{bcrypt}hashed")).willReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("me@test.com", "wrong!123")))
            .isInstanceOf(GeneralException.class)
            .hasFieldOrPropertyWithValue("errorCode", AuthErrorCode.INVALID_CREDENTIALS);  // 403이 아니라 401
    }

    private Member localMember(String passwordHash) {
        return Member.builder()
            .email("me@test.com")
            .passwordHash(passwordHash)
            .nickname("테스터")
            .authProvider(AuthProvider.LOCAL)
            .build();
    }

}
