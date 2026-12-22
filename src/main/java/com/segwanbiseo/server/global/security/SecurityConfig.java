package com.segwanbiseo.server.global.security;

import com.segwanbiseo.server.global.security.handler.CustomAccessDeniedHandler;
import com.segwanbiseo.server.global.security.handler.CustomAuthenticationEntryPoint;
import com.segwanbiseo.server.global.security.jwt.JwtAuthenticationFilter;
import com.segwanbiseo.server.global.security.jwt.JwtProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import static com.segwanbiseo.server.global.security.SecurityConstants.*;

@RequiredArgsConstructor
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final CustomAuthenticationEntryPoint authenticationEntryPoint;
    private final CustomAccessDeniedHandler accessDeniedHandler;
    private final JwtProvider jwtProvider;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        http.csrf(AbstractHttpConfigurer::disable)  // JWT를 Authorization 헤더로 보내는 방식이므로 CSRF 보호 불필요
            .formLogin(AbstractHttpConfigurer::disable)  // 기본 /login 페이지 제거
            .httpBasic(AbstractHttpConfigurer::disable)  // Basic 인증 팝업 제거
            .logout(AbstractHttpConfigurer::disable)  // 로그아웃 기능은 직접 구현
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))  // STATELESS 설정
            .exceptionHandling(exception -> exception
                .authenticationEntryPoint(authenticationEntryPoint)  // 401, 인증 안됨
                .accessDeniedHandler(accessDeniedHandler))  // 403, 인증은 되었으나 권한이 없음
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, PUBLIC_GET_PATHS.toArray(String[]::new)).permitAll()
                .requestMatchers(HttpMethod.POST, PUBLIC_POST_PATHS.toArray(String[]::new)).permitAll()
                .requestMatchers(SWAGGER_PATHS.toArray(String[]::new)).permitAll()
                .anyRequest().authenticated())  // 위 경로 제외 나머지는 모두 인증 필요
            .addFilterBefore(new JwtAuthenticationFilter(jwtProvider), UsernamePasswordAuthenticationFilter.class);  // 인가 검사 전에 토큰으로 인증 상태 만들기

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();  // 기본 BCrypt, 저장 형식 {bcrypt}...
    }

}
