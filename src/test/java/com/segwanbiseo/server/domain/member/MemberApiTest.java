package com.segwanbiseo.server.domain.member;

import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static com.segwanbiseo.server.global.security.AuthMemberTestSupport.loginAs;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MemberApiTest {

    private static final String ME_URL = "/api/v1/users/me";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Test
    void 내_정보를_조회하면_공개_항목만_반환한다() throws Exception {
        Member me = memberRepository.save(Member.builder()
            .email("me@test.com")
            .passwordHash("hashed-password")
            .nickname("테스트닉네임")
            .authProvider(AuthProvider.LOCAL)
            .residenceCountry("KR")
            .preferredCurrency("KRW")
            .build());

        mockMvc.perform(get(ME_URL).with(loginAs(me)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.email").value("me@test.com"))
            .andExpect(jsonPath("$.result.nickname").value("테스트닉네임"))
            .andExpect(jsonPath("$.result.authProvider").value("LOCAL"))
            .andExpect(jsonPath("$.result.residenceCountry").value("KR"))
            .andExpect(jsonPath("$.result.preferredCurrency").value("KRW"))
            .andExpect(jsonPath("$.result.createdAt").isNotEmpty())
            .andExpect(jsonPath("$.result.length()").value(6));  // 비밀번호 해시 등 다른 필드가 추가로 노출되면 실패
    }

    @Test
    void 이메일이_없는_소셜_회원도_조회할_수_있다() throws Exception {
        Member kakaoMember = memberRepository.save(Member.builder()
            .nickname("카카오회원")
            .authProvider(AuthProvider.KAKAO)
            .providerUserId("1234567890")
            .build());

        mockMvc.perform(get(ME_URL).with(loginAs(kakaoMember)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.authProvider").value("KAKAO"))
            .andExpect(jsonPath("$.result.email").value(nullValue()));
    }

    @Test
    void 로그인하지_않으면_401을_반환한다() throws Exception {
        mockMvc.perform(get(ME_URL))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("COMMON_401"));
    }

    @Test
    void 토큰은_유효하지만_회원이_없으면_401을_반환한다() throws Exception {
        Member deleted = memberRepository.save(Member.builder()
            .email("deleted@test.com")
            .nickname("삭제회원")
            .authProvider(AuthProvider.LOCAL)
            .build());
        memberRepository.delete(deleted);
        memberRepository.flush();

        mockMvc.perform(get(ME_URL).with(loginAs(deleted)))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("COMMON_401"));
    }

}
