package com.bhc.bootfeet;

import com.bhc.bootfeet.entity.Event;
import com.bhc.bootfeet.entity.User;
import com.bhc.bootfeet.repository.EventRepository;
import com.bhc.bootfeet.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FullSystemWorkflowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Value("${app.admin.default-password}")
    private String adminPassword;

    private String loginAndGetToken(String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void fullWorkflowFromTeamLeadIsolationToProctoredExam() throws Exception {
        String adminToken = loginAndGetToken("admin", adminPassword);
        List<Event> events = eventRepository.findAll();
        assertThat(events.size()).isGreaterThanOrEqualTo(8);
        Long event1Id = events.get(0).getId();
        Long event2Id = events.get(1).getId();

        // 1. Admin creates Team Lead assigned ONLY to event1Id
        mockMvc.perform(post("/api/admin/team-leads")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Dr. KMA\",\"username\":\"dr_kma\",\"email\":\"kma@bhc.edu.in\",\"password\":\"LeadPass@123\",\"eventIds\":[" + event1Id + "]}"))
                .andExpect(status().isCreated());

        String tlTempToken = loginAndGetToken("dr_kma", "LeadPass@123");
        // Team Lead must change temporary password before accessing resources
        MvcResult tlPwdChange = mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", "Bearer " + tlTempToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"LeadPass@123\",\"newPassword\":\"LeadPass@456!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String tlToken = objectMapper.readTree(tlPwdChange.getResponse().getContentAsString()).get("token").asText();

        // 2. Team Lead event isolation: event2Id must be forbidden
        mockMvc.perform(get("/api/team-lead/verifications")
                        .param("eventId", String.valueOf(event2Id))
                        .header("Authorization", "Bearer " + tlToken))
                .andExpect(status().isForbidden());

        // 3. Team Lead creates Question Bank, imports CSV (dryRun + real), submits to Admin
        MvcResult bankRes = mockMvc.perform(post("/api/team-lead/question-banks")
                        .header("Authorization", "Bearer " + tlToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":" + event1Id + ",\"title\":\"Debugging Round 1\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long bankId = objectMapper.readTree(bankRes.getResponse().getContentAsString()).get("id").asLong();

        String csv = "question,optionA,optionB,optionC,optionD,correctOption,marks\n"
                + "What is 2+2?,3,4,5,6,B,2\n"
                + "What is 2+2?,3,4,5,6,B,2\n"
                + "Invalid row,,,,Z,1\n";
        MockMultipartFile csvFile = new MockMultipartFile("file", "questions.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/team-lead/question-banks/" + bankId + "/import")
                        .file(csvFile)
                        .param("dryRun", "false")
                        .header("Authorization", "Bearer " + tlToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validRows").value(1))
                .andExpect(jsonPath("$.importedRows").value(1))
                .andExpect(jsonPath("$.errors.length()").value(2));

        mockMvc.perform(post("/api/team-lead/question-banks/" + bankId + "/submit")
                        .header("Authorization", "Bearer " + tlToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED_TO_ADMIN"));

        // 4. Admin approves bank and creates LIVE test (maxViolations = 2)
        mockMvc.perform(patch("/api/admin/question-banks/" + bankId + "/approve")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remarks\":\"Looks good\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        MvcResult testRes = mockMvc.perform(post("/api/admin/tests")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":" + event1Id + ",\"questionBankId\":" + bankId + ",\"title\":\"Debugging Live\",\"testMode\":\"LIVE\",\"durationMinutes\":15,\"passingMarks\":1,\"maxViolations\":2,\"active\":false}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("READY"))
                .andReturn();
        long testId = objectMapper.readTree(testRes.getResponse().getContentAsString()).get("id").asLong();

        // Team Lead cannot start LIVE examination
        mockMvc.perform(post("/api/admin/tests/" + testId + "/start")
                        .header("Authorization", "Bearer " + tlToken))
                .andExpect(status().isForbidden());

        // 5. Student registers, Team Lead forwards, Admin approves -> provisions Student Portal credentials without leaking tempPassword
        mockMvc.perform(post("/api/public/registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test Student\",\"registerNo\":\"25MCA999\",\"college\":\"BHC\",\"department\":\"MCA\",\"year\":\"II MCA\",\"email\":\"student999@bhc.edu.in\",\"phone\":\"9876543210\",\"eventIds\":[" + event1Id + "]}"))
                .andExpect(status().isCreated());

        MvcResult verList = mockMvc.perform(get("/api/team-lead/verifications")
                        .header("Authorization", "Bearer " + tlToken))
                .andExpect(status().isOk())
                .andReturn();
        long verId = objectMapper.readTree(verList.getResponse().getContentAsString()).get(0).get("id").asLong();

        mockMvc.perform(patch("/api/team-lead/verifications/" + verId + "/forward")
                        .header("Authorization", "Bearer " + tlToken))
                .andExpect(status().isOk());

        MvcResult approveRes = mockMvc.perform(patch("/api/admin/verifications/" + verId + "/approve")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode approveJson = objectMapper.readTree(approveRes.getResponse().getContentAsString());
        assertThat(approveJson.has("tempPassword")).isFalse();
        String studentUsername = approveJson.get("portalUsername").asText();

        // Simulate reading emailed OTP in test environment, then test single-use OTP & logout revocation
        String firstOtp = "OtpFirst#2027";
        User studentUser = userRepository.findByUsernameIgnoreCase(studentUsername).orElseThrow();
        studentUser.setPasswordHash(passwordEncoder.encode(firstOtp));
        studentUser.setOtpConsumed(false);
        userRepository.save(studentUser);

        String studentToken = loginAndGetToken(studentUsername, firstOtp);
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + studentUsername + "\",\"password\":\"" + firstOtp + "\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());

        // Old token must be rejected after logout
        mockMvc.perform(get("/api/student/dashboard")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isUnauthorized());

        // Simulate student signing in with the newly issued OTP
        String secondOtp = "OtpSecond#2027";
        studentUser = userRepository.findByUsernameIgnoreCase(studentUsername).orElseThrow();
        studentUser.setPasswordHash(passwordEncoder.encode(secondOtp));
        studentUser.setOtpConsumed(false);
        userRepository.save(studentUser);
        String activeStudentToken = loginAndGetToken(studentUsername, secondOtp);

        // Student cannot start examination before Admin starts it
        mockMvc.perform(post("/api/student/tests/" + testId + "/start")
                        .header("Authorization", "Bearer " + activeStudentToken))
                .andExpect(status().isForbidden());

        // Admin schedules and starts examination -> LIVE
        mockMvc.perform(patch("/api/admin/tests/" + testId + "/schedule")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"examDate\":\"2027-01-20\",\"scheduledStartAt\":\"2027-01-20T10:00:00\",\"durationMinutes\":15}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SCHEDULED"));

        mockMvc.perform(post("/api/admin/tests/" + testId + "/start")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LIVE"));

        MvcResult startRes = mockMvc.perform(post("/api/student/tests/" + testId + "/start")
                        .header("Authorization", "Bearer " + activeStudentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[0].correctOption").doesNotExist())
                .andReturn();
        JsonNode startJson = objectMapper.readTree(startRes.getResponse().getContentAsString());
        long attemptId = startJson.get("attemptId").asLong();
        long questionId = startJson.get("questions").get(0).get("id").asLong();

        // Admin pauses -> answer save returns 423 Locked -> Admin resumes -> answer save succeeds
        mockMvc.perform(post("/api/admin/tests/" + testId + "/pause")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAUSED"));

        mockMvc.perform(put("/api/student/attempts/" + attemptId + "/answer")
                        .header("Authorization", "Bearer " + activeStudentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionId\":" + questionId + ",\"selectedOption\":\"B\"}"))
                .andExpect(status().isLocked());

        mockMvc.perform(post("/api/admin/tests/" + testId + "/resume")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LIVE"));

        mockMvc.perform(put("/api/student/attempts/" + attemptId + "/answer")
                        .header("Authorization", "Bearer " + activeStudentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionId\":" + questionId + ",\"selectedOption\":\"B\"}"))
                .andExpect(status().isOk());

        // Live Monitor reports eligible, joined, attending
        mockMvc.perform(get("/api/admin/tests/" + testId + "/live-monitor")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEligible").value(1))
                .andExpect(jsonPath("$.joinedCount").value(1))
                .andExpect(jsonPath("$.inProgressCount").value(1));

        // Admin ends exam (auto-submits active attempt); student cannot view unpublished LIVE result yet
        mockMvc.perform(post("/api/admin/tests/" + testId + "/end")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mockMvc.perform(get("/api/student/results")
                        .header("Authorization", "Bearer " + activeStudentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Admin publishes results -> Student can now view score
        mockMvc.perform(post("/api/admin/tests/" + testId + "/publish-results")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultsPublished").value(true));

        mockMvc.perform(get("/api/student/results")
                        .header("Authorization", "Bearer " + activeStudentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].score").value(2));

        // 7. Admin analytics endpoint works
        mockMvc.perform(get("/api/admin/analytics")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalResults").value(1));
    }
}
