package com.bhc.bootfeet;

import com.bhc.bootfeet.dto.RegistrationDto;
import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.*;
import com.bhc.bootfeet.service.ApprovalService;
import com.bhc.bootfeet.service.ImportService;
import com.bhc.bootfeet.dto.GoogleFormRequest;
import com.bhc.bootfeet.service.RegistrationValidationService;
import com.bhc.bootfeet.security.AuthenticatedUser;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
class RegistrationValidationTest {

    // After-commit notifications can still be running when a test finishes.
    @MockBean(reset = org.springframework.boot.test.mock.mockito.MockReset.NONE)
    private JavaMailSender javaMailSender;

    @Autowired private RegistrationValidationService validationService;
    @Autowired private ApprovalService approvalService;
    @Autowired private EventRepository eventRepository;
    @Autowired private VenueRepository venueRepository;
    @Autowired private StudentRepository studentRepository;
    @Autowired private StudentEventRepository studentEventRepository;
    @Autowired private TeamRepository teamRepository;
    @Autowired private RegistrationRepository registrationRepository;
    @Autowired private ImportService imports;
    @Autowired private UserRepository userRepository;

    private static final AtomicInteger SEQ = new AtomicInteger(100);

    private Event debugging;
    private Event webDesign;
    private Event quiz;
    private Event aiEvent;
    private Event softwareContest;
    private Event personalityContest;
    private Event marketing;
    private Event eveningHack;
    private Event backToBackAfterSoftware;

    @BeforeEach
    void setup() {
        when(javaMailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage((Session) null));
        debugging = eventRepository.findByTitleIgnoreCase("Debugging").orElseThrow();
        webDesign = eventRepository.findByTitleIgnoreCase("Web Design").orElseThrow();
        quiz = eventRepository.findByTitleIgnoreCase("Quiz").orElseThrow();
        aiEvent = eventRepository.findByTitleIgnoreCase("AI Event").orElseThrow();
        softwareContest = eventRepository.findByTitleIgnoreCase("Software Contest").orElseThrow();
        personalityContest = eventRepository.findByTitleIgnoreCase("Personality Contest").orElseThrow();
        marketing = eventRepository.findByTitleIgnoreCase("Marketing").orElseThrow();

        // Extra test events for non-overlapping 3rd event and back-to-back checks
        Venue v = venueRepository.findByNameIgnoreCase("Classroom").orElseThrow();
        eveningHack = eventRepository.findByTitleIgnoreCase("Evening Code Sprint").orElseGet(() -> {
            Event e = new Event();
            e.setTitle("Evening Code Sprint");
            e.setEventType(EventType.INDIVIDUAL);
            e.setMinTeamSize(1);
            e.setMaxTeamSize(1);
            e.setOpen(true);
            Round r = new Round();
            r.setEvent(e);
            r.setRoundType(RoundType.PRELIMS);
            r.setRoundDate(LocalDate.of(2027, 1, 20));
            r.setStartTime(LocalTime.of(16, 30));
            r.setEndTime(LocalTime.of(17, 30));
            r.setVenue(v);
            e.getRounds().add(r);
            return eventRepository.save(e);
        });

        backToBackAfterSoftware = eventRepository.findByTitleIgnoreCase("Rapid Pitch").orElseGet(() -> {
            Event e = new Event();
            e.setTitle("Rapid Pitch");
            e.setEventType(EventType.TEAM);
            e.setMinTeamSize(2);
            e.setMaxTeamSize(3);
            e.setOpen(true);
            Round r = new Round();
            r.setEvent(e);
            r.setRoundType(RoundType.PRELIMS);
            r.setRoundDate(LocalDate.of(2027, 1, 20));
            r.setStartTime(LocalTime.of(11, 45)); // Immediately after the combined slot
            r.setEndTime(LocalTime.of(13, 0));
            r.setVenue(v);
            e.getRounds().add(r);
            return eventRepository.save(e);
        });
    }

    private RegistrationDto.DepartmentEntry participant(Long... events) {
        String roll = uniqueRoll();
        return new RegistrationDto.DepartmentEntry(new RegistrationDto.MemberInput("Student " + roll, roll,
                "Bishop Heber College", "MCA", "I MCA", roll + "@example.org", "9876543210"), List.of(events), null, Map.of(events[0], "Details " + roll));
    }

