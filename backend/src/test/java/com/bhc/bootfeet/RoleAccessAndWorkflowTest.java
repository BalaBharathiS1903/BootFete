package com.bhc.bootfeet;

import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.mail.BodyPart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "server.address=127.0.0.1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RoleAccessAndWorkflowTest {

    @Autowired private com.bhc.bootfeet.repository.AttemptRepository attempts;

    @Autowired private AuditLogRepository importAudit;

    @Test
    void venueUpdatesRejectOtherNamesIgnoringCase() throws Exception {
        var venues = scheduleService.listVenues();
        assertTrue(venues.size() >= 2);
        var first = venues.get(0);
        var duplicate = venues.get(1).name().toUpperCase(java.util.Locale.ROOT);
        mockMvc.perform(put("/api/admin/venues/" + first.id())
                        .header("Authorization", "Bearer " + loginAndGetToken("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", " " + duplicate + " "))))
                .andExpect(status().isConflict());
    }

    @Test
    void supersededConfirmationIsDiscardedBeforeDispatch() {
        var repository = mock(RegistrationRepository.class);
        var mail = new com.bhc.bootfeet.service.EmailService(null, javaMailSender, repository, null, null);
        org.springframework.test.util.ReflectionTestUtils.setField(mail, "fromEmail", "test@example.org");
        org.springframework.test.util.ReflectionTestUtils.setField(mail, "mailPassword", "mock");
        var timestamp = java.time.LocalDateTime.now();
        var recipient = new com.bhc.bootfeet.service.EmailService.CredentialRecipient(
                "recipient@example.org", "Test", "A1", "test");
        var payload = new com.bhc.bootfeet.service.EmailService.ConfirmationMailRequest(
                42L, timestamp, "CODE", "Test", "SOLO", null, null, null, 150,
                java.util.List.of(), java.util.List.of(recipient));
        mail.sendConfirmationEmails(payload);
        verify(repository).existsByIdAndStatusAndConfirmedAt(42L, RegistrationStatus.CONFIRMED, timestamp);
        verify(javaMailSender, never()).send(any(MimeMessage.class));
        verify(repository, never()).markConfirmationSent(any(), any());
    }

    @Autowired private org.springframework.cache.CacheManager cacheManager;
    @Autowired private com.bhc.bootfeet.service.EventScheduleService scheduleService;

    @Test
    void publicCachesRoundTripTypedLists() {
        assertCached(com.bhc.bootfeet.config.CacheConfig.CACHE_PUBLIC_EVENTS, scheduleService.listPublicOpenEvents());
        assertCached(com.bhc.bootfeet.config.CacheConfig.CACHE_PUBLIC_SCHEDULE, scheduleService.getPublicSchedule());
        assertCached(com.bhc.bootfeet.config.CacheConfig.CACHE_VENUES, scheduleService.listVenues());
    }

    private void assertCached(String name, java.util.List<?> expected) {
        var cache = cacheManager.getCache(name);
        assertNotNull(cache);
        var entry = cache.get(org.springframework.cache.interceptor.SimpleKey.EMPTY);
        assertNotNull(entry, name);
        assertEquals(expected, entry.get(), name);
    }

    @MockBean
    private JavaMailSender javaMailSender;

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private EventRepository eventRepository;
    @Autowired private StudentRepository studentRepository;

    private static final AtomicInteger SEQ = new AtomicInteger(500);

    private final java.util.concurrent.BlockingQueue<MimeMessage> inbox=new java.util.concurrent.LinkedBlockingQueue<>();

    private MimeMessage received(String subject) throws Exception {
        for (int i=0;i<50;i++) {
            var message=inbox.poll(5,java.util.concurrent.TimeUnit.SECONDS);
            assertNotNull(message,"Missing test email for "+subject);
            if (message.getSubject().contains(subject)) return message;
        }
        throw new AssertionError("Expected email for "+subject);
    }

    @BeforeEach
    void setupMail() {
        org.mockito.Mockito.doAnswer(inv -> {
            inbox.add(inv.getArgument(0));
            return null;
        }).when(javaMailSender).send(any(MimeMessage.class));
        when(javaMailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage((Session) null));
    }

    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    private String requestOtp(String username) throws Exception {
        jdbc.update("update users set otp_requested=null where username=?", username);
        clearInvocations(javaMailSender);
        mockMvc.perform(post("/api/auth/otp").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(Map.of("username",username)))).andExpect(status().isOk());
        var match = java.util.regex.Pattern.compile("Your OTP: ([0-9]{6})").matcher(extractHtmlBody(received("BOOTFETE 2027 login code")));
        assertTrue(match.find());
        clearInvocations(javaMailSender);
        return match.group(1);
    }

    private String loginAndGetToken(String username) throws Exception {
        String code = requestOtp(username);
        var res = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(Map.of("username", username, "otp", code))))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void headInviteRetriesTransientFailureAndRespectsCooldown() throws Exception {
        var event=eventRepository.findByTitleIgnoreCase("Quiz").orElseThrow();
        String url="/api/admin/head-access/"+event.getId();
        String admin="Bearer "+loginAndGetToken("admin");
        jdbc.update("update users set otp_requested=null where username='lead_quiz'");
        org.mockito.Mockito.doThrow(new org.springframework.mail.MailSendException("Simulated interruption"))
                .doNothing().when(javaMailSender).send(any(MimeMessage.class));
        mockMvc.perform(post(url).header("Authorization",admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.delivery").value("Sending"));
        var capture=ArgumentCaptor.forClass(MimeMessage.class);
        verify(javaMailSender,timeout(5000).times(2)).send(capture.capture());
        var body=extractHtmlBody(capture.getValue());
        assertTrue(body.contains("Quiz - QUBIX") && body.contains("lead_quiz") && body.contains("5 minutes")
                && body.contains("Expires at") && body.contains("/login") && body.contains("No password"));
        var match=java.util.regex.Pattern.compile("Your OTP: ([0-9]{6})").matcher(body);
        assertTrue(match.find());
        mockMvc.perform(post(url).header("Authorization",admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.delivery").value("Wait 30 seconds"));
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(Map.of("username","lead_quiz","otp",match.group(1)))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("EVENT_HEAD"));
    }

    @Test
    void exhaustedMailRetriesAlertAdminWithoutForwardingCode() throws Exception {
        jdbc.update("update users set otp_requested=null where username='lead_webdesign'");
        var interruption = new org.springframework.mail.MailSendException("Simulated outage");
        org.mockito.Mockito.doThrow(interruption).doThrow(interruption).doAnswer(inv -> {
            inbox.add(inv.getArgument(0));
            return null;
        }).when(javaMailSender).send(any(MimeMessage.class));
        mockMvc.perform(post("/api/auth/otp").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(Map.of("username","lead_webdesign")))).andExpect(status().isOk());
        var alert=received("Email delivery failed");
        assertEquals("admin@bhc.edu.in",alert.getAllRecipients()[0].toString());
        assertFalse(extractHtmlBody(alert).contains("Your OTP"));
    }

    @Test
    void rateLimitSharedAcrossAddressesAndLoginAliases() throws Exception {
        for (int i = 0; i < 31; i++) {
            int index = i;
            mockMvc.perform(post(i % 2 == 0 ? "/api/auth/send-otp" : "/auth/send-otp")
                    .header("X-Real-IP", "198.51.100." + index)
                    .with(r -> { r.setRemoteAddr("192.0.2.10"); return r; })
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsBytes(Map.of("email", "unknown"+index+"@example.org"))))
                    .andExpect(status().is(i < 30 ? 200 : 429));
        }
        // Other tests can still be completing async deliveries on the shared mail mock.
        var sent = org.mockito.ArgumentCaptor.forClass(MimeMessage.class);
        verify(javaMailSender, org.mockito.Mockito.atLeast(0)).send(sent.capture());
        for (MimeMessage message : sent.getAllValues()) {
            for (var address : message.getAllRecipients()) {
                assertFalse(address.toString().matches("unknown[0-9]+@example[.]org"));
            }
        }
    }

    @Test
    void otpThrottleExpiryAttemptsAndReplay() throws Exception {
        String code = requestOtp("admin");
        String wrong = code.equals("000000") ? "111111" : "000000";
        for (String id : java.util.List.of("admin","admin@bhc.edu.in","unknown@example.org")) {
            mockMvc.perform(post("/api/auth/otp").contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsBytes(Map.of("username",id))))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.message",containsString("If your account")));
        }
        verify(javaMailSender,never()).send(any(MimeMessage.class));
        for (int i=0;i<4;i++) verifyCode(wrong,401);
        verifyCode(wrong,429);
        verifyCode(code,429);
        jdbc.update("update users set otp_requested=null where username='admin'");
        mockMvc.perform(post("/api/auth/send-otp").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@bhc.edu.in\"}")).andExpect(status().isOk());
        verify(javaMailSender,never()).send(any(MimeMessage.class));
        jdbc.update("update users set otp_locked_until=? where username='admin'",java.time.LocalDateTime.now().minusSeconds(1));
        code=requestOtp("admin");
        jdbc.update("update users set otp_expires=? where username='admin'",java.time.LocalDateTime.now().minusMinutes(1));
        verifyCode(code,410);
        code=requestOtp("admin");
        verifyCode(code,200);
        verifyCode(code,401);
    }

    private void verifyCode(String code,int expected) throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(Map.of("username","admin","otp",code))))
                .andExpect(status().is(expected));
    }

    @Test
    void pendingEmailAccessIsScopedAndAudited() throws Exception {
        var ev=eventRepository.findByTitleIgnoreCase("Debugging").orElseThrow();
        String number=roll(),email=number.toLowerCase()+"@example.org";
        var request=Map.of("name","Pending Student","email",email,"registerNo",number,
                "year","I MCA","department","MCA","eventIds",java.util.List.of(ev.getId()),"phone","9000000000");
        var response=mockMvc.perform(post("/api/public/registrations").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(request))).andExpect(status().isCreated()).andReturn();
        long id=objectMapper.readTree(response.getResponse().getContentAsString()).get("registrations").get(0).get("id").asLong();
        String url="/api/auth/records/entries/"+id;
        var notification=received("New registrations");
        assertEquals("admin@bhc.edu.in",notification.getAllRecipients()[0].toString());
        assertTrue(extractHtmlBody(notification).contains("Debugging"));
        String student="Bearer "+loginAndGetToken(email);
        String other="Bearer "+loginAndGetToken("lead_quiz");
        mockMvc.perform(put(url).header("Authorization",other).contentType(MediaType.APPLICATION_JSON)
                .content("{\"notes\":\"wrong event\"}")).andExpect(status().isForbidden());
        mockMvc.perform(delete(url).header("Authorization",other)).andExpect(status().isForbidden());
        mockMvc.perform(put(url).header("Authorization",student).contentType(MediaType.APPLICATION_JSON)
                .content("{\"notes\":\"Check in early\"}")).andExpect(status().isOk());
        mockMvc.perform(get("/api/student/dashboard").header("Authorization",student))
                .andExpect(status().isOk()).andExpect(jsonPath("$.pending[0].notes").value("Check in early"));
        mockMvc.perform(delete(url).header("Authorization",student)).andExpect(status().isOk());
        mockMvc.perform(delete(url).header("Authorization",student)).andExpect(status().isForbidden());
        assertEquals(2,jdbc.queryForObject("select count(*) from audit_logs where entity_type='REGISTRATION' and entity_id=? and action in ('REGISTRATION_EDITED','REGISTRATION_DELETED')",
                Integer.class,Long.toString(id)));
    }

    private String roll() {
        return "27WK" + SEQ.incrementAndGet();
    }

    @Test
    void fullWorkflowHeadIsolationCredentialEmailTeamPageAndAntiCheatTest() throws Exception {
        Event debugging = eventRepository.findByTitleIgnoreCase("Debugging").orElseThrow();
        Event quiz = eventRepository.findByTitleIgnoreCase("Quiz").orElseThrow();

        String adminToken = loginAndGetToken("admin");
        String leadDebugToken = loginAndGetToken("lead_debugging");
        String leadQuizToken = loginAndGetToken("lead_quiz");
        String webToken=loginAndGetToken("lead_webdesign");

        // 1. Public registration for Team Quiz (no login)
        String leaderRoll = roll();
        String memberRoll = roll();
        Map<String, Object> quizReq = Map.of(
                "name", "Surya Nair",
                "registerNo", leaderRoll,
                "college", "Bishop Heber College",
                "department", "MCA",
                "year", "I MCA",
                "email", leaderRoll.toLowerCase() + "@bhc.edu.in",
                "phone", "9876500001",
                "eventIds", new Long[]{quiz.getId()},
                "teamName", "Logic Hawks",
                "members", new Object[]{
                        Map.of(
                                "name", "Divya",
                                "registerNo", memberRoll,
                                "college", "Bishop Heber College",
                                "department", "MCA",
                                "year", "I MCA",
                                "email", memberRoll.toLowerCase() + "@bhc.edu.in",
                                "phone", "9876500002"
                        )
                }
        );

        MvcResult regRes = mockMvc.perform(post("/api/public/registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(quizReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.teamAccessToken", notNullValue()))
                .andExpect(jsonPath("$.registrations[0].status", is("PENDING")))
                .andReturn();

        JsonNode regJson = objectMapper.readTree(regRes.getResponse().getContentAsString());
        long quizRegId = regJson.get("registrations").get(0).get("id").asLong();
        String teamAccessToken = regJson.get("teamAccessToken").asText();
        mockMvc.perform(post("/api/public/registrations/history").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("registerNo", memberRoll,
                        "email", memberRoll.toLowerCase() + "@bhc.edu.in"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].studentName").value("Divya"))
                .andExpect(jsonPath("$[0].registerNo").value(memberRoll))
                .andExpect(jsonPath("$[0].teamAccessToken").doesNotExist());
        mockMvc.perform(get("/api/admin/registrations").param("view","teams")
                .header("Authorization","Bearer " + leadQuizToken)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/registrations").param("view","teams")
                .header("Authorization","Bearer " + adminToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].teamName", org.hamcrest.Matchers.hasItem("Logic Hawks")))
                .andExpect(jsonPath("$[*].teamAccessToken").doesNotExist());
        mockMvc.perform(get("/api/admin/registrations").param("query",memberRoll)
                .header("Authorization","Bearer " + adminToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(quizRegId))
                .andExpect(jsonPath("$[0].teamAccessToken").doesNotExist());
        mockMvc.perform(get("/api/admin/dashboard").header("Authorization","Bearer " + adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalTeams").isNumber())
                .andExpect(jsonPath("$.totalParticipants").isNumber())
                .andExpect(jsonPath("$.attendanceCompleted").isNumber())
                .andExpect(jsonPath("$.recentRegistrations[0].leaderName").value("Surya Nair"));

        mockMvc.perform(get("/api/admin/registrations/export").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andExpect(header().exists("Content-Disposition"));
        mockMvc.perform(get("/api/event-lead/registrations/export").header("Authorization", "Bearer " + leadDebugToken))
                .andExpect(status().isOk()).andExpect(header().exists("Content-Disposition"));

        // 2. Public Unique Team Lead Page works without auth
        mockMvc.perform(get("/api/public/teams/" + teamAccessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teamName", is("Logic Hawks")))
                .andExpect(jsonPath("$.members", hasSize(2)));

        var otherTeam = new java.util.HashMap<>(quizReq);
        String newRoll = roll();
        otherTeam.put("registerNo",newRoll);
        otherTeam.put("email",newRoll+"@example.org");
        String partner = roll();
        otherTeam.put("members",java.util.List.of(Map.of("name","Other","registerNo",partner,"email",partner+"@example.org",
                "college","College","department","MCA","year","II","phone","9000000000")));
        String receipt=mockMvc.perform(post("/api/public/registrations").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(otherTeam))).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        // Two persisted entries must occupy separate, stable pages even with equal timestamps.
        var pageIds = new java.util.HashSet<Long>();
        for (int index = 0; index < 2; index++) {
            String json = mockMvc.perform(get("/api/admin/registrations").param("size", "1")
                    .param("page", String.valueOf(index)).header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            JsonNode rows = objectMapper.readTree(json);
            assertEquals(1, rows.size());
            assertTrue(pageIds.add(rows.get(0).get("id").asLong()));
        }
        String teamPath="/api/public/teams/"+objectMapper.readTree(receipt).get("teamAccessToken").asText();
        String page=mockMvc.perform(get(teamPath)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String archivePath="/api/auth/records/teams/"+objectMapper.readTree(page).get("teamId").asLong();
        mockMvc.perform(delete(archivePath).header("Authorization","Bearer "+leadDebugToken)).andExpect(status().isForbidden());
        mockMvc.perform(delete(archivePath).header("Authorization","Bearer "+adminToken)).andExpect(status().isOk());
        mockMvc.perform(get(teamPath)).andExpect(status().isNotFound());

        // 3. Another Event Lead (lead_debugging) CANNOT send or cancel Quiz registration -> 403
        mockMvc.perform(patch("/api/event-lead/registrations/" + quizRegId + "/approve")
                        .header("Authorization", "Bearer " + leadDebugToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Unauthorized approval\"}"))
                .andExpect(status().isForbidden());


        mockMvc.perform(get("/api/public/teams/" + teamAccessToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.messages", empty()))
                .andExpect(jsonPath("$.registrations[0].notes").doesNotExist())
                .andExpect(jsonPath("$.registrations[0].teamMembers").doesNotExist());

        // Cross-event requests must fail for both review actions.
        mockMvc.perform(patch("/api/event-lead/registrations/" + quizRegId + "/approve")
                        .header("Authorization", "Bearer " + webToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"notes\":\"Cross-event attack\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/event-lead/registrations/" + quizRegId + "/reject")
                        .header("Authorization", "Bearer " + webToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Cross-event reject\"}"))
                .andExpect(status().isForbidden());

        // Manual entry followed by direct approval and account provisioning.
        String soloRoll = roll();
        Map<String, Object> manualReq = Map.of(
                "name", "Sathish",
                "registerNo", soloRoll,
                "college", "Bishop Heber College",
                "department", "MCA",
                "year", "II MCA",
                "email", soloRoll.toLowerCase() + "@bhc.edu.in",
                "phone", "9876511111",
                "eventIds", new Long[]{debugging.getId()}
        );

        MvcResult manualRes = mockMvc.perform(post("/api/event-lead/registrations/manual")
                        .header("Authorization", "Bearer " + leadDebugToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(manualReq)))
                .andExpect(status().isCreated())
                .andReturn();
        long debugRegId = objectMapper.readTree(manualRes.getResponse().getContentAsString())
                .get("registrations").get(0).get("id").asLong();

        mockMvc.perform(get("/api/event-lead/registrations").header("Authorization","Bearer "+leadQuizToken))
                .andExpect(status().isOk()).andExpect(content().string(not(containsString(soloRoll))));
        // The subsequent individual approval also checks that the first item was rolled back.
        String batchUrl = "/api/event-lead/registrations/bulk-confirm";
        mockMvc.perform(post(batchUrl).header("Authorization", "Bearer " + leadDebugToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(Map.of("ids", java.util.List.of(debugRegId, Long.MAX_VALUE)))))
                .andExpect(status().isNotFound());
        mockMvc.perform(post(batchUrl).header("Authorization", "Bearer " + webToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(Map.of("ids", java.util.List.of(debugRegId)))))
                .andExpect(status().isForbidden());

        clearInvocations(javaMailSender);
        MvcResult approveRes = mockMvc.perform(patch("/api/event-lead/registrations/" + debugRegId + "/approve")
                .header("Authorization","Bearer " + leadDebugToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.registration.status", is("CONFIRMED")))
                .andExpect(jsonPath("$.portalUsernames[0]", org.hamcrest.Matchers.startsWith("sathish_2027")))
                .andExpect(jsonPath("$.emailQueued", is(true)))
                .andReturn();

        String studentUsername = objectMapper.readTree(approveRes.getResponse().getContentAsString())
                .get("portalUsernames").get(0).asText();

        // Capture dispatched confirmation email and verify event/round/venue and sign-in instructions
        String mailHtml = extractHtmlBody(received("Confirmed · Debugging"));
        assertTrue(mailHtml.contains("Debugging - BUGQUEST"));
        assertTrue(mailHtml.contains("Prelims &amp; Mains"));
        assertTrue(mailHtml.contains("10:30–11:45"));
        assertTrue(mailHtml.contains("Lab"));
        assertTrue(mailHtml.contains(studentUsername));
        assertTrue(mailHtml.contains("#EDF2F8"));
        assertTrue(mailHtml.contains("#363D4E"));

        assertTrue(mailHtml.contains("OTP"));
        assertTrue(mailHtml.contains("₹150"));

        // Event Lead marks Confirmed student as Finalist qualified & Checked In (and cross-event check-in blocked 403)
        mockMvc.perform(patch("/api/event-lead/registrations/" + debugRegId + "/qualify")
                        .header("Authorization", "Bearer " + leadDebugToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"qualified\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.qualified", is(true)));

        mockMvc.perform(patch("/api/event-lead/registrations/" + debugRegId + "/check-in")
                        .header("Authorization", "Bearer " + leadDebugToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"checkedIn\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkedIn", is(true)));

        mockMvc.perform(patch("/api/event-lead/registrations/" + debugRegId + "/check-in")
                        .header("Authorization", "Bearer " + leadDebugToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"checkedIn\":true}"))
                .andExpect(status().isConflict());

        mockMvc.perform(patch("/api/event-lead/registrations/" + debugRegId + "/check-in")
                        .header("Authorization", "Bearer " + leadQuizToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"checkedIn\":true}"))
                .andExpect(status().isForbidden());

        // Public Event Detail Endpoint
        mockMvc.perform(get("/api/public/events/" + debugging.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title", is("Debugging - BUGQUEST")))
                .andExpect(jsonPath("$.price").value(150))
                .andExpect(jsonPath("$.staffCoordinatorName").value("K. Mohamed Amanullah"));

        // Only the assigned event head can contact this student.
        mockMvc.perform(post("/api/messages")
                        .header("Authorization", "Bearer " + leadDebugToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "eventId", debugging.getId(),
                                "registrationId", debugRegId,
                                "recipientScope", "STUDENT",
                                "subject", "Lab Ready",
                                "body", "Lab systems booted.",
                                "sendEmail", false))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/messages")
                        .header("Authorization", "Bearer " + webToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "eventId", debugging.getId(),
                                "recipientScope", "STUDENT",
                                "body", "Forbidden cross-event message",
                                "sendEmail", false))))
                .andExpect(status().isForbidden());

        // Admin checks venue double-booking warnings (Lab shared by simultaneous events)
        mockMvc.perform(get("/api/admin/events/venue-warnings")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))));

        // Google Form Webhook -> clashing row goes into registration_conflicts!
        mockMvc.perform(post("/api/integrations/google-form")
                        .header("X-FORM-SECRET", "test-google-form-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Sathish",
                                "registerNo", soloRoll,
                                "department", "MCA",
                                "year", "II MCA",
                                "email", soloRoll.toLowerCase() + "@bhc.edu.in",
                                "phone", "9876511111",
                                "eventTitles", new String[]{"Web Design"}))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.conflictCount", is(1)));

        mockMvc.perform(get("/api/admin/conflicts")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.registerNo=='" + soloRoll + "')]", hasSize(greaterThanOrEqualTo(1))));

        String leadBanks = "/api/event-lead/question-banks";
        String leadAuth = "Bearer " + leadDebugToken;
        var draft = mockMvc.perform(post(leadBanks).header("Authorization", leadAuth)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(Map.of("eventId", debugging.getId(), "title", "Pending review"))))
                .andExpect(status().isCreated()).andReturn();
        String review = leadBanks + "/" + objectMapper.readTree(draft.getResponse().getContentAsString()).get("id").asLong();
        byte[] question = objectMapper.writeValueAsBytes(Map.of("questionText", "Explain this answer.",
                "questionType", "TEXT", "marks", 1));
        mockMvc.perform(post(review + "/questions").header("Authorization", leadAuth)
                .contentType(MediaType.APPLICATION_JSON).content(question)).andExpect(status().isCreated());
        mockMvc.perform(post(review + "/submit").header("Authorization", leadAuth)).andExpect(status().isOk());
        mockMvc.perform(post(review + "/questions").header("Authorization", leadAuth)
                .contentType(MediaType.APPLICATION_JSON).content(question)).andExpect(status().isConflict());

        // Admin Rule Override Audit Log
        MvcResult bankRes = mockMvc.perform(post("/api/admin/question-banks")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "eventId", debugging.getId(),
                                "title", "Debug Finals Bank",
                                "description", "Online round"))))
                .andExpect(status().isCreated())
                .andReturn();
        long bankId = objectMapper.readTree(bankRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/admin/question-banks/" + bankId + "/questions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "questionText", "Which HTTP status means Forbidden?",
                                "questionType", "MCQ",
                                "optionA", "401",
                                "optionB", "403",
                                "optionC", "404",
                                "optionD", "500",
                                "correctOption", "B",
                                "marks", 2))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/admin/question-banks/" + bankId + "/questions")
                        .header("Authorization", "Bearer " + adminToken).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("questionText", "Explain your reasoning.",
                                "questionType", "TEXT", "marks", 3)))).andExpect(status().isCreated());

        mockMvc.perform(patch("/api/admin/question-banks/" + bankId + "/approve")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remarks\":\"Approved\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/event-lead/question-banks/" + bankId + "/submit")
                        .header("Authorization", "Bearer " + leadDebugToken)).andExpect(status().isConflict());
        mockMvc.perform(get("/api/admin/registrations").param("query", soloRoll)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id", is((int) debugRegId)));

        String adminAuth = "Bearer " + adminToken;
        var future = new java.util.HashMap<String,Object>(Map.of(
                "eventId", debugging.getId(), "questionBankId", bankId, "title", "Future exam",
                "active", true, "scheduledStartAt", "2099-01-20T10:30:00", "testMode", "LIVE"));
        for (String key : java.util.List.of("maxViolations", "passingMarks")) {
            future.put(key, 999);
            mockMvc.perform(post("/api/admin/tests").header("Authorization", adminAuth)
                    .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(future)))
                    .andExpect(status().isBadRequest());
            future.remove(key);
        }
        var scheduled = mockMvc.perform(post("/api/admin/tests").header("Authorization", adminAuth)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(future)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.active").value(false)).andExpect(jsonPath("$.actualStartAt").doesNotExist())
                .andReturn();
        long futureId = objectMapper.readTree(scheduled.getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(post("/api/admin/tests/" + futureId + "/start").header("Authorization", adminAuth))
                .andExpect(status().isConflict());
        String scheduleUrl = "/api/admin/tests/" + futureId + "/schedule";
        mockMvc.perform(patch(scheduleUrl).header("Authorization", adminAuth).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(Map.of("examDate","2099-02-01","scheduledStartAt","2099-02-02T10:30:00"))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch(scheduleUrl).header("Authorization", adminAuth).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(Map.of("examDate","2099-02-01","scheduledStartAt","2099-02-01T10:30:00"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.examDate").value("2099-02-01"))
                .andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(post("/api/admin/tests/" + futureId + "/cancel").header("Authorization", adminAuth))
                .andExpect(status().isOk());

        MvcResult testRes = mockMvc.perform(post("/api/admin/tests")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "eventId", debugging.getId(),
                                "questionBankId", bankId,
                                "title", "Debugging Live Prelims",
                                "testMode", "LIVE",
                                "durationMinutes", 15,
                                "maxViolations", 3,
                                "proctoringEnabled", true))))
                .andExpect(status().isCreated())
                .andReturn();
        long testId = objectMapper.readTree(testRes.getResponse().getContentAsString()).get("id").asLong();

        assertEquals("READY", objectMapper.readTree(testRes.getResponse().getContentAsString()).get("status").asText());
        mockMvc.perform(post("/api/admin/tests/" + testId + "/publish-results").header("Authorization", adminAuth))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/admin/tests/" + testId + "/start")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        String studentToken = loginAndGetToken(studentUsername);
        mockMvc.perform(get("/api/student/events/" + debugging.getId() + "/standings")
                .header("Authorization", "Bearer " + studentToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.entries").isEmpty()).andExpect(jsonPath("$.winners").isEmpty());
        mockMvc.perform(get("/api/student/events/" + quiz.getId() + "/standings")
                .header("Authorization", "Bearer " + studentToken)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/event-lead/events/" + debugging.getId() + "/standings")
                .header("Authorization", "Bearer " + leadQuizToken)).andExpect(status().isForbidden());


        MvcResult attemptRes = mockMvc.perform(post("/api/student/tests/" + testId + "/start")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode attemptNode = objectMapper.readTree(attemptRes.getResponse().getContentAsString());
        long attemptId = attemptNode.get("attemptId").asLong();
        mockMvc.perform(post("/api/admin/tests/" + testId + "/pause").header("Authorization", adminAuth))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/student/attempts/" + attemptId + "/submit").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().is(423));
        mockMvc.perform(post("/api/admin/tests/" + testId + "/resume").header("Authorization", adminAuth))
                .andExpect(status().isOk());
        long qId = attemptNode.get("questions").get(0).get("id").asLong();

        mockMvc.perform(put("/api/student/attempts/" + attemptId + "/answer")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("questionId", qId, "selectedOption", "B"))))
                .andExpect(status().isOk());

        // Warning 1 & Warning 2 -> NOT disqualified
        mockMvc.perform(post("/api/student/attempts/" + attemptId + "/violations")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"violationType\":\"TAB_SWITCH\",\"details\":\"Warning 1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.violationCount", is(1)))
                .andExpect(jsonPath("$.disqualified", is(false)));

        mockMvc.perform(post("/api/student/attempts/" + attemptId + "/violations")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"violationType\":\"WINDOW_BLUR\",\"details\":\"Warning 2\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.violationCount", is(2)))
                .andExpect(jsonPath("$.disqualified", is(false)));

        // Strike 3 -> Disqualified & Terminated; LIVE unpublished score hidden
        mockMvc.perform(post("/api/student/attempts/" + attemptId + "/violations")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"violationType\":\"COPY_PASTE_ATTEMPT\",\"details\":\"Strike 3\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.violationCount", is(3)))
                .andExpect(jsonPath("$.disqualified", is(true)));

        // LIVE score hidden from student until published; visible once Admin publishes
        mockMvc.perform(get("/api/student/dashboard")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results", hasSize(0)));

        mockMvc.perform(post("/api/admin/tests/" + testId + "/end")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/tests/" + testId + "/publish-results")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultsPublished", is(true)));

        mockMvc.perform(patch("/api/admin/tests/" + testId + "/schedule").header("Authorization", adminAuth)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(Map.of("examDate","2099-01-20","scheduledStartAt","2099-01-20T10:30:00"))))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/student/results")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].score", is(2)));

        var practice = mockMvc.perform(post("/api/admin/tests").header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of(
                        "eventId",debugging.getId(),"questionBankId",bankId,"title","Written practice",
                        "testMode","PRACTICE","durationMinutes",15,"active",true,"proctoringEnabled",true))))
                .andExpect(status().isCreated()).andReturn();
        long practiceId = objectMapper.readTree(practice.getResponse().getContentAsString()).get("id").asLong();
        var started = mockMvc.perform(post("/api/student/tests/" + practiceId + "/start")
                .header("Authorization","Bearer " + studentToken)).andExpect(status().isOk()).andReturn();
        var practiceSession = objectMapper.readTree(started.getResponse().getContentAsString());
        long practiceAttempt = practiceSession.get("attemptId").asLong();
        for (int i=1;i<=3;i++) {
            mockMvc.perform(post("/api/student/attempts/"+practiceAttempt+"/violations")
                    .header("Authorization","Bearer "+studentToken).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"violationType\":\"FULLSCREEN_EXIT\"}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.disqualified").value(i==3));
        }
        mockMvc.perform(post("/api/student/tests/"+practiceId+"/start").header("Authorization","Bearer "+studentToken))
                .andExpect(status().isConflict());
        String requestPath="/api/event-lead/retests/"+practiceAttempt;
        String reason=objectMapper.writeValueAsString(Map.of("reason","Verified technical issue"));
        mockMvc.perform(get("/api/event-lead/tests/"+practiceId+"/results").header("Authorization",leadAuth))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].attemptId").value(practiceAttempt));
        mockMvc.perform(get("/api/event-lead/tests/"+practiceId+"/results").header("Authorization","Bearer "+leadQuizToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(requestPath).header("Authorization","Bearer "+leadQuizToken)
                .contentType(MediaType.APPLICATION_JSON).content(reason)).andExpect(status().isForbidden());
        for(int expected:new int[]{200,409})
            mockMvc.perform(post(requestPath).header("Authorization",leadAuth)
                    .contentType(MediaType.APPLICATION_JSON).content(reason)).andExpect(status().is(expected));
        assertEquals("admin@bhc.edu.in",received("Retest requested").getAllRecipients()[0].toString());
        mockMvc.perform(post("/api/admin/tests/attempts/"+practiceAttempt+"/decision").header("Authorization",leadAuth)
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/tests/retests").header("Authorization",adminAuth))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].violations.length()").value(3))
                .andExpect(jsonPath("$[0].reason").value("Verified technical issue"));
        for (int expected : new int[]{204,409}) {
            mockMvc.perform(post("/api/admin/tests/attempts/"+practiceAttempt+"/decision").header("Authorization",adminAuth)
                    .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"RESTORE\",\"explanation\":\"Approved\"}"))
                    .andExpect(status().is(expected));
        }
        var restarted = mockMvc.perform(post("/api/student/tests/"+practiceId+"/start")
                .header("Authorization","Bearer "+studentToken)).andExpect(status().is2xxSuccessful()).andReturn();
        practiceSession = objectMapper.readTree(restarted.getResponse().getContentAsString());
        assertNotEquals(practiceAttempt,practiceSession.get("attemptId").asLong());
        String path = "/api/student/attempts/" + practiceSession.get("attemptId").asLong();
        long written = practiceSession.get("questions").get(1).get("id").asLong();
        mockMvc.perform(put(path + "/answer").header("Authorization","Bearer " + studentToken)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of(
                        "questionId",written,"answerText","A written answer")))).andExpect(status().isOk());
        String submitAuth = "Bearer " + studentToken;
        var barrier = new java.util.concurrent.CyclicBarrier(2);
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        long resultId;
        try {
            java.util.concurrent.Callable<Long> submit = () -> {
                barrier.await(10, java.util.concurrent.TimeUnit.SECONDS);
                var response = mockMvc.perform(post(path + "/submit").header("Authorization", submitAuth))
                        .andExpect(status().isOk()).andExpect(jsonPath("$.pendingReview").value(true))
                        .andExpect(jsonPath("$.score").doesNotExist()).andExpect(jsonPath("$.passed").doesNotExist())
                        .andExpect(jsonPath("$.pendingAnswers",empty())).andReturn();
                return objectMapper.readTree(response.getResponse().getContentAsString()).get("id").asLong();
            };
            var first = pool.submit(submit);
            var retry = pool.submit(submit);
            resultId = first.get(30, java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(resultId, retry.get(30, java.util.concurrent.TimeUnit.SECONDS).longValue());
        } finally {
            pool.shutdownNow();
        }
        mockMvc.perform(post("/api/admin/tests/" + practiceId + "/end").header("Authorization", adminAuth))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/tests/" + practiceId + "/publish-results").header("Authorization", adminAuth))
                .andExpect(status().isConflict());
        String gradePath = "/api/admin/tests/" + practiceId + "/results/" + resultId + "/answers/" + written;
        for (int expected : new int[]{403,200,409}) {
            var graded = mockMvc.perform(put(gradePath).header("Authorization","Bearer " + (expected == 403 ? studentToken : adminToken))
                    .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of("correct",true))))
                    .andExpect(status().is(expected));
            if (expected == 200) graded.andExpect(jsonPath("$.passed").value(true))
                    .andExpect(jsonPath("$.score").value(3)).andExpect(jsonPath("$.pendingReview").value(false));
        }

        mockMvc.perform(post("/api/admin/tests/" + practiceId + "/publish-results").header("Authorization", adminAuth))
                .andExpect(status().isOk());
        // Neither a practice result nor a disqualified live attempt belongs on the leaderboard.
        mockMvc.perform(get("/api/student/events/" + debugging.getId() + "/standings")
                .header("Authorization", "Bearer " + studentToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.boards").isEmpty());

        // Verify Google Form endpoint rejects missing/wrong X-FORM-SECRET
        mockMvc.perform(post("/api/integrations/google-form")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        // Verify admin live monitor sees DISQUALIFIED student & student cannot access admin API
        mockMvc.perform(get("/api/admin/tests/" + testId + "/live-monitor")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disqualifiedCount", is(1)))
                .andExpect(jsonPath("$.attempts[0].reviewStatus").value("PENDING"))
                .andExpect(jsonPath("$.attempts[0].recentViolations.length()").value(3));

        String decisionUrl = "/api/admin/tests/attempts/" + attemptId + "/decision";
        String confirmation = "{\"decision\":\"CONFIRM\",\"explanation\":\"Three recorded violations reviewed\"}";
        mockMvc.perform(post(decisionUrl).header("Authorization","Bearer " + studentToken)
                .contentType(MediaType.APPLICATION_JSON).content(confirmation)).andExpect(status().isForbidden());
        mockMvc.perform(post(decisionUrl).header("Authorization",adminAuth)
                .contentType(MediaType.APPLICATION_JSON).content(confirmation)).andExpect(status().isNoContent());
        var replacement = mockMvc.perform(post("/api/admin/tests").header("Authorization",adminAuth)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(Map.of(
                        "eventId",debugging.getId(),"questionBankId",bankId,"title","Makeup session","capacity",1))))
                .andExpect(status().isCreated()).andReturn();
        long destination = objectMapper.readTree(replacement.getResponse().getContentAsString()).get("id").asLong();
        byte[] move = objectMapper.writeValueAsBytes(Map.of("decision","REASSIGN","destinationId",destination,
                "explanation","Approved second sitting"));
        mockMvc.perform(post(decisionUrl).header("Authorization",adminAuth)
                .contentType(MediaType.APPLICATION_JSON).content(move)).andExpect(status().isNoContent());
        mockMvc.perform(post(decisionUrl).header("Authorization",adminAuth)
                .contentType(MediaType.APPLICATION_JSON).content(move)).andExpect(status().isConflict());
        mockMvc.perform(post("/api/admin/tests/"+destination+"/start").header("Authorization",adminAuth)).andExpect(status().isOk());
        var fresh = mockMvc.perform(post("/api/student/tests/"+destination+"/start").header("Authorization","Bearer "+studentToken))
                .andExpect(status().is2xxSuccessful()).andExpect(jsonPath("$.violationCount").value(0)).andReturn();
        long secondId = objectMapper.readTree(fresh.getResponse().getContentAsString()).get("attemptId").asLong();
        for (int i=1; i<=3; i++) {
            mockMvc.perform(post("/api/student/attempts/"+secondId+"/violations").header("Authorization","Bearer "+studentToken)
                    .contentType(MediaType.APPLICATION_JSON).content("{\"violationType\":\"TAB_SWITCH\"}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.violationCount").value(i));
        }
        mockMvc.perform(post("/api/admin/tests/attempts/"+secondId+"/decision").header("Authorization",adminAuth)
                .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"RESTORE\",\"explanation\":\"Proctor verified incident\"}"))
                .andExpect(status().isNoContent());
        var restored = mockMvc.perform(post("/api/student/tests/"+destination+"/start").header("Authorization","Bearer "+studentToken))
                .andExpect(status().is2xxSuccessful()).andExpect(jsonPath("$.violationCount").value(0))
                .andExpect(jsonPath("$.attemptId").value(org.hamcrest.Matchers.not((int)secondId))).andReturn();
        long restoredId = objectMapper.readTree(restored.getResponse().getContentAsString()).get("attemptId").asLong();
        var expiredAttempt = attempts.findById(restoredId).orElseThrow();
        expiredAttempt.setExpiresAt(java.time.LocalDateTime.now().minusSeconds(2));
        attempts.saveAndFlush(expiredAttempt);
        mockMvc.perform(post("/api/student/attempts/"+restoredId+"/violations").header("Authorization","Bearer "+studentToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"violationType\":\"TAB_SWITCH\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.violationCount").value(0))
                .andExpect(jsonPath("$.status").value("AUTO_SUBMITTED"));
        mockMvc.perform(post("/api/student/attempts/"+restoredId+"/submit").header("Authorization","Bearer "+studentToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/tests/"+testId+"/live-monitor").header("Authorization",adminAuth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.attempts[0].decisions.length()").value(2))
                .andExpect(jsonPath("$.attempts[0].reviewStatus").value("REASSIGNED"))
                .andExpect(jsonPath("$.attempts[0].violationCount").value(3));
        mockMvc.perform(put("/api/admin/students/1").header("Authorization","Bearer "+studentToken)
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/messages/admin/all").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/event-lead/registrations/" + debugRegId + "/approve")
                        .header("Authorization", "Bearer " + leadDebugToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isConflict());

        // Verify Admin status override logs reason to audit trail
        mockMvc.perform(patch("/api/admin/registrations/" + quizRegId + "/override")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"CONFIRMED\",\"reason\":\"Dean approved direct entry\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registration.status", is("CONFIRMED")));

        mockMvc.perform(get("/api/public/teams/" + teamAccessToken))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Dean approved direct entry"))));
        mockMvc.perform(get("/api/admin/audit-logs/overrides")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.reason=='Dean approved direct entry')]", hasSize(1)));

        var batchIds = new java.util.ArrayList<Long>();
        for (int i = 0; i < 2; i++) {
            var entry = new java.util.HashMap<>(manualReq);
            String number = roll();
            entry.put("registerNo", number);
            entry.put("email", number + "@example.org");
            entry.put("name", "Batch student " + i);
            var manual = mockMvc.perform(post("/api/event-lead/registrations/manual").header("Authorization", leadAuth)
                    .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(entry)))
                    .andExpect(status().isCreated()).andReturn();
            long registration = objectMapper.readTree(manual.getResponse().getContentAsString()).at("/registrations/0/id").asLong();
            batchIds.add(registration);
        }
        batchIds.add(batchIds.get(0));
        mockMvc.perform(post(batchUrl).header("Authorization", "Bearer " + leadDebugToken)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(Map.of("ids", batchIds))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.confirmed").value(2));
    }

    @Test
    void eventEditKeepsRoundKeysAndWebsiteFormHistory() throws Exception {
        String auth = "Bearer " + loginAndGetToken("admin");
        Long venue = scheduleService.listVenues().get(0).id();
        var request = Map.of("title", "Scoring demo " + roll(), "eventType", "INDIVIDUAL", "isOpen", true,
                "rounds", java.util.List.of(Map.of("roundType","PRELIMS","roundDate","2030-01-10",
                        "startTime","10:00:00","endTime","11:00:00","venueId", venue)));
        var created = mockMvc.perform(post("/api/admin/events").header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(request)))
                .andExpect(status().isCreated()).andReturn();
        JsonNode event = objectMapper.readTree(created.getResponse().getContentAsString()).get("event");
        long id = event.get("id").asLong();
        String url = "/api/admin/events/" + id;
        mockMvc.perform(put(url).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.event.rounds[0].id").value(event.at("/rounds/0/id").asInt()));
        var unpublished = new java.util.HashMap<String,Object>(request);
        unpublished.put("published",false);
        unpublished.put("price",275);
        mockMvc.perform(put(url).header("Authorization",auth).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(unpublished))).andExpect(status().isBadRequest());
        unpublished.put("price",150);
        unpublished.put("staffCoordinatorName","Faculty adviser");
        unpublished.put("information", Map.of("rules","Reviewed rules","head","Reviewed head",
                "review","Private note","documentUrl","https://docs.google.com/document/d/test/edit"));
        mockMvc.perform(put(url).header("Authorization",auth).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(unpublished))).andExpect(status().isOk());
        mockMvc.perform(get("/api/public/events/"+id)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/public/events/"+id+"/form")).andExpect(status().isNotFound());
        unpublished.put("published",true);
        mockMvc.perform(put(url).header("Authorization",auth).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(unpublished))).andExpect(status().isOk());
        mockMvc.perform(get("/api/public/events/"+id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(150))
                .andExpect(jsonPath("$.staffCoordinatorName").value("Faculty adviser"))
                .andExpect(jsonPath("$.information.rules").value("Reviewed rules"))
                .andExpect(jsonPath("$.information.documentUrl").doesNotExist())
                .andExpect(jsonPath("$.information.originalUrl").doesNotExist())
                .andExpect(jsonPath("$.information.review").doesNotExist());
        mockMvc.perform(put(url + "/form").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(Map.of("fields", java.util.List.of(Map.of("label","Topic","required",true))))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/public/events/" + id + "/form")).andExpect(status().isOk())
                .andExpect(jsonPath("$.fields[0].required").value(true));
        var reg = new java.util.HashMap<String,Object>(Map.of("name","QA entrant","registerNo",roll(),
                "email",roll()+"@example.org","phone","9000000011","department","MCA","year","I MCA","eventIds",java.util.List.of(id)));
        mockMvc.perform(post("/api/public/registrations").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(reg))).andExpect(status().isBadRequest());
        reg.put("formAnswers", Map.of(id, Map.of("Topic","Graphics")));
        var saved = mockMvc.perform(post("/api/public/registrations").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(reg))).andExpect(status().isCreated()).andReturn();
        long rid = objectMapper.readTree(saved.getResponse().getContentAsString()).at("/registrations/0/id").asLong();
        mockMvc.perform(put(url + "/form").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(Map.of("fields", java.util.List.of())))).andExpect(status().isOk());
        mockMvc.perform(get(url + "/form/responses").header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].answers.Topic").value("Graphics"));
        mockMvc.perform(post(url + "/complete").header("Authorization", auth)).andExpect(status().isConflict());
        mockMvc.perform(patch("/api/admin/registrations/" + rid + "/override").header("Authorization",auth)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(
                        Map.of("targetStatus","CONFIRMED","reason","Verified on site")))).andExpect(status().isOk());
        var overview = mockMvc.perform(get(url + "/standings").header("Authorization",auth)).andReturn();
        long version = objectMapper.readTree(overview.getResponse().getContentAsString()).at("/entries/0/scores/version").asLong();
        var scores = objectMapper.writeValueAsBytes(Map.of("prelims", 96, "place", 1, "version",version));
        mockMvc.perform(put(url + "/entries/" + rid).header("Authorization",auth)
                .contentType(MediaType.APPLICATION_JSON).content(scores)).andExpect(status().isNoContent());
        mockMvc.perform(put(url + "/entries/" + rid).header("Authorization",auth)
                .contentType(MediaType.APPLICATION_JSON).content(scores)).andExpect(status().isConflict());
        // Additional participants share first place by score. The next rank is third.
        reg.remove("formAnswers");
        for (int points : new int[] {96, 88}) {
            reg.put("registerNo", roll());
            reg.put("email", roll() + "@example.org");
            reg.put("name", "Entrant " + points);
            var response = mockMvc.perform(post("/api/public/registrations").contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsBytes(reg))).andExpect(status().isCreated()).andReturn();
            long entryId = objectMapper.readTree(response.getResponse().getContentAsString()).at("/registrations/0/id").asLong();
            mockMvc.perform(patch("/api/admin/registrations/" + entryId + "/override").header("Authorization", auth)
                    .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(
                            Map.of("targetStatus","CONFIRMED","reason","Checked participant")))).andExpect(status().isOk());
            var current = mockMvc.perform(get(url + "/standings").header("Authorization",auth))
                    .andExpect(status().isOk()).andReturn();
            var rows = objectMapper.readTree(current.getResponse().getContentAsString()).get("entries");
            var row = java.util.stream.StreamSupport.stream(rows.spliterator(), false)
                    .filter(item -> item.get("id").asLong() == entryId).findFirst().orElseThrow();
            long revision = row.at("/scores/version").asLong();
            mockMvc.perform(put(url + "/entries/" + entryId).header("Authorization",auth)
                    .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(Map.of(
                            "prelims", points, "place", 1, "version", revision)))).andExpect(status().isConflict());
            mockMvc.perform(put(url + "/entries/" + entryId).header("Authorization",auth)
                    .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(Map.of(
                            "prelims", points, "version", revision)))).andExpect(status().isNoContent());
        }
        mockMvc.perform(post(url + "/complete").header("Authorization",auth)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/public/events/" + id + "/form")).andExpect(status().isNotFound());
        mockMvc.perform(get(url + "/standings").header("Authorization",auth)).andExpect(status().isOk())
                .andExpect(jsonPath("$.boards[0].rows[0].score").value(96))
                .andExpect(jsonPath("$.boards[0].rows[0].rank").value(1))
                .andExpect(jsonPath("$.boards[0].rows[1].rank").value(1))
                .andExpect(jsonPath("$.boards[0].rows[2].rank").value(3))
                .andExpect(jsonPath("$.winners[0].place").value(1)).andExpect(jsonPath("$.completedAt").exists());
        mockMvc.perform(put(url + "/entries/" + rid).header("Authorization",auth)
                .contentType(MediaType.APPLICATION_JSON).content(scores)).andExpect(status().isConflict());
        mockMvc.perform(patch(url+"/toggle").header("Authorization",auth)).andExpect(status().isConflict());
    }

    @org.springframework.boot.test.web.server.LocalServerPort int port;
    @org.springframework.beans.factory.annotation.Value("${app.google-form.secret}") String secret;


    @Autowired private UserRepository users;
    @org.springframework.beans.factory.annotation.Value("${app.jwt.secret}") String signingSecret;

    @Test
    void expiredAndMismatchedClaimsAreRejected() throws Exception {
        var admin = users.findByUsernameIgnoreCase("admin").orElseThrow();
        var expired = new com.bhc.bootfeet.security.JwtUtil(signingSecret, -60000);
        var active = new com.bhc.bootfeet.security.JwtUtil(signingSecret, 60000);
        for (var token : java.util.List.of(
                expired.generateToken(admin.getId(), admin.getUsername(), "ADMIN", admin.getTokenVersion()),
                active.generateToken(admin.getId(), admin.getUsername(), "STUDENT", admin.getTokenVersion()))) {
            mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void onlyAssignedHeadCanPreviewAndImportQuestions() throws Exception {
        String head = "Bearer " + loginAndGetToken("lead_debugging");
        String other = "Bearer " + loginAndGetToken("lead_quiz");
        String banks = "/api/event-lead/question-banks";
        var event = eventRepository.findByTitleIgnoreCase("Debugging").orElseThrow();
        var draft = mockMvc.perform(post(banks).header("Authorization", head)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(Map.of("eventId", event.getId(), "title", "CSV import"))))
                .andExpect(status().isCreated()).andReturn();
        String upload = banks + "/" + objectMapper.readTree(draft.getResponse().getContentAsString()).get("id").asLong() + "/import";
        var csv = new MockMultipartFile("file", "questions.csv", "text/csv",
                ("Question,A,B,C,D,Answer,Marks\nWhat is two plus two?,2,3,4,5,C,1\n")
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        try (var book = new org.apache.poi.xssf.usermodel.XSSFWorkbook();
             var bytes = new java.io.ByteArrayOutputStream()) {
            var sheet = book.createSheet();
            for (int index = 0; index <= 100; index++) {
                var row = sheet.createRow(index);
                String[] fields = index == 0 ? new String[]{"Question","A","B","C","D","Answer","Marks"}
                        : new String[]{"Question " + index,"Red","Blue","Green","Black","A","1"};
                for (int col = 0; col < fields.length; col++) row.createCell(col).setCellValue(fields[col]);
            }
            book.write(bytes);
            var xlsx = new MockMultipartFile("file", "questions.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes.toByteArray());
            long start = System.nanoTime();
            mockMvc.perform(multipart(upload).file(xlsx).header("Authorization", head).param("dryRun","true"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.validRows").value(100))
                    .andExpect(jsonPath("$.importedRows").value(0));
            System.out.printf("Workbook preview: %d bytes, 100 questions, %d ms%n",
                    bytes.size(), (System.nanoTime() - start) / 1_000_000);
        }
        mockMvc.perform(multipart(upload).file(csv).header("Authorization", other))
                .andExpect(status().isForbidden());
        mockMvc.perform(multipart(upload).file(csv).header("Authorization", head).param("dryRun","true"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.validRows").value(1))
                .andExpect(jsonPath("$.importedRows").value(0));
        mockMvc.perform(multipart(upload).file(csv).header("Authorization", head))
                .andExpect(status().isOk()).andExpect(jsonPath("$.importedRows").value(1));
        mockMvc.perform(multipart(upload).file(csv).header("Authorization", head))
                .andExpect(status().isOk()).andExpect(jsonPath("$.importedRows").value(0))
                .andExpect(jsonPath("$.errors.length()").value(1));
    }

    @Test
    void reportedRoutesRequireTheCorrectRole() throws Exception {
        String auth = "Bearer " + loginAndGetToken("admin");
        String lead = "Bearer " + loginAndGetToken("lead_debugging");
        mockMvc.perform(get("/api/admin/openapi")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/openapi").header("Authorization", lead)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/openapi").header("Authorization", auth)).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/admin/users'].get").exists())
                .andExpect(jsonPath("$.paths['/api/auth/push'].put").exists());
        mockMvc.perform(get("/api/auth/push")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/auth/push").header("Authorization", lead)
                .contentType(MediaType.APPLICATION_JSON).content("{\"token\":\"bad\"}")).andExpect(status().isBadRequest());
        for (String url : java.util.List.of("/api/admin/users", "/api/admin/conflicts", "/api/messages/admin/all")) {
            mockMvc.perform(get(url)).andExpect(status().isUnauthorized());
            mockMvc.perform(get(url).header("Authorization", lead)).andExpect(status().isForbidden());
            mockMvc.perform(get(url).header("Authorization", auth)).andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray());
        }
        mockMvc.perform(post("/api/admin/import/google-sheet")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/admin/import/google-sheet").header("Authorization", lead)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/import/google-sheet").header("Authorization", auth))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error", containsString("GOOGLE_SHEET_ID")));
        mockMvc.perform(delete("/api/admin/users").header("Authorization", auth))
                .andExpect(status().isMethodNotAllowed()).andExpect(header().string("Allow", containsString("GET")));
        mockMvc.perform(get("/api/admin/unknown").header("Authorization", auth))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error", is("API endpoint not found")));
        mockMvc.perform(get("/api/admin/users").header("Authorization", auth + "invalid")).andExpect(status().isUnauthorized());
        for (String mode : java.util.List.of("EVENT_STUDENTS", "UNKNOWN")) {
            mockMvc.perform(post("/api/admin/email/broadcast").header("Authorization", auth)
                    .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of(
                            "audience",mode,"subject","Test","message","Test")))).andExpect(status().isBadRequest());
        }
        mockMvc.perform(post("/api/admin/users").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("username","audit_lead","fullName","Test Lead",
                        "email","audit_lead@example.org","role","EVENT_HEAD"))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.generatedPassword").doesNotExist())
                .andExpect(jsonPath("$.user.username").value("audit_lead"));
        assertNotNull(loginAndGetToken("audit_lead"));
    }

    @Autowired private com.bhc.bootfeet.service.ImportService imports;

    @Autowired
    @org.springframework.beans.factory.annotation.Qualifier("requestMappingHandlerMapping")
    private org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping routes;

    @Test
    void bundledSwaggerResourcesMatchTheConfiguredPath() throws Exception {
        for (String asset : java.util.List.of("swagger-ui-bundle.js", "swagger-ui.css")) {
            mockMvc.perform(get("/api/public/swagger-assets/" + asset)).andExpect(status().isOk());
        }
    }

    @Test
    void everyProtectedControllerMappingRejectsAnonymousRequests() throws Exception {
        int checked = 0;
        for (var mapping : routes.getHandlerMethods().keySet()) {
            for (var path : mapping.getPatternValues()) {
                if (!path.matches("/api/(admin|event-lead|student|messages|auth)(/.*)?")
                        || path.matches("/api/(admin/)?auth/(login|send-otp|verify-otp|otp)")) continue;
                for (var method : mapping.getMethodsCondition().getMethods()) {
                    String url = path.replaceAll("\\{[^}]+}", "987654");
                    var request = org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                            .request(org.springframework.http.HttpMethod.valueOf(method.name()), url);
                    if (mapping.getParamsCondition().toString().contains("view=teams")) request.param("view", "teams");
                    mockMvc.perform(request).andExpect(status().isUnauthorized());
                    checked++;
                }
            }
        }
        assertTrue(checked > 100);
        System.out.println("Protected controller mappings checked: " + checked);
    }

    @Test
    void corsRejectsUnknownOriginsAndHistoryRequiresMatchingIdentifiers() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options("/api/admin/users")
                .header("Origin", "https://untrusted.invalid").header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/public/registrations/history").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"missing@example.org\",\"registerNo\":\"ABSENT27\"}"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.trace").doesNotExist());
        mockMvc.perform(get("/api/public/teams/unknown-link")).andExpect(status().isNotFound());
    }

    @Test
    void memberStorageOverflowRejectsTheFileBeforeItsFirstWrite() throws Exception {
        String roster = "Name|R1|member@example.org|9876543210;".repeat(750);
        String csv = "Name,Register Number,Email,Phone,Events,Members\n"
                + "Lead,EARLY27,early27@example.org,9876543210,Debugging,\n"
                + "Large,LARGE27,large27@example.org,9876543210,Quiz," + roster;
        mockMvc.perform(multipart("/api/admin/import/csv")
                .file(new MockMultipartFile("file", "import.csv", "text/csv", csv.getBytes()))
                .header("Authorization","Bearer " + loginAndGetToken("admin")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error", containsString("text limit")));
        assertTrue(studentRepository.findByRegisterNoIgnoreCase("EARLY27").isEmpty());
    }

    @Test
    void malformedSheetCannotCommitEarlierRows() {
        String rows = """
                {"values":[["Name","Register Number","Email","Phone","Events"],
                ["First","PREFLIGHT01","first@example.org","9876543210","Debugging"],
                ["Large","%s","large@example.org","9876543210","Debugging"]]}
                """.formatted("x".repeat(41));
        var error = assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> org.springframework.test.util.ReflectionTestUtils.invokeMethod(
                        imports, "processSheetValues", rows.getBytes(java.nio.charset.StandardCharsets.UTF_8), false));
        assertEquals(400, error.getStatusCode().value());
        assertTrue(studentRepository.findByRegisterNoIgnoreCase("PREFLIGHT01").isEmpty());
    }

    @Test
    void sheetsValuesUseSharedValidation() {
        String rows = """
                {"values":[["Full Name","Register Number","Email","Phone","Events"],
                ["Sheet Test","SHEET01","sheet@example.org","9876543210","Debugging"],
                ["Sheet Test","SHEET01","sheet@example.org","9876543210","Debugging"],
                [null,null,null,null,null],
                ["Invalid","SHEET02","invalid","9876543210","Debugging"],[]]}
                """;
        Map<?,?> preview = org.springframework.test.util.ReflectionTestUtils.invokeMethod(
                imports, "processSheetValues", rows.getBytes(java.nio.charset.StandardCharsets.UTF_8), true);
        assertNotNull(preview);
        assertEquals(1, preview.get("wouldImportCount"));
        assertEquals(2, preview.get("conflictCount"));
        assertTrue(studentRepository.findByRegisterNoIgnoreCase("SHEET01").isEmpty());
        Map<?,?> result = org.springframework.test.util.ReflectionTestUtils.invokeMethod(
                imports, "processSheetValues", rows.getBytes(java.nio.charset.StandardCharsets.UTF_8), false);
        assertNotNull(result);
        assertEquals(1, result.get("importedCount"));
        assertEquals(2, result.get("conflictCount"));
    }

    @Test
    void formsAndSheetsShareRegistrationValidation() throws Exception {
        String url = "/api/integrations/google-form";
        mockMvc.perform(post(url).header("X-FORM-SECRET", "wrong").contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andExpect(status().isUnauthorized());
        mockMvc.perform(post(url).header("X-FORM-SECRET", secret).contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andExpect(status().isBadRequest());
        var form = new java.util.HashMap<String,Object>(Map.of("name","Test Form","registerNo","FORM01",
                "department","MCA","year","I MCA","email","form01@example.org","phone","9876543210",
                "eventTitles",java.util.List.of("Debugging")));
        for (String field : java.util.List.of("name","email","registerNo","year","department","eventTitles","phone")) {
            var missing = new java.util.HashMap<>(form);
            missing.remove(field);
            mockMvc.perform(post(url).header("X-FORM-SECRET",secret).contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(missing))).andExpect(status().isBadRequest());
        }
        var tooLong = new java.util.HashMap<>(form);
        tooLong.put("registerNo", "A".repeat(41));
        mockMvc.perform(post(url).header("X-FORM-SECRET",secret).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(tooLong))).andExpect(status().isBadRequest());
        for (int expected : new int[]{200,409}) {
            mockMvc.perform(post(url).header("X-FORM-SECRET",secret).contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(form))).andExpect(status().is(expected))
                    .andExpect(jsonPath("$.importedCount").value(expected == 200 ? 1 : 0));
        }
        for (String title : java.util.List.of("Unknown Event", "Web Design", "Quiz")) {
            form.put("eventTitles", java.util.List.of(title));
            mockMvc.perform(post(url).header("X-FORM-SECRET",secret).contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(form))).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.conflictCount").value(1));
        }
        form.put("eventTitles", java.util.List.of("Debugging"));
        form.put("email","delivery@example.org");
        form.put("registerNo","DELIVERY01");
        form.put("phone", "bad");
        mockMvc.perform(post(url).header("X-FORM-SECRET",secret).header("X-FORM-DELIVERY-ID","delivery01")
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isConflict());
        form.put("phone", "9876543210");
        for (int replay = 0; replay < 2; replay++) {
            mockMvc.perform(post(url).header("X-FORM-SECRET",secret).header("X-FORM-DELIVERY-ID","delivery01")
                    .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(form)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.replayedCount").value(replay))
                    .andExpect(jsonPath("$.importedCount").value(1 - replay));
        }
        form.put("eventTitles", java.util.List.of("AI Event"));
        form.put("registerNo", "DIFFERENT01");
        form.put("email", "different01@example.org");
        mockMvc.perform(post(url).header("X-FORM-SECRET", secret).header("X-FORM-DELIVERY-ID","delivery01")
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(form)))
                .andExpect(status().isConflict());
        assertTrue(studentRepository.findByRegisterNoIgnoreCase("DIFFERENT01").isEmpty());
        form.put("email","invalid");
        mockMvc.perform(post(url).header("X-FORM-SECRET",secret).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(form))).andExpect(status().isBadRequest());
        String csv = "Name,Register Number,Email,Phone,Event\nTest,FORM01,form01@example.org,9876543210,Debugging\n"
                + "\"Test\nStudent\",CSV01,csv01@example.org,9876543210,Debugging\nTest,CSV02,bad,9876543210,Debugging";
        mockMvc.perform(multipart("/api/admin/import/csv").file(new MockMultipartFile("file","test.csv","text/csv",csv.getBytes()))
                .param("dryRun","true").header("Authorization","Bearer " + loginAndGetToken("admin")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.importedCount").value(0))
                .andExpect(jsonPath("$.wouldImportCount").value(1)).andExpect(jsonPath("$.conflictCount").value(2));
        assertTrue(studentRepository.findByRegisterNoIgnoreCase("CSV01").isEmpty());
        mockMvc.perform(multipart("/api/admin/import/csv").file(new MockMultipartFile("file","test.csv","text/csv",csv.getBytes()))
                .header("Authorization","Bearer " + loginAndGetToken("admin")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.importedCount").value(1))
                .andExpect(jsonPath("$.conflictCount").value(2));
        var records = importAudit.findAll();
        for (String action : java.util.List.of("IMPORT_PREVIEW", "IMPORT_COMPLETED")) {
            assertTrue(records.stream().anyMatch(entry -> action.equals(entry.getAction())
                    && "ADMIN".equals(entry.getActorRole()) && entry.getActorUserId() != null));
        }
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "RUN_POSTMAN", matches = "true")
    void localPostmanCollection() throws Exception {
        ProcessBuilder runner = new ProcessBuilder("node", "../postman/run.cjs").redirectErrorStream(true);
        runner.environment().put("BASE_URL", "http://127.0.0.1:" + port);

        runner.environment().put("ADMIN_OTP",requestOtp("admin"));
        runner.environment().put("FORM_SECRET", secret);
        var process = runner.start();
        if (!process.waitFor(90, java.util.concurrent.TimeUnit.SECONDS)) {
            process.destroyForcibly();
            fail("Newman timed out");
        }
        System.out.println(new String(process.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
        assertEquals(0, process.exitValue());
    }

    @Test
    void adminDirectoryAndPublicInformation() throws Exception {
        String auth = "Bearer "+loginAndGetToken("admin");
        String suffix = roll();
        var response = mockMvc.perform(post("/api/admin/users").header("Authorization",auth)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(Map.of(
                        "fullName","Directory Tester","username","directory"+suffix,"email",suffix+"@example.net",
                        "role","EVENT_HEAD"))))
                .andExpect(status().isCreated()).andReturn();
        long userId = objectMapper.readTree(response.getResponse().getContentAsString()).at("/user/id").asLong();
        mockMvc.perform(put("/api/admin/users/"+userId).header("Authorization",auth)
                .contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"Updated Tester\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/users").header("Authorization",auth).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(Map.of("fullName","Other","username","other"+suffix,
                        "email","other"+suffix+"@example.test","role","ADMIN")))).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/admin/users/"+userId).header("Authorization",auth)
                .contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"Updated Tester\",\"role\":\"EVENT_HEAD\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("EVENT_HEAD"));
        assertEquals(3,jdbc.queryForObject("SELECT COUNT(*) FROM roles",Integer.class));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM users u JOIN roles r ON r.id=u.role_id WHERE r.name='ADMIN'",Integer.class));
        var allStudents = new java.util.ArrayList<Student>();
        for (int i=0; i<2; i++) {
            Student student = new Student();
            student.setName("Test entrant");
            student.setRegisterNo(roll());
            student.setDepartment("Computing");
            student.setYear("I");
            student.setEmail(roll()+"@example.test");
            student.setPhone("9000000000");
            allStudents.add(studentRepository.saveAndFlush(student));
        }
        var first = allStudents.get(0);
        var profile = new java.util.HashMap<String,Object>(Map.of("name","Changed entrant",
                "registerNo",allStudents.get(1).getRegisterNo(),"department","MCA","year","II",
                "email",first.getEmail(),"phone",first.getPhone()));
        String editPath = "/api/admin/students/"+first.getId();
        mockMvc.perform(put(editPath).header("Authorization",auth).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(profile))).andExpect(status().isConflict());
        profile.put("registerNo",first.getRegisterNo());
        mockMvc.perform(put(editPath).header("Authorization",auth).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(profile))).andExpect(status().isNoContent());
        assertEquals("Changed entrant",studentRepository.findById(first.getId()).orElseThrow().getName());
        var quiz = eventRepository.findByTitleIgnoreCase("Quiz").orElseThrow();
        mockMvc.perform(get("/api/public/events/"+quiz.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.information.head").value("Arthi K"))
                .andExpect(jsonPath("$.information.review").doesNotExist())
                .andExpect(jsonPath("$.staffCoordinator.email").doesNotExist());
    }

    private String extractHtmlBody(MimeMessage msg) throws Exception {
        Object content = msg.getContent();
        if (content instanceof String s) return s;
        if (content instanceof MimeMultipart mp) {
            return extractFromMultipart(mp);
        }
        return String.valueOf(content);
    }

    private String extractFromMultipart(MimeMultipart mp) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < mp.getCount(); i++) {
            BodyPart bp = mp.getBodyPart(i);
            Object part = bp.getContent();
            if (part instanceof String s) sb.append(s);
            else if (part instanceof MimeMultipart nested) sb.append(extractFromMultipart(nested));
        }
        return sb.toString();
    }
}
