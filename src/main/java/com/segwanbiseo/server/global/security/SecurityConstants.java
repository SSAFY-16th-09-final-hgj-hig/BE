package com.segwanbiseo.server.global.security;

import java.util.List;

public final class SecurityConstants {

    // 인증 없이 GET으로 열어둘 경로 (actuator는 health 만)
    public static final List<String> PUBLIC_GET_PATHS = List.of(
        "/api/v1/health",
        "/actuator/health",
        "/api/v1/auth/email-availability",
        "/api/v1/auth/kakao/login",
        "/api/v1/auth/kakao/withdrawal/cancel",
        "/api/v1/auth/kakao/callback"  // state 쿠키로 요청한 브라우저인지 검증
    );

    // 인증 없이 POST로 열어둘 경로
    public static final List<String> PUBLIC_POST_PATHS = List.of(
        "/api/v1/auth/signup",
        "/api/v1/auth/login",
        "/api/v1/auth/reissue",  // Access Token이 만료된 상태에서 호출
        "/api/v1/auth/logout",  // Access Token이 만료되어도 로그아웃 가능
        "/api/v1/auth/withdrawal/cancel"  // 탈퇴 회원은 로그인할 수 없으므로 이메일, 비밀번호로 확인
    );

    // Swagger 문서 (운영 노출 여부는 SWAGGER_ENABLED로 제어)
    public static final List<String> SWAGGER_PATHS = List.of(
        "/v3/api-docs/**",
        "/swagger-ui/**",
        "/swagger-ui.html"
    );

    // 관리자(ROLE_ADMIN)만 쓸 수 있는 경로
    public static final String ADMIN_PATHS = "/api/v1/admin/**";

    private SecurityConstants() {  // 상수 전용 클래스라 객체 생성 방지
    }

}
