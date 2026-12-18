package com.bhc.bootfeet.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

@Component
public class FormSecretFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(FormSecretFilter.class);
    private static final String WEBHOOK_PATH = "/api/integrations/google-form";

    private final String formSecret;

    public FormSecretFilter(@Value("${app.google-form.secret:}") String formSecret) {
        this.formSecret = formSecret;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        if (path == null || path.isEmpty()) {
            path = request.getRequestURI().substring(request.getContextPath().length());
        }
        return !WEBHOOK_PATH.equals(path) && !(WEBHOOK_PATH + "/").equals(path);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        if (formSecret == null || formSecret.isBlank()) {
            log.warn("Rejected Google Form webhook because GOOGLE_FORM_SECRET is not configured");
            writeUnauthorized(response, "Google Form webhook secret is not configured on the server");
            return;
        }
        String provided = request.getHeader("X-FORM-SECRET");
        if (provided == null || provided.isBlank() || !constantTimeEquals(formSecret, provided)) {
            log.warn("Rejected Google Form webhook with invalid or missing X-FORM-SECRET from {}", request.getRemoteAddr());
            writeUnauthorized(response, "Invalid or missing X-FORM-SECRET");
            return;
        }
        filterChain.doFilter(request, response);
    }

    private void writeUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }

    private boolean constantTimeEquals(String expected, String provided) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] a = md.digest(expected.getBytes(StandardCharsets.UTF_8));
            byte[] b = md.digest(provided.getBytes(StandardCharsets.UTF_8));
            return MessageDigest.isEqual(a, b);
        } catch (NoSuchAlgorithmException ex) {
            return MessageDigest.isEqual(
                    expected.getBytes(StandardCharsets.UTF_8),
                    provided.getBytes(StandardCharsets.UTF_8)
            );
        }
    }
}
