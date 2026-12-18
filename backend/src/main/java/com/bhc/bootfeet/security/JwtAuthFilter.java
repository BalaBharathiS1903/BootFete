package com.bhc.bootfeet.security;

import com.bhc.bootfeet.entity.RoleName;
import com.bhc.bootfeet.entity.User;
import com.bhc.bootfeet.repository.UserRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    @org.springframework.beans.factory.annotation.Value("${app.admin.email}")
    private String adminEmail;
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
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7).trim();
            try {
                Claims claims = jwtUtil.parseClaims(token);
                String username = claims.getSubject();
                Long userId = jwtUtil.extractUserId(claims);
                String role = jwtUtil.extractRole(claims);
                Integer tokenVersion = jwtUtil.extractTokenVersion(claims);

                if (username != null && !username.isBlank() && userId != null && tokenVersion != null && isValidRole(role)) {
                    User user = userRepository.findWithRoleById(userId).orElse(null);
                    boolean activeAndValidVersion = user != null
                            && user.isActive() && user.getRole()!=null
                            && (!"ADMIN".equals(role) || adminEmail.trim().equalsIgnoreCase(user.getEmail()))
                            && user.getUsername().equalsIgnoreCase(username)
                            && user.getRole().getName().name().equals(role)
                            && tokenVersion.intValue() == user.getTokenVersion();
                    if (activeAndValidVersion) {
                        AuthenticatedUser principal = new AuthenticatedUser(userId, user.getUsername(), role);
                        var auth = new UsernamePasswordAuthenticationToken(
                                principal,
                                null,
                                List.of(new SimpleGrantedAuthority("ROLE_" + role))
                        );
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    }
                }
            } catch (io.jsonwebtoken.JwtException | IllegalArgumentException invalidToken) {
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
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
