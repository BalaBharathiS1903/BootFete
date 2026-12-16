package com.bhc.bootfeet.security;

import com.bhc.bootfeet.config.StartupSecurityValidator;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

@Component
public class JwtUtil {

    private final SecretKey secretKey;
    private final String issuer;
    private final String audience;
    private final long expirationMs;

    public JwtUtil(
            @Value("${app.jwt.secret:}") String secret,
            @Value("${app.jwt.issuer:bootfeet-api}") String issuer,
            @Value("${app.jwt.audience:bootfeet-portal}") String audience,
            @Value("${app.jwt.expiration-ms:86400000}") long expirationMs,
            @Value("${app.security.require-strong-secrets:true}") boolean requireStrongSecrets) {
        StartupSecurityValidator.validateJwtSecret(secret, requireStrongSecrets);
        if (expirationMs <= 0) {
            throw new IllegalStateException("app.jwt.expiration-ms must be positive");
        }
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.issuer = issuer;
        this.audience = audience;
        this.expirationMs = expirationMs;
    }

    public String generateToken(Long userId, String username, String role) {
        return generateToken(userId, username, role, 0L);
    }

    public String generateToken(Long userId, String username, String role, long tokenVersion) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .issuer(issuer)
                .audience().add(audience).and()
                .subject(username)
                .claim("userId", userId)
                .claim("role", role)
                .claim("tv", tokenVersion)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(secretKey)
                .compact();
    }

    public Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .requireIssuer(issuer)
                .requireAudience(audience)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public Long extractUserId(Claims claims) {
        Object raw = claims.get("userId");
        if (raw instanceof Number num) {
            return num.longValue();
        }
        return null;
    }

    public String extractRole(Claims claims) {
        return claims.get("role", String.class);
    }

    public Long extractTokenVersion(Claims claims) {
        Object raw = claims.get("tv");
        if (raw instanceof Number num) {
            return num.longValue();
        }
        return null;
    }

    public boolean isValid(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }
}
