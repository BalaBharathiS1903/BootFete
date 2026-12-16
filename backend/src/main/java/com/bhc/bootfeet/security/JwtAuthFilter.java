package com.bhc.bootfeet.security;

import com.bhc.bootfeet.entity.RoleName;
import com.bhc.bootfeet.entity.User;
import com.bhc.bootfeet.repository.UserRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Set;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    public static final String AUTH_ERROR_ATTR = "bootfeet.auth.error";

    private static final Set<String> ALLOWED_DURING_PASSWORD_CHANGE = Set.of(
            "/api/auth/change-password",
            "/api/auth/me",
            "/api/auth/logout"
    );

    private static final Set<String> PUBLIC_AUTH_PATHS = Set.of(
            "/api/auth/login",
            "/api/auth/request-otp",
            "/api/admin/auth/login"
    );

    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;

    public JwtAuthFilter(JwtUtil jwtUtil, UserRepository userRepository) {
        this.jwtUtil = jwtUtil;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String uri = request.getRequestURI();
        if (PUBLIC_AUTH_PATHS.contains(uri)) {
            SecurityContextHolder.clearContext();
            filterChain.doFilter(request, response);
            return;
        }

        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7).trim();
            try {
                Claims claims = jwtUtil.parseClaims(token);
                String username = claims.getSubject();
                Long userId = jwtUtil.extractUserId(claims);
                String role = jwtUtil.extractRole(claims);
                Long tokenVersion = jwtUtil.extractTokenVersion(claims);

                if (username == null || username.isBlank() || userId == null || !isValidRole(role) || tokenVersion == null) {
                    SecurityContextHolder.clearContext();
                    request.setAttribute(AUTH_ERROR_ATTR, "Invalid authentication token claims");
                } else {
                    User user = userRepository.findById(userId).orElse(null);
                    if (user == null || !user.isActive()
                            || !user.getRole().getName().name().equals(role)
                            || user.getTokenVersion() != tokenVersion) {
                        SecurityContextHolder.clearContext();
                        request.setAttribute(AUTH_ERROR_ATTR, "Session expired or revoked");
                    } else if (user.isMustChangePassword() && !isAllowedDuringPasswordChange(uri)) {
                        SecurityContextHolder.clearContext();
                        response.setStatus(HttpStatus.FORBIDDEN.value());
                        response.setContentType("application/json");
                        response.getWriter().write("{\"error\":\"Password change required before accessing portal resources\",\"mustChangePassword\":true}");
                        return;
                    } else {
                        AuthenticatedUser principal = new AuthenticatedUser(user.getId(), user.getUsername(), role);
                        var auth = new UsernamePasswordAuthenticationToken(
                                principal,
                                null,
                                List.of(new SimpleGrantedAuthority("ROLE_" + role))
                        );
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    }
                }
            } catch (Exception ex) {
                SecurityContextHolder.clearContext();
                request.setAttribute(AUTH_ERROR_ATTR, "Invalid or expired authentication token");
            }
        }
        filterChain.doFilter(request, response);
    }

    private boolean isAllowedDuringPasswordChange(String uri) {
        return ALLOWED_DURING_PASSWORD_CHANGE.contains(uri) || uri.startsWith("/api/public/");
    }

    private boolean isValidRole(String role) {
        if (role == null) return false;
        try {
            RoleName.valueOf(role);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
