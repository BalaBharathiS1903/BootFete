package com.bhc.bootfeet;

import com.bhc.bootfeet.config.StartupSecurityValidator;
import com.bhc.bootfeet.entity.Event;
import com.bhc.bootfeet.entity.Registration;
import com.bhc.bootfeet.entity.User;
import com.bhc.bootfeet.repository.*;
import com.bhc.bootfeet.security.JwtUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityAndWorkflowRemediationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private RegistrationRepository registrationRepository;

    @Autowired
    private AttemptRepository attemptRepository;

    @Autowired
    private ResultRepository resultRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String adminToken() {
        User admin = userRepository.findByUsernameIgnoreCase("admin").orElseThrow();
        return jwtUtil.generateToken(admin.getId(), admin.getUsername(), "ADMIN", admin.getTokenVersion());
    }

    private byte[] createValidPngBytes() throws Exception {
        BufferedImage img = new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        return baos.toByteArray();
    }

    @Test
    void startupValidatorRejectsWeakSecretsAndAcceptsStrongOnes() {
        assertThatThrownBy(() -> StartupSecurityValidator.validateJwtSecret("short", true))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> StartupSecurityValidator.validateJwtSecret("dev-only-secret-key-change-in-production-minimum-32-chars", true))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> StartupSecurityValidator.validateJwtSecret("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", true))
                .isInstanceOf(IllegalStateException.class);
        StartupSecurityValidator.validateJwtSecret("ValidStrong#RandomKey-2027-BootFete-98a7c6e5d4b3", true);
    }

    @Test
    void paymentScreenshotSecurityRejectsSpoofedFilesAndEnforcesAuth() throws Exception {
        List<Event> events = eventRepository.findAll();
        Long paidEventId = events.stream().filter(e -> e.getFee().doubleValue() > 0).findFirst().orElseThrow().getId();

        // Register two distinct students
        MvcResult reg1Res = mockMvc.perform(post("/api/public/registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Pay Student 1\",\"registerNo\":\"25PAY001\",\"college\":\"BHC\",\"department\":\"MCA\",\"year\":\"II\",\"email\":\"pay1@test.local\",\"phone\":\"9876543210\",\"eventIds\":[" + paidEventId + "]}"))
                .andExpect(status().isCreated())
                .andReturn();
        String code1 = objectMapper.readTree(reg1Res.getResponse().getContentAsString()).get("registrationCode").asText();

        MvcResult reg2Res = mockMvc.perform(post("/api/public/registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Pay Student 2\",\"registerNo\":\"25PAY002\",\"college\":\"BHC\",\"department\":\"MCA\",\"year\":\"II\",\"email\":\"pay2@test.local\",\"phone\":\"9876543211\",\"eventIds\":[" + paidEventId + "]}"))
                .andExpect(status().isCreated())
                .andReturn();
        String code2 = objectMapper.readTree(reg2Res.getResponse().getContentAsString()).get("registrationCode").asText();

        // Spoofed HTML file claiming image/png must be rejected
        MockMultipartFile spoofed = new MockMultipartFile(
                "screenshot", "evil.png", "image/png", "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/public/registrations/manual-upi")
                        .file(spoofed)
                        .param("registrationCode", code1)
                        .param("utrNumber", "UTR12345678"))
                .andExpect(status().isBadRequest());

        // Real PNG upload succeeds
        MockMultipartFile validPng = new MockMultipartFile("screenshot", "receipt.png", "image/png", createValidPngBytes());
        mockMvc.perform(multipart("/api/public/registrations/manual-upi")
                        .file(validPng)
                        .param("registrationCode", code1)
                        .param("utrNumber", "UTR12345678"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("PENDING"));

        // Reusing same UTR for another registration is rejected with 409 Conflict
        MockMultipartFile validPng2 = new MockMultipartFile("screenshot", "receipt2.png", "image/png", createValidPngBytes());
        mockMvc.perform(multipart("/api/public/registrations/manual-upi")
                        .file(validPng2)
                        .param("registrationCode", code2)
                        .param("utrNumber", "UTR12345678"))
                .andExpect(status().isConflict());

        // Public pay lookup does NOT leak internal screenshot URL
        mockMvc.perform(get("/api/public/registrations/pay/" + code1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.screenshotUploaded").value(true))
                .andExpect(jsonPath("$.paymentScreenshotUrl").doesNotExist());

        Registration reg1 = registrationRepository.findByRegistrationCode(code1).orElseThrow();
        // Unauthenticated screenshot request is rejected with 401
        mockMvc.perform(get("/api/admin/registrations/" + reg1.getId() + "/screenshot"))
                .andExpect(status().isUnauthorized());

        // Admin can access screenshot with nosniff header
        mockMvc.perform(get("/api/admin/registrations/" + reg1.getId() + "/screenshot")
                        .header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().contentType(MediaType.IMAGE_PNG));

        // Webhook without signature is rejected with 401
        mockMvc.perform(post("/api/payments/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"event\":\"payment.captured\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void examConcurrencyIdempotencyAndQuestionOwnershipAreEnforced() throws Exception {
        String aToken = adminToken();
        List<Event> events = eventRepository.findAll();
        Long event1Id = events.get(0).getId();
        Long event2Id = events.get(1).getId();

        // Provision Team Lead for event1 only
        mockMvc.perform(post("/api/admin/team-leads")
                        .header("Authorization", "Bearer " + aToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Lead One\",\"username\":\"lead_conc_1\",\"email\":\"lead_conc_1@test.local\",\"password\":\"LeadConc#123\",\"eventIds\":[" + event1Id + "]}"))
                .andExpect(status().isCreated());
        User tlUser = userRepository.findByUsernameIgnoreCase("lead_conc_1").orElseThrow();
        tlUser.setMustChangePassword(false);
        userRepository.save(tlUser);
        String tlToken = jwtUtil.generateToken(tlUser.getId(), tlUser.getUsername(), "TEAM_LEAD", tlUser.getTokenVersion());

        // Team Lead cannot create bank for unassigned event2
        mockMvc.perform(post("/api/team-lead/question-banks")
                        .header("Authorization", "Bearer " + tlToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":" + event2Id + ",\"title\":\"Unauthorized Bank\"}"))
                .andExpect(status().isForbidden());

        // Create bank + 1 question + approve + create LIVE test
        MvcResult bankRes = mockMvc.perform(post("/api/team-lead/question-banks")
                        .header("Authorization", "Bearer " + tlToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":" + event1Id + ",\"title\":\"Concurrency Bank\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long bankId = objectMapper.readTree(bankRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult qRes = mockMvc.perform(post("/api/team-lead/question-banks/" + bankId + "/questions")
                        .header("Authorization", "Bearer " + tlToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionText\":\"2+3=?\",\"optionA\":\"4\",\"optionB\":\"5\",\"optionC\":\"6\",\"optionD\":\"7\",\"correctOption\":\"B\",\"marks\":2}"))
                .andExpect(status().isCreated())
                .andReturn();
        long questionId = objectMapper.readTree(qRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/team-lead/question-banks/" + bankId + "/submit")
                        .header("Authorization", "Bearer " + tlToken))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/admin/question-banks/" + bankId + "/approve")
                        .header("Authorization", "Bearer " + aToken))
                .andExpect(status().isOk());

        MvcResult testRes = mockMvc.perform(post("/api/admin/tests")
                        .header("Authorization", "Bearer " + aToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":" + event1Id + ",\"questionBankId\":" + bankId + ",\"title\":\"Concurrency Test\",\"testMode\":\"LIVE\",\"durationMinutes\":10,\"passingMarks\":1,\"maxViolations\":3,\"active\":true}"))
                .andExpect(status().isCreated())
                .andReturn();
        long testId = objectMapper.readTree(testRes.getResponse().getContentAsString()).get("id").asLong();

        // Register & approve student
        mockMvc.perform(post("/api/public/registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Conc Student\",\"registerNo\":\"25CONC001\",\"college\":\"BHC\",\"department\":\"MCA\",\"year\":\"II\",\"email\":\"conc1@test.local\",\"phone\":\"9876543219\",\"eventIds\":[" + event1Id + "]}"))
                .andExpect(status().isCreated());
        MvcResult verRes = mockMvc.perform(get("/api/admin/verifications")
                        .param("eventId", String.valueOf(event1Id))
                        .header("Authorization", "Bearer " + aToken))
                .andExpect(status().isOk())
                .andReturn();
        long verId = 0;
        for (JsonNode item : objectMapper.readTree(verRes.getResponse().getContentAsString())) {
            if ("25CONC001".equals(item.get("registerNo").asText())) {
                verId = item.get("id").asLong();
                break;
            }
        }
        assertThat(verId).isGreaterThan(0);

        MvcResult appRes = mockMvc.perform(patch("/api/admin/verifications/" + verId + "/approve")
                        .header("Authorization", "Bearer " + aToken))
                .andExpect(status().isOk())
                .andReturn();
        String studentUsername = objectMapper.readTree(appRes.getResponse().getContentAsString()).get("portalUsername").asText();
        User stUser = userRepository.findByUsernameIgnoreCase(studentUsername).orElseThrow();
        String studentToken = jwtUtil.generateToken(stUser.getId(), stUser.getUsername(), "STUDENT", stUser.getTokenVersion());

        // Concurrent start requests must yield exact same single attempt
        ExecutorService pool = Executors.newFixedThreadPool(4);
        List<Callable<Long>> startCalls = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            startCalls.add(() -> {
                MvcResult res = mockMvc.perform(post("/api/student/tests/" + testId + "/start")
                                .header("Authorization", "Bearer " + studentToken))
                        .andExpect(status().isOk())
                        .andReturn();
                return objectMapper.readTree(res.getResponse().getContentAsString()).get("attemptId").asLong();
            });
        }
        List<Future<Long>> startFutures = pool.invokeAll(startCalls);
        long attemptId = startFutures.get(0).get();
        for (Future<Long> f : startFutures) {
            assertThat(f.get()).isEqualTo(attemptId);
        }
        assertThat(attemptRepository.findByTestIdOrderByStartedAtDesc(testId)).hasSize(1);

        // Saving answer for an invalid/foreign questionId must fail with 400
        mockMvc.perform(put("/api/student/attempts/" + attemptId + "/answer")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionId\":999999,\"selectedOption\":\"B\"}"))
                .andExpect(status().isBadRequest());

        // Concurrent answer saves must all succeed without duplicate insert 500s
        List<Callable<Integer>> saveCalls = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            final String opt = (i % 2 == 0) ? "A" : "B";
            saveCalls.add(() -> mockMvc.perform(put("/api/student/attempts/" + attemptId + "/answer")
                            .header("Authorization", "Bearer " + studentToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"questionId\":" + questionId + ",\"selectedOption\":\"" + opt + "\"}"))
                    .andReturn().getResponse().getStatus());
        }
        for (Future<Integer> f : pool.invokeAll(saveCalls)) {
            assertThat(f.get()).isEqualTo(200);
        }

        // Set final definitive answer to B before concurrent submit
        mockMvc.perform(put("/api/student/attempts/" + attemptId + "/answer")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionId\":" + questionId + ",\"selectedOption\":\"B\"}"))
                .andExpect(status().isOk());

        // Concurrent violation burst must deduplicate rapid simultaneous events
        mockMvc.perform(post("/api/student/attempts/" + attemptId + "/violations")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"violationType\":\"TAB_SWITCH\",\"details\":\"Tab switch\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.violationCount").value(1));
        mockMvc.perform(post("/api/student/attempts/" + attemptId + "/violations")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"violationType\":\"WINDOW_BLUR\",\"details\":\"Blur\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.violationCount").value(1))
                .andExpect(jsonPath("$.deduplicated").value(true));

        // Concurrent final submissions must be idempotent and create exact 1 Result
        List<Callable<Integer>> submitCalls = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            submitCalls.add(() -> mockMvc.perform(post("/api/student/attempts/" + attemptId + "/submit")
                            .header("Authorization", "Bearer " + studentToken))
                    .andReturn().getResponse().getStatus());
        }
        for (Future<Integer> f : pool.invokeAll(submitCalls)) {
            assertThat(f.get()).isEqualTo(200);
        }
        pool.shutdown();

        assertThat(resultRepository.findByTestIdOrderByScoreDescCreatedAtAsc(testId)).hasSize(1);
        assertThat(resultRepository.findByAttemptId(attemptId).orElseThrow().getScore()).isEqualTo(2);

        // Unpublished LIVE result must hide score on submit
        MvcResult idempSubmit = mockMvc.perform(post("/api/student/attempts/" + attemptId + "/submit")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultsPublished").value(false))
                .andExpect(jsonPath("$.score").value(0))
                .andReturn();
        assertThat(idempSubmit.getResponse().getStatus()).isEqualTo(200);

        // Health endpoint works
        mockMvc.perform(get("/api/public/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
