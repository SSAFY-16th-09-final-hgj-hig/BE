package com.segwanbiseo.server.global.security;

import com.segwanbiseo.server.global.security.handler.CustomAuthenticationEntryPoint;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

import static com.segwanbiseo.server.global.security.SecurityConstants.PUBLIC_GET_PATHS;
import static com.segwanbiseo.server.global.security.SecurityConstants.SWAGGER_PATHS;

@RequiredArgsConstructor
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final CustomAuthenticationEntryPoint authenticationEntryPoint;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        http.csrf(AbstractHttpConfigurer::disable)  // JWT를 헤더로 보내는 방식이기에 CSRF 보호 불필요, 세션 쿠키 인증 방식은 비활성
            .formLogin(AbstractHttpConfigurer::disable)  // 기본 /login 페이지 제거
            .httpBasic(AbstractHttpConfigurer::disable)  // Basic 인증 팝업 제거
            .logout(AbstractHttpConfigurer::disable)  // 로그아웃 기능은 직접 구현
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))  // STATELESS 설정
            .exceptionHandling(exception -> exception
                .authenticationEntryPoint(authenticationEntryPoint))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, PUBLIC_GET_PATHS.toArray(String[]::new)).permitAll()
                .requestMatchers(SWAGGER_PATHS.toArray(String[]::new)).permitAll()
                .anyRequest().authenticated());  // 위 2가지 제외한 나머지는 모두 인증 필요

        return http.build();
    }

}
