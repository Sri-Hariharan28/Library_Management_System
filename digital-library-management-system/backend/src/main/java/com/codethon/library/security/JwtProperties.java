package com.codethon.library.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security.jwt")
public class JwtProperties {
    private String secret = "";
    private long expirationHours = 8;

    public String getSecret() { return secret; }
    public void setSecret(String secret) { this.secret = secret; }
    public long getExpirationHours() { return expirationHours; }
    public void setExpirationHours(long expirationHours) { this.expirationHours = expirationHours; }
}
