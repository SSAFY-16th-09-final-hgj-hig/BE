package com.segwanbiseo.server.global.security.jwt;

import com.segwanbiseo.server.domain.member.entity.MemberStatus;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import com.segwanbiseo.server.global.security.AuthMember;
import com.segwanbiseo.server.global.security.cookie.AuthCookieFactory;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.WebUtils;

import java.io.IOException;
import java.util.List;

// @Component 금지 (Filter 빈은 서블릿 체인에 자동 등록되서 이중 실행되므로 SecurityConfig에서 직접 생성)
@Slf4j
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {  // 인증 없이 다음 필터로 넘겨서 CustomAuthenticationEntryPoint가 401 응답하도록 구현

    private final JwtProvider jwtProvider;
    private final MemberRepository memberRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String token = resolveToken(request);

        if (token != null) {
            try {
                Claims claims = jwtProvider.parseClaims(token);
                AuthMember authMember = new AuthMember(jwtProvider.getMemberId(claims), jwtProvider.getRole(claims));

                if (memberRepository.existsByIdAndStatus(authMember.memberId(), MemberStatus.ACTIVE)) {  // 탈퇴하면 남은 토큰도 즉시 차단
                    authenticate(authMember);
                }
            }
            catch (JwtException | IllegalArgumentException e) {  // 보호된 경로에 인증 없이 접근하면 EntryPoint가 401 응답
                SecurityContextHolder.clearContext();

                log.debug("JWT 인증 실패: {}", e.getClass().getSimpleName());
            }
        }

        filterChain.doFilter(request, response);  // 토큰 유무와 상관없이 항상 다음 필터로 넘기기
    }

    private void authenticate(AuthMember authMember) {
        UsernamePasswordAuthenticationToken authentication =
            UsernamePasswordAuthenticationToken.authenticated(
                authMember,
                null,
                List.of(new SimpleGrantedAuthority(authMember.role().name()))
            );

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
    }

    private String resolveToken(HttpServletRequest request) {  // Access Token 쿠키에서만 꺼내기
        Cookie cookie = WebUtils.getCookie(request, AuthCookieFactory.ACCESS_TOKEN_COOKIE);

        return (cookie != null) ? cookie.getValue() : null;
    }

}
