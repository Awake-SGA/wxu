package com.wxu.edurecsys.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "jwt")
public class JwtProperties {

    private String secret = "edu-recsys-jwt-secret-key-please-change-in-production-2026";
    private int expirationHours = 24;
}