    @Test
    void departmentSplitsTeamsAndIndividualEntries() {
        var entries = List.of(participant(webDesign.getId(), eveningHack.getId()),
                participant(webDesign.getId()), participant(eveningHack.getId()));
        var result = validationService.registerDepartment(new RegistrationDto.DepartmentRequest("Shift II", entries));
        assertEquals(3, result.size());
        var team = result.stream().filter(r -> r.teamPagePath() != null).findFirst().orElseThrow().registrations().get(0);
        assertEquals("Shift II", team.shift());
        assertEquals(2, team.eventDetails().size());
        for (var detail : team.eventDetails()) assertEquals(detail.name().replace("Student ", "Details "), detail.details());
        assertEquals(1, result.stream().filter(r -> r.teamPagePath() != null).count());
    }

    @Test
    void departmentRollsBackWhenLaterTeamIsIncomplete() {
        var first = participant(debugging.getId());
        var request = new RegistrationDto.DepartmentRequest("Shift II", List.of(first, participant(webDesign.getId())));
        assertThrows(ResponseStatusException.class, () -> validationService.registerDepartment(request));
        assertTrue(studentRepository.findByRegisterNoIgnoreCase(first.student().registerNo()).isEmpty());
    }

    @Test
    void departmentRejectsDuplicatesAndExcessMembersOrEvents() {
        var entry = participant(eveningHack.getId());
        for (var entries : List.of(List.of(entry, entry), List.of(participant(1L, 2L, 3L)),
                java.util.stream.IntStream.range(0, 11).mapToObj(i -> participant(eveningHack.getId())).toList())) {
            assertThrows(ResponseStatusException.class, () -> validationService.registerDepartment(
                    new RegistrationDto.DepartmentRequest("Shift II", entries)));
        }
    }

    @Test
    void departmentRejectsClashWithinOneStudentAcrossTeamAndSolo() {
        var student = participant(debugging.getId(), softwareContest.getId());
        var request = new RegistrationDto.DepartmentRequest("Shift II", List.of(student, participant(softwareContest.getId())));
        var error = assertThrows(ResponseStatusException.class, () -> validationService.registerDepartment(request));
        assertTrue(error.getReason().contains("Time clash"), error.getReason());
        assertTrue(studentRepository.findByRegisterNoIgnoreCase(student.student().registerNo()).isEmpty());
    }

    private String uniqueRoll() {
        return "27MCA" + SEQ.incrementAndGet();
    }

    private RegistrationDto.RegisterRequest singleReq(String name, String roll, String email, Long... eventIds) {
        if (Arrays.asList(eventIds).contains(webDesign.getId()) || Arrays.asList(eventIds).contains(softwareContest.getId())) {
            String partner = uniqueRoll();
            return new RegistrationDto.RegisterRequest(name, roll, "Bishop Heber College","MCA","I MCA",email,"9876543210",
                    Arrays.asList(eventIds),"Web Duo",null,List.of(new RegistrationDto.MemberInput("Partner",partner,
                    "Bishop Heber College","MCA","I MCA",partner+"@example.org","9876543211")),false,null);
        }
        return new RegistrationDto.RegisterRequest(
                name, roll, "Bishop Heber College", "MCA", "I MCA", email, "9876543210",
                Arrays.asList(eventIds), null, null, List.of(), false, null
        );
    }

    @Test
    void mixedRequestOnlyEnrollsLeaderInSoloAndPartnerCanRegisterIndependently() {
        String leader = uniqueRoll();
        var request = singleReq("Lead", leader, leader + "@example.org", debugging.getId(), webDesign.getId());
        var partner = request.members().get(0);
        var batch = validationService.validateAndRegister(request, RegistrationSource.WEBSITE, null);
        var solo = batch.registrations().get(0);
        var team = batch.registrations().get(1);
        assertNull(solo.teamId());
        assertEquals(1, studentEventRepository.findByRegistrationId(solo.id()).size());
        assertEquals(2, studentEventRepository.findByRegistrationId(team.id()).size());
        assertEquals(2, studentEventRepository.findByStudentIdOrderByCreatedAtDesc(solo.studentId()).size());

        var own = singleReq(partner.name(), partner.registerNo(), partner.email(), debugging.getId());
        var saved = validationService.validateAndRegister(own, RegistrationSource.MANUAL, null);
        assertNull(saved.registrations().get(0).teamId());
        var third = singleReq(partner.name(), partner.registerNo(), partner.email(), eveningHack.getId());
        var error = assertThrows(ResponseStatusException.class,
                () -> validationService.validateAndRegister(third, RegistrationSource.WEBSITE, null));
        assertEquals("Maximum 2 events allowed", error.getReason());
    }

