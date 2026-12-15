package com.bhc.bootfeet;

import com.bhc.bootfeet.security.JwtUtil;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Phase2AuthSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Test
    void protectedRoutesRejectUnauthenticatedRequests() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/team-lead/dashboard")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/student/dashboard")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isForbidden());
    }

    @Test
    void tokenWithoutRoleOrUserIdIsRejected() throws Exception {
        String legacyToken = Jwts.builder()
                .subject("admin")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();

        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + legacyToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void studentRoleCannotAccessAdminEndpoints() throws Exception {
        String studentToken = jwtUtil.generateToken(999L, "student1", "STUDENT");

        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void unifiedLoginWorksForSeededAdmin() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"Bala@bhc_4181\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.userId").isNumber())
                .andExpect(jsonPath("$.mustChangePassword").value(false));
    }

    @Test
    void emailStatusShowsConfiguredAdminSenderAndBroadcastChecksPassword() throws Exception {
        String adminToken = jwtUtil.generateToken(1L, "admin", "ADMIN");

        mockMvc.perform(get("/api/admin/email/status")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.senderEmail").value("balabharathis1905@gmail.com"))
                .andExpect(jsonPath("$.configured").value(false));

        mockMvc.perform(post("/api/admin/email/broadcast")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"audience\":\"ALL_STUDENTS\",\"subject\":\"Test\",\"message\":\"Hello\"}"))
                .andExpect(status().isBadRequest());
    }
}
