package com.segwanbiseo.server.global.config;

import com.segwanbiseo.server.global.security.cookie.AuthCookieFactory;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SwaggerConfig {

    private static final String SECURITY_SCHEME_NAME = "Access Token Cookie";

    @Bean
    public OpenAPI openAPI() {
        SecurityScheme securityScheme = new SecurityScheme()
            .type(SecurityScheme.Type.APIKEY)
            .in(SecurityScheme.In.COOKIE)
            .name(AuthCookieFactory.ACCESS_TOKEN_COOKIE);  // 로그인 API를 실행하면 브라우저가 자동 전송

        return new OpenAPI()
            .info(
                new Info()
                    .title("세관비서 API")
                    .description("세관비서 서버 API 문서")
                    .version("v1")
            )
            // 상대 경로로 두어 로컬/배포(HTTPS 프록시) 환경 모두에서 Try it out 이 동작하도록 한다.
            .addServersItem(new Server().url("/"))
            .components(
                new Components()
                    .addSecuritySchemes(SECURITY_SCHEME_NAME, securityScheme)
            )
            .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME));
    }
}