    @Test
    void onlyInitialWebsiteReceiptGrantsTeamAccess() {
        String lead = uniqueRoll();
        var request = singleReq("Leader", lead, lead + "@example.org", webDesign.getId());
        var saved = validationService.validateAndRegister(request, RegistrationSource.WEBSITE, null);
        assertNotNull(saved.teamAccessToken());
        var second = new RegistrationDto.RegisterRequest(request.name(), lead, request.college(), "MCA", "I MCA",
                request.email(), request.phone(), List.of(softwareContest.getId()), null, saved.teamCode(),
                List.of(), false, null);
        var reused = validationService.validateAndRegister(second, RegistrationSource.WEBSITE, null);
        assertEquals(saved.teamCode(), reused.teamCode());
        assertEquals(lead, reused.registrations().get(0).registerNo());
        assertTrue(reused.teamAccessToken() == null && reused.teamPagePath() == null);
    }

    @Test
    void soloFirstAllowsJoiningTeamButNotAnotherEventWithThatTeam() {
        String lead = uniqueRoll();
        var request = singleReq("Leader", lead, lead + "@example.org", webDesign.getId());
        var partner = request.members().get(0);
        validationService.validateAndRegister(singleReq(partner.name(), partner.registerNo(), partner.email(),
                eveningHack.getId()), RegistrationSource.MANUAL, null);
        var saved = validationService.validateAndRegister(request, RegistrationSource.WEBSITE, null);
        var second = new RegistrationDto.RegisterRequest(request.name(), lead, request.college(), "MCA", "I MCA",
                request.email(), request.phone(), List.of(softwareContest.getId()), null, saved.teamCode(),
                List.of(), false, null);
        var error = assertThrows(ResponseStatusException.class,
                () -> validationService.validateAndRegister(second, RegistrationSource.WEBSITE, null));
        assertEquals("Partner — Maximum 2 events allowed", error.getReason());
    }

