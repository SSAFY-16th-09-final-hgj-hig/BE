package com.segwanbiseo.server.global.security;

import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import com.segwanbiseo.server.global.security.cors.CorsProperties;
import com.segwanbiseo.server.global.security.handler.CustomAccessDeniedHandler;
import com.segwanbiseo.server.global.security.handler.CustomAuthenticationEntryPoint;
import com.segwanbiseo.server.global.security.jwt.JwtAuthenticationFilter;
import com.segwanbiseo.server.global.security.jwt.JwtProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.time.Duration;
import java.util.List;

import static com.segwanbiseo.server.global.security.SecurityConstants.*;

@RequiredArgsConstructor
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final CustomAuthenticationEntryPoint authenticationEntryPoint;
    private final CustomAccessDeniedHandler accessDeniedHandler;
    private final JwtProvider jwtProvider;
    private final MemberRepository memberRepository;
    private final CorsProperties corsProperties;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        http.csrf(AbstractHttpConfigurer::disable)  // CSRF 토큰 대신 SameSite=Lax 쿠키와 아래 CORS Origin 검사로 방어
            .cors(Customizer.withDefaults())  // corsConfigurationSource 빈 사용, 허용하지 않은 Origin은 403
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
                .requestMatchers(ADMIN_PATHS).hasRole("ADMIN")
                .anyRequest().authenticated())  // 위 경로 제외 나머지는 모두 인증 필요
            .addFilterBefore(new JwtAuthenticationFilter(jwtProvider, memberRepository), UsernamePasswordAuthenticationFilter.class);  // 인가 검사 전에 토큰으로 인증 상태 만들기

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(corsProperties.allowedOrigins());  // 쿠키를 함께 쓰므로 "*" 사용 불가
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
        configuration.setAllowedHeaders(List.of(HttpHeaders.CONTENT_TYPE));
        configuration.setExposedHeaders(List.of("X-Request-Id"));  // FE에서 오류 문의용 추적 ID
        configuration.setAllowCredentials(true);  // 다른 Origin의 FE가 쿠키를 주고받을 수 있게 허용
        configuration.setMaxAge(Duration.ofHours(1));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);

        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();  // 기본 BCrypt, 저장 형식 {bcrypt}...
    }

}
