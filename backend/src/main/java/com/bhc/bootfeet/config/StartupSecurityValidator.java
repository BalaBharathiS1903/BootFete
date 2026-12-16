package com.bhc.bootfeet.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component
public class StartupSecurityValidator {

    private static final List<String> WEAK_SECRET_SUBSTRINGS = List.of(
            "dev-only",
            "prod-jwt-secret",
            "change-in-production",
            "replace-with",
            "changeme",
            "secret-key",
            "bootfeet-2027",
            "123456"
    );

    private final String jwtSecret;
    private final String dbUrl;
    private final String dbUsername;
    private final String dbPassword;
    private final boolean requireStrongSecrets;
    private final boolean disallowRootDb;

    public StartupSecurityValidator(
            @Value("${app.jwt.secret:}") String jwtSecret,
            @Value("${spring.datasource.url:}") String dbUrl,
            @Value("${spring.datasource.username:}") String dbUsername,
            @Value("${spring.datasource.password:}") String dbPassword,
            @Value("${app.security.require-strong-secrets:true}") boolean requireStrongSecrets,
            @Value("${app.security.disallow-root-db:false}") boolean disallowRootDb) {
        this.jwtSecret = jwtSecret;
        this.dbUrl = dbUrl;
        this.dbUsername = dbUsername;
        this.dbPassword = dbPassword;
        this.requireStrongSecrets = requireStrongSecrets;
        this.disallowRootDb = disallowRootDb;
    }

    @PostConstruct
    public void validate() {
        validateJwtSecret(jwtSecret, requireStrongSecrets);

        if (dbUrl != null && dbUrl.toLowerCase(Locale.ROOT).startsWith("jdbc:mysql:")) {
            if (requireStrongSecrets && (dbPassword == null || dbPassword.isBlank())) {
                throw new IllegalStateException("DB_PASSWORD must be configured for MySQL datasources");
            }
            if (disallowRootDb && "root".equalsIgnoreCase(dbUsername != null ? dbUsername.trim() : "")) {
                throw new IllegalStateException("DB_USERNAME must not use MySQL root in production; configure a least-privilege application user");
            }
        }
    }

    public static void validateJwtSecret(String secret, boolean strict) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET must be configured and non-blank");
        }
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET must be at least 32 bytes long (256-bit minimum)");
        }
        if (strict) {
            String lower = secret.toLowerCase(Locale.ROOT);
            for (String weak : WEAK_SECRET_SUBSTRINGS) {
                if (lower.contains(weak)) {
                    throw new IllegalStateException("JWT_SECRET uses a weak or placeholder value; configure a strong random secret");
                }
            }
            Set<Byte> distinct = new HashSet<>();
            for (byte b : bytes) {
                distinct.add(b);
            }
            if (distinct.size() < 10) {
                throw new IllegalStateException("JWT_SECRET lacks sufficient character diversity");
            }
        }
    }
}