    @Test
    void mixedCsvRowEntersOnlyLeadInSolo() {
        String lead = uniqueRoll(), partner = uniqueRoll();
        String csv = """
                Name,Register Number,Email,Phone,Events,Team Name,Members
                Lead,%s,%s@example.org,9876543210,"Web Design,Debugging - BUGQUEST",Duo,Partner|%s|%s@example.org|9876543211
                """.formatted(lead, lead, partner, partner);
        var file = new org.springframework.mock.web.MockMultipartFile("file", "test.csv", "text/csv",
                csv.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertEquals(2, imports.importCsvUpload(file, false).get("importedCount"));
        Long id = studentRepository.findByRegisterNoIgnoreCase(partner).orElseThrow().getId();
        assertTrue(studentEventRepository.findByStudentIdAndEventId(id, webDesign.getId()).isPresent());
        assertTrue(studentEventRepository.findByStudentIdAndEventId(id, debugging.getId()).isEmpty());
    }

    @Test
    void teamMemberCannotJoinAnotherTeamOrAnOverlappingSoloEvent() {
        String lead = uniqueRoll();
        var first = singleReq("Leader", lead, lead + "@example.org", webDesign.getId());
        validationService.validateAndRegister(first, RegistrationSource.WEBSITE, null);
        var member = first.members().get(0);
        String other = uniqueRoll();
        var second = new RegistrationDto.RegisterRequest("Second", other, first.college(), first.department(),
                first.year(), other + "@example.org", first.phone(), first.eventIds(), "Other team",
                null, first.members(), false, null);
        var duplicate = assertThrows(ResponseStatusException.class,
                () -> validationService.validateAndRegister(second, RegistrationSource.MANUAL, null));
        assertEquals("Partner is already in a team for this event", duplicate.getReason());
        assertTrue(studentRepository.findByRegisterNoIgnoreCase(other).isEmpty());

        var solo = singleReq(member.name(), member.registerNo(), member.email(), aiEvent.getId());
        var clash = assertThrows(ResponseStatusException.class,
                () -> validationService.validateAndRegister(solo, RegistrationSource.WEBSITE, null));
        assertEquals("Time clash with Web Design - WEBORA (11:45-13:00)", clash.getReason());
    }

    @Test
    void mixedFormRollsBackOnMemberClashAndCanBeRetriedOnce() {
        String lead = uniqueRoll(), roll = uniqueRoll();
        var request = singleReq("Lead", lead, lead + "@example.org", webDesign.getId());
        var member = new RegistrationDto.MemberInput("Deepa", roll, request.college(), "MCA", "I MCA",
                roll + "@example.org", "9876543210");
        validationService.validateAndRegister(singleReq(member.name(), roll, member.email(), aiEvent.getId()),
                RegistrationSource.WEBSITE, null);
        var titles = List.of(debugging.getTitle(), webDesign.getTitle());
        var invalid = new GoogleFormRequest(request.name(), lead, request.college(), "MCA", "I MCA",
                request.email(), request.phone(), titles, request.teamName(), null, List.of(member));
        var failed = imports.processGoogleFormWebhook(invalid, lead);
        assertEquals(0, failed.get("importedCount"));
        assertTrue(studentRepository.findByRegisterNoIgnoreCase(lead).isEmpty());
        var corrected = new GoogleFormRequest(request.name(), lead, request.college(), "MCA", "I MCA",
                request.email(), request.phone(), titles, request.teamName(), null, request.members());
        assertEquals(2, imports.processGoogleFormWebhook(corrected, lead).get("importedCount"));
        assertEquals(2, imports.processGoogleFormWebhook(corrected, lead).get("replayedCount"));
    }

    @Test
    void duplicateRegistrationThrowsExactError() {
        String roll = uniqueRoll();
        String email = roll.toLowerCase() + "@bhc.edu.in";

        validationService.validateAndRegister(
                singleReq("Arun Kumar", roll, email, aiEvent.getId()),
                RegistrationSource.WEBSITE, null);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                validationService.validateAndRegister(
                        singleReq("Arun Kumar", roll, email, aiEvent.getId()),
                        RegistrationSource.WEBSITE, null));

        assertEquals("Already registered for this event", ex.getReason());
    }

    @Test
    void maxTwoEventsAllowedThrowsExactError() {
        String roll = uniqueRoll();
        String email = roll.toLowerCase() + "@bhc.edu.in";

        validationService.validateAndRegister(
                singleReq("Priya S", roll, email, debugging.getId(), personalityContest.getId()),
                RegistrationSource.WEBSITE, null);

        // Attempt 3rd non-overlapping event (16:30-17:30)
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                validationService.validateAndRegister(
                        singleReq("Priya S", roll, email, eveningHack.getId()),
                        RegistrationSource.WEBSITE, null));

