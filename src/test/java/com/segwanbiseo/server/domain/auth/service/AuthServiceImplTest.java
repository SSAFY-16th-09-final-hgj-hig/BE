package com.segwanbiseo.server.domain.auth.service;

import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private MemberRepository memberRepository;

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
}

