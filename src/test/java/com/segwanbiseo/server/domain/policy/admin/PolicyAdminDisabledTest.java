package com.segwanbiseo.server.domain.policy.admin;

import static com.segwanbiseo.server.global.security.AuthMemberTestSupport.loginAs;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.entity.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 설정하지 않으면 관리자 API 가 꺼져 있는지 (#29)
 */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class PolicyAdminDisabledTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void 기본_설정에서는_관리자도_쓸_수_없다() throws Exception {
        Member admin = Member.builder().email("admin@test.com").nickname("관리자")
            .authProvider(AuthProvider.LOCAL).build();
        ReflectionTestUtils.setField(admin, "id", 1L);
        ReflectionTestUtils.setField(admin, "role", Role.ROLE_ADMIN);

        mockMvc.perform(get("/api/v1/admin/policies").with(loginAs(admin))).andExpect(status().isNotFound());
    }
}