        assertEquals("Maximum 2 events allowed", ex.getReason());
    }

    @Test
    void overlappingRoundsRejectAndNameClashingEvent() {
        String roll = uniqueRoll();
        String email = roll.toLowerCase() + "@bhc.edu.in";

        validationService.validateAndRegister(
                singleReq("Ravi", roll, email, aiEvent.getId()),
                RegistrationSource.WEBSITE, null);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                validationService.validateAndRegister(
                        singleReq("Ravi", roll, email, webDesign.getId()),
                        RegistrationSource.WEBSITE, null));

        assertEquals("Ravi — Time clash with AI Event - GENIX (11:45-13:00)", ex.getReason());
    }

    @Test
    void backToBackRoundsAreAllowed() {
        String roll = uniqueRoll();
        String email = roll.toLowerCase() + "@bhc.edu.in";

        RegistrationDto.RegisterBatchResponse res = validationService.validateAndRegister(
                singleReq("Meena", roll, email, debugging.getId(), personalityContest.getId()),
                RegistrationSource.WEBSITE, null);
        assertEquals(2, res.registrations().size());

        String lRoll = uniqueRoll();
        String mRoll = uniqueRoll();
        RegistrationDto.MemberInput m = new RegistrationDto.MemberInput(
                "Teammate B", mRoll, "Bishop Heber College", "MCA", "I MCA", mRoll.toLowerCase() + "@bhc.edu.in", "9876543211");
        RegistrationDto.RegisterRequest teamReq = new RegistrationDto.RegisterRequest(
                "Leader A", lRoll, "Bishop Heber College", "MCA", "I MCA", lRoll.toLowerCase() + "@bhc.edu.in", "9876543210",
                List.of(softwareContest.getId(), backToBackAfterSoftware.getId()),
                "BackToBack Squad", null, List.of(m), false, null);

        RegistrationDto.RegisterBatchResponse teamRes = validationService.validateAndRegister(
                teamReq, RegistrationSource.WEBSITE, null);
        assertEquals(2, teamRes.registrations().size());
        var third = new RegistrationDto.RegisterRequest(teamReq.name(), lRoll, teamReq.college(), "MCA", "I MCA",
                teamReq.email(), teamReq.phone(), List.of(webDesign.getId()), null, teamRes.teamCode(),
                List.of(), false, null);
        var error = assertThrows(ResponseStatusException.class,
                () -> validationService.validateAndRegister(third, RegistrationSource.WEBSITE, null));
        assertEquals("Maximum 2 events allowed for team BackToBack Squad", error.getReason());
    }

    @Test
    void teamMemberClashRejectsWholeTeamAndNamesClashingMember() {
        String leaderRoll = uniqueRoll();
        String clashRoll = uniqueRoll();

        validationService.validateAndRegister(
                singleReq("Deepa", clashRoll, clashRoll.toLowerCase() + "@bhc.edu.in", aiEvent.getId()),
                RegistrationSource.WEBSITE, null);

        RegistrationDto.MemberInput memberDeepa = new RegistrationDto.MemberInput(
                "Deepa", clashRoll, "Bishop Heber College", "MCA", "I MCA", clashRoll.toLowerCase() + "@bhc.edu.in", "9876543212");

        RegistrationDto.RegisterRequest req = new RegistrationDto.RegisterRequest(
                "Clean Leader", leaderRoll, "Bishop Heber College", "MCA", "I MCA", leaderRoll.toLowerCase() + "@bhc.edu.in", "9876543213",
                List.of(quiz.getId()), "Quiz Titans", null, List.of(memberDeepa), false, null);

        long teams = teamRepository.count(), registrations = registrationRepository.count(), links = studentEventRepository.count();
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                validationService.validateAndRegister(req, RegistrationSource.WEBSITE, null));

        assertEquals("Deepa — Time clash with AI Event - GENIX (11:45-13:00)", ex.getReason());
        assertTrue(studentRepository.findByRegisterNoIgnoreCase(leaderRoll).isEmpty());
        assertEquals(teams, teamRepository.count());
        assertEquals(registrations, registrationRepository.count());
        assertEquals(links, studentEventRepository.count());
    }

    @Test
    void cancelledAndRejectedRegistrationsReleaseSlotAndLimit() {
        String roll = uniqueRoll();
        String email = roll.toLowerCase() + "@bhc.edu.in";

        RegistrationDto.RegisterBatchResponse batch = validationService.validateAndRegister(
                singleReq("Karthik", roll, email, debugging.getId(), eveningHack.getId()),
                RegistrationSource.WEBSITE, null);
        Long debugRegId = batch.registrations().get(0).id();

        User leadDebug = userRepository.findByUsernameIgnoreCase("lead_debugging").orElseThrow();
        AuthenticatedUser leadPrincipal = new AuthenticatedUser(leadDebug.getId(), leadDebug.getUsername(), "EVENT_HEAD");
        approvalService.cancelByEventLead(leadPrincipal, debugRegId, "Student requested switch");

        RegistrationDto.RegisterBatchResponse switched = validationService.validateAndRegister(
                singleReq("Karthik", roll, email, webDesign.getId()),
                RegistrationSource.WEBSITE, null);
        assertEquals(1, switched.registrations().size());
        Long webRegId = switched.registrations().get(0).id();

        // Reject Web Design through Event Head rejection -> releases slot again
        User leadWeb = userRepository.findByUsernameIgnoreCase("lead_webdesign").orElseThrow();
        approvalService.rejectByHead(
                new AuthenticatedUser(leadWeb.getId(),leadWeb.getUsername(),"EVENT_HEAD"),
                webRegId, "Wrong track", false);

        RegistrationDto.RegisterBatchResponse reReg = validationService.validateAndRegister(
                singleReq("Karthik", roll, email, aiEvent.getId()),
                RegistrationSource.WEBSITE, null);
        assertEquals(1, reReg.registrations().size());
    }

    @Test
    void adminCanReverseAHeadDecisionOnlyWhileSlotsRemainAvailable() {
        User user=userRepository.findByUsernameIgnoreCase("admin").orElseThrow();
        User head=userRepository.findByUsernameIgnoreCase("lead_debugging").orElseThrow();
        var admin=new AuthenticatedUser(user.getId(),user.getUsername(),"ADMIN");
        var actor=new AuthenticatedUser(head.getId(),head.getUsername(),"EVENT_HEAD");
        for (boolean conflict : new boolean[]{true,false}) {
            String roll=uniqueRoll(), email=roll+"@example.test";
            var result=validationService.validateAndRegister(singleReq("First",roll,email,debugging.getId()),RegistrationSource.WEBSITE,null);
            Long id=result.registrations().get(0).id();
            approvalService.rejectByHead(actor,id,"Initial decision",false);
            if (conflict) {
                validationService.validateAndRegister(singleReq("First",roll,email,softwareContest.getId()),RegistrationSource.WEBSITE,null);
                var failure=assertThrows(org.springframework.web.server.ResponseStatusException.class,
                        ()->approvalService.adminOverrideStatus(admin,id,RegistrationStatus.CONFIRMED,"Reviewed"));
                assertEquals(409,failure.getStatusCode().value());
                assertTrue(failure.getReason().contains("Time clash with"));
            } else {
                var accepted=approvalService.adminOverrideStatus(admin,id,RegistrationStatus.CONFIRMED,"Reviewed");
                var view=(RegistrationDto.RegistrationView)accepted.get("registration");
                assertEquals(RegistrationStatus.CONFIRMED,view.status());
                assertNull(view.rejectionReason());
                // Keep the mail mock alive until the after-commit confirmation finishes.
                org.awaitility.Awaitility.await().atMost(15, TimeUnit.SECONDS)
                        .until(() -> registrationRepository.findById(id).orElseThrow().isEmailSent());
            }
        }
    }

    @Test
    void simultaneousConcurrentRequestsPreventDuplicateOrMoreThanTwo() throws Exception {
        String roll = uniqueRoll();
        String email = roll.toLowerCase() + "@bhc.edu.in";

        // Pre-create the student row so all threads lock the exact same student concurrently
        Student s = new Student();
        s.setName("Concurrent User");
        s.setRegisterNo(roll);
        s.setCollege("Bishop Heber College");
        s.setDepartment("MCA");
        s.setYear("I MCA");
        s.setEmail(email);
        s.setPhone("9876543210");
        studentRepository.saveAndFlush(s);

        List<Long> candidateEventIds = List.of(
                aiEvent.getId(),
                debugging.getId(),
                webDesign.getId(),
                marketing.getId(),
                eveningHack.getId()
        );

        ExecutorService pool = Executors.newFixedThreadPool(5);
        CountDownLatch ready = new CountDownLatch(5);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();

        for (Long evId : candidateEventIds) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                try {
                    validationService.validateAndRegister(
                            singleReq("Concurrent User", roll, email, evId),
                            RegistrationSource.WEBSITE, null);
                    return true;
                } catch (Exception ex) {
                    return false;
                }
            }));
        }

        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        int successes = 0;
        for (Future<Boolean> f : futures) {
            if (f.get(10, TimeUnit.SECONDS)) successes++;
        }
        pool.shutdown();

        long activeRows = studentEventRepository.countByStudentIdAndStatusIn(
                s.getId(),
                List.of(RegistrationStatus.PENDING, RegistrationStatus.CONFIRMED));

        assertTrue(successes >= 1 && successes <= 2, "Expected 1 or 2 serialized successes, got " + successes);
        assertEquals(successes, activeRows, "Active student_event rows must equal successful transactions");
        assertTrue(activeRows <= 2, "Must never exceed max 2 events under concurrency");
    }
}
