package com.bibleauction.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(List<String> allowedOrigins, Jwt jwt) {

    public AppProperties {
        // Blank entries appear when an optional variable such as RENDER_EXTERNAL_URL is unset.
        allowedOrigins = allowedOrigins == null ? List.of()
                : allowedOrigins.stream().map(String::trim).filter(o -> !o.isEmpty()).toList();
    }

    public record Jwt(String secret, int playerTokenHours, int userTokenHours) {
    }
}
