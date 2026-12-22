package com.segwanbiseo.server.domain.auth;

import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.global.exception.ErrorCode;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional  // 테스트마다 롤백해서 저장한 회원이 다른 테스트에 영향 주는 것 방지
class AuthApiTest {

    private static final String EMAIL_AVAILABILITY_URL = "/api/v1/auth/email-availability";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager entityManager;

    @Test
    void 토큰_없이도_이메일_중복_확인을_할_수_있다() throws Exception {
        mockMvc.perform(get(EMAIL_AVAILABILITY_URL).param("email", "new@test.com"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isSuccess").value(true))
            .andExpect(jsonPath("$.result.available").value(true));
    }

    @Test
    void 이미_가입된_이메일은_대소문자가_달라도_사용할_수_없다() throws Exception {
        saveMember("me@test.com");

        mockMvc.perform(get(EMAIL_AVAILABILITY_URL).param("email", "ME@test.com"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.available").value(false));
    }

    @Test
    void 탈퇴_유예_중인_계정의_이메일도_사용할_수_없다() throws Exception {
        Member member = saveMember("withdrawn@test.com");
        member.withdraw();

        mockMvc.perform(get(EMAIL_AVAILABILITY_URL).param("email", "withdrawn@test.com"))
            .andExpect(jsonPath("$.result.available").value(false));
    }

    @Test
    void 이메일_형식이_아니면_400을_반환한다() throws Exception {
        mockMvc.perform(get(EMAIL_AVAILABILITY_URL).param("email", "not-an-email"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.isSuccess").value(false))
            .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_INPUT_VALUE.getCode()));
    }

    private Member saveMember(String email) {
        Member member = Member.builder()
            .email(email)
            .passwordHash("hash")
            .nickname("테스터")
            .authProvider(AuthProvider.LOCAL)
            .build();
        entityManager.persist(member);
        return member;
    }

}
