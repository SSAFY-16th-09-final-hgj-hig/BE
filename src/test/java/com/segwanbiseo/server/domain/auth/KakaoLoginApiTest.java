package com.segwanbiseo.server.domain.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
public class KakaoLoginApiTest {

    private static final String LOGIN_URL = "/api/v1/auth/kakao/login";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void 로그인을_시작하면_state_쿠키를_받고_카카오로_이동한다() throws Exception {
        MockHttpServletResponse response = mockMvc.perform(get(LOGIN_URL))
            .andExpect(status().isFound())
            .andExpect(cookie().httpOnly("oauth_state", true))
            .andReturn().getResponse();

        String state = response.getCookie("oauth_state").getValue();

        assertThat(response.getHeader("Location")).isEqualTo(
            "https://kauth.kakao.com/oauth/authorize?response_type=code&client_id=test-client-id"
                + "&redirect_uri=http%3A%2F%2Flocalhost%3A8080%2Fapi%2Fv1%2Fauth%2Fkakao%2Fcallback"
                + "&state=" + state);
    }

}
