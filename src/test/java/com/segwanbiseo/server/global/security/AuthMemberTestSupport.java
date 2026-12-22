package com.segwanbiseo.server.global.security;

import com.segwanbiseo.server.domain.member.entity.Member;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;

public final class AuthMemberTestSupport {

    private AuthMemberTestSupport() {  // static 메서드만 제공하므로 객체 생성 방지
    }

    public static RequestPostProcessor loginAs(Member member) {  // 해당 회원이 로그인한 상태로 요청 보내기
        AuthMember authMember = new AuthMember(member.getId(), member.getRole());

        return authentication(UsernamePasswordAuthenticationToken.authenticated(
            authMember,
            null,
            List.of(new SimpleGrantedAuthority(authMember.role().name()))
        ));
    }

}
