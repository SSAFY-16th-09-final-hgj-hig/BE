package com.segwanbiseo.server.global.security.cookie;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "auth.cookie")
public record AuthCookieProperties(
    @DefaultValue("true") boolean secure  // HTTPS에서만 전송 (로컬(HTTP)에서만 false로 설정)
) {
}
