package com.segwanbiseo.server.domain.member;

import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static com.segwanbiseo.server.global.security.AuthMemberTestSupport.loginAs;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class MemberUpdateApiTest {

    private static final String ME_URL = "/api/v1/users/me";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    private Member me;

    @BeforeEach
    void setUp() {
        me = memberRepository.save(Member.builder()
            .email("update@test.com")
            .passwordHash("hashed-password")
            .nickname("원래닉네임")
            .authProvider(AuthProvider.LOCAL)
            .residenceCountry("KR")
            .preferredCurrency("KRW")
            .build());
    }

    @AfterEach
    void tearDown() {
        memberRepository.deleteById(me.getId());
    }

    @Test
    void 보낸_값만_수정되고_DB에_저장된다() throws Exception {
        update("{\"nickname\":\"새닉네임\",\"preferredCurrency\":\"USD\"}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.nickname").value("새닉네임"))
            .andExpect(jsonPath("$.result.residenceCountry").value("KR"))
            .andExpect(jsonPath("$.result.preferredCurrency").value("USD"));

        Member saved = memberRepository.findById(me.getId()).orElseThrow();
        assertThat(saved.getNickname()).isEqualTo("새닉네임");
        assertThat(saved.getResidenceCountry()).isEqualTo("KR");
        assertThat(saved.getPreferredCurrency()).isEqualTo("USD");
    }

    @Test
    void 이메일과_권한을_보내도_바뀌지_않는다() throws Exception {
        update("{\"nickname\":\"새닉네임\",\"email\":\"hacker@test.com\",\"role\":\"ROLE_ADMIN\"}")
            .andExpect(status().isOk());

        Member saved = memberRepository.findById(me.getId()).orElseThrow();
        assertThat(saved.getEmail()).isEqualTo("update@test.com");
        assertThat(saved.getRole()).isEqualTo(me.getRole());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"nickname\":\"가\"}",
        "{\"nickname\":\"열두자를넘는아주긴닉네임입니다\"}",
        "{\"nickname\":\"   \"}",
        "{\"residenceCountry\":\"kr\"}",
        "{\"preferredCurrency\":\"WON1\"}"
    })
    void 형식이_잘못되면_400이고_값이_유지된다(String body) throws Exception {
        update(body)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("COMMON_400_1"));

        Member saved = memberRepository.findById(me.getId()).orElseThrow();
        assertThat(saved.getNickname()).isEqualTo("원래닉네임");
    }

    @Test
    void 로그인하지_않으면_401을_반환한다() throws Exception {
        mockMvc.perform(patch(ME_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nickname\":\"새닉네임\"}"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("COMMON_401"));
    }

    private ResultActions update(String body) throws Exception {
        return mockMvc.perform(patch(ME_URL)
            .with(loginAs(me))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
    }

}
