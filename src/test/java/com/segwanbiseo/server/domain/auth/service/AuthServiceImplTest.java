package com.segwanbiseo.server.domain.auth.service;

import com.segwanbiseo.server.domain.auth.dto.request.SignupRequest;
import com.segwanbiseo.server.domain.auth.dto.response.TokenResponse;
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

        TokenResponse response = authService.signup(signupRequest(" New@Test.com "));

        ArgumentCaptor<Member> captor = ArgumentCaptor.forClass(Member.class);
        verify(memberRepository).saveAndFlush(captor.capture());  // 저장하려던 Member를 붙잡아서 확인
        Member saved = captor.getValue();

        assertThat(saved.getEmail()).isEqualTo("new@test.com");
        assertThat(saved.getPasswordHash()).isEqualTo("{bcrypt}hashed");  // 평문 저장 방지
        assertThat(saved.getAuthProvider()).isEqualTo(AuthProvider.LOCAL);
        assertThat(response.accessToken()).isEqualTo("access-token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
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

}

