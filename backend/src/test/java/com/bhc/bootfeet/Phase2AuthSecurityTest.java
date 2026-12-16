package com.bhc.bootfeet;

import com.bhc.bootfeet.config.DataSeeder;
import com.bhc.bootfeet.entity.Role;
import com.bhc.bootfeet.entity.RoleName;
import com.bhc.bootfeet.entity.User;
import com.bhc.bootfeet.repository.RoleRepository;
import com.bhc.bootfeet.repository.UserRepository;
import com.bhc.bootfeet.security.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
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

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private DataSeeder dataSeeder;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Value("${app.admin.default-password}")
    private String adminPassword;

    @Value("${spring.mail.username}")
    private String configuredMailUsername;

    @Test
    void protectedRoutesRejectUnauthenticatedRequestsWith401() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/team-lead/dashboard")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/student/dashboard")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/uploads/screenshots/test.png")).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenWithoutRoleUserIdOrIssuerIsRejectedWith401() throws Exception {
        String legacyToken = Jwts.builder()
                .subject("admin")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();

        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + legacyToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredTokenIsRejectedWith401() throws Exception {
        String expired = Jwts.builder()
                .issuer("bootfeet-api")
                .audience().add("bootfeet-portal").and()
                .subject("admin")
                .claim("userId", 1L)
                .claim("role", "ADMIN")
                .claim("tv", 0L)
                .issuedAt(new Date(System.currentTimeMillis() - 120_000))
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();

        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void studentRoleCannotAccessAdminEndpoints() throws Exception {
        String ghostToken = jwtUtil.generateToken(999999L, "ghost_student", "STUDENT");
        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + ghostToken))
                .andExpect(status().isUnauthorized());

        Role studentRole = roleRepository.findByName(RoleName.STUDENT).orElseThrow();
        User st = new User();
        st.setUsername("sec_student_test");
        st.setEmail("sec_student_test@test.bootfeet.local");
        st.setPasswordHash(passwordEncoder.encode("TempOtp@1234"));
        st.setRole(studentRole);
        st.setActive(true);
        st = userRepository.save(st);

        String studentToken = jwtUtil.generateToken(st.getId(), st.getUsername(), "STUDENT", st.getTokenVersion());
        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void mustChangePasswordBlocksPortalUntilChanged() throws Exception {
        Role tlRole = roleRepository.findByName(RoleName.TEAM_LEAD).orElseThrow();
        User tl = new User();
        tl.setUsername("force_change_tl");
        tl.setEmail("force_change_tl@test.bootfeet.local");
        tl.setPasswordHash(passwordEncoder.encode("InitialLead#123"));
        tl.setRole(tlRole);
        tl.setActive(true);
        tl.setMustChangePassword(true);
        tl = userRepository.save(tl);

        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"force_change_tl\",\"password\":\"InitialLead#123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andReturn();
        String token = objectMapper.readTree(loginRes.getResponse().getContentAsString()).get("token").asText();

        mockMvc.perform(get("/api/team-lead/dashboard")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mustChangePassword").value(true));

        MvcResult changeRes = mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"InitialLead#123\",\"newPassword\":\"UpdatedLead#999!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(false))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        // Old token revoked upon password change
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());

        String freshToken = objectMapper.readTree(changeRes.getResponse().getContentAsString()).get("token").asText();
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + freshToken))
                .andExpect(status().isOk());
    }

    @Test
    void unifiedLoginWorksForSeededAdminAndDataSeederDoesNotOverwritePassword() throws Exception {
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"" + adminPassword + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.userId").isNumber())
                .andExpect(jsonPath("$.mustChangePassword").value(false))
                .andReturn();

        String adminToken = objectMapper.readTree(loginRes.getResponse().getContentAsString()).get("token").asText();
        String previousHash = userRepository.findByUsernameIgnoreCase("admin").orElseThrow().getPasswordHash();

        // Re-running DataSeeder must NOT reset or overwrite existing admin credentials
        dataSeeder.run();
        String afterHash = userRepository.findByUsernameIgnoreCase("admin").orElseThrow().getPasswordHash();
        assertThat(afterHash).isEqualTo(previousHash);

        // Logout immediately revokes JWT
        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void emailStatusShowsConfiguredAdminSenderAndBroadcastChecksPassword() throws Exception {
        User adminUser = userRepository.findByUsernameIgnoreCase("admin").orElseThrow();
        String adminToken = jwtUtil.generateToken(adminUser.getId(), adminUser.getUsername(), "ADMIN", adminUser.getTokenVersion());

        mockMvc.perform(get("/api/admin/email/status")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.senderEmail").value(configuredMailUsername))
                .andExpect(jsonPath("$.configured").value(false));

        mockMvc.perform(post("/api/admin/email/broadcast")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"audience\":\"ALL_STUDENTS\",\"subject\":\"Test\",\"message\":\"Hello\"}"))
                .andExpect(status().isBadRequest());
    }
}
