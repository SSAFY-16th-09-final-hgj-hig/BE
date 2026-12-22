package com.segwanbiseo.server.global.security.jwt;

import com.segwanbiseo.server.global.security.AuthMember;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

// @Component 금지 (Filter 빈은 서블릿 체인에 자동 등록되서 이중 실행되므로 SecurityConfig에서 직접 생성)
@Slf4j
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {  // 인증 없이 다음 필터로 넘겨서 CustomAuthenticationEntryPoint가 401 응답하도록 구현

    private static final String BEARER_PREFIX = "Bearer ";
    private final JwtProvider jwtProvider;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String token = resolveToken(request);

        if (token != null) {
            try {
                Claims claims = jwtProvider.parseClaims(token);
                AuthMember authMember = new AuthMember(jwtProvider.getMemberId(claims), jwtProvider.getRole(claims));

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
            catch (JwtException | IllegalArgumentException e) {  // 보호된 경로에 인증 없이 접근하면 EntryPoint가 401 응답
                SecurityContextHolder.clearContext();

                log.debug("JWT 인증 실패: {}", e.getClass().getSimpleName());
            }
        }

        filterChain.doFilter(request, response);  // 토큰 유무와 상관없이 항상 다음 필터로 넘기기
    }

    private String resolveToken(HttpServletRequest request) {  // 헤더에서 토큰만 꺼내기
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (header != null && header.startsWith(BEARER_PREFIX)) {
            return header.substring(BEARER_PREFIX.length());
        }

        return null;
    }

}
