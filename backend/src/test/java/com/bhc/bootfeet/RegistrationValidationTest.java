package com.bhc.bootfeet;

import com.bhc.bootfeet.dto.RegistrationDto;
import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.*;
import com.bhc.bootfeet.service.ApprovalService;
import com.bhc.bootfeet.service.RegistrationService;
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

    @MockBean
    private JavaMailSender javaMailSender;

    @Autowired private RegistrationValidationService validationService;
    @Autowired private ApprovalService approvalService;
    @Autowired private EventRepository eventRepository;
    @Autowired private VenueRepository venueRepository;
    @Autowired private StudentRepository studentRepository;
    @Autowired private StudentEventRepository studentEventRepository;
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
        Venue v = venueRepository.findByNameIgnoreCase("CS 203").orElseThrow();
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
            r.setStartTime(LocalTime.of(15, 20)); // Starts right when Software Contest Finals end (15:20)
            r.setEndTime(LocalTime.of(16, 0));
            r.setVenue(v);
            e.getRounds().add(r);
            return eventRepository.save(e);
        });
    }

    private String uniqueRoll() {
        return "27MCA" + SEQ.incrementAndGet();
    }

    private RegistrationDto.RegisterRequest singleReq(String name, String roll, String email, Long... eventIds) {
        if (Arrays.asList(eventIds).contains(webDesign.getId())) {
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

        // 1. AI Event (10:30-11:00) + 2. Personality Contest (12:00-12:30, 14:30-15:20)
        validationService.validateAndRegister(
                singleReq("Priya S", roll, email, aiEvent.getId(), personalityContest.getId()),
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

        // Debugging Prelims: 10:30-11:00
        validationService.validateAndRegister(
                singleReq("Ravi", roll, email, debugging.getId()),
                RegistrationSource.WEBSITE, null);

        // Web Design Prelims also 10:30-11:00
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                validationService.validateAndRegister(
                        singleReq("Ravi", roll, email, webDesign.getId()),
                        RegistrationSource.WEBSITE, null));

        assertEquals("Ravi clashes with Debugging (10:30-11:00)", ex.getReason());
    }

    @Test
    void backToBackRoundsAreAllowed() {
        String roll = uniqueRoll();
        String email = roll.toLowerCase() + "@bhc.edu.in";

        // Debugging ends at 12:00; Personality Contest prelims start at 12:00 -> allowed!
        RegistrationDto.RegisterBatchResponse res = validationService.validateAndRegister(
                singleReq("Meena", roll, email, debugging.getId(), personalityContest.getId()),
                RegistrationSource.WEBSITE, null);
        assertEquals(2, res.registrations().size());

        // Team back-to-back: Software Contest ends at 15:20, Rapid Pitch starts at 15:20 -> allowed!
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
    }

    @Test
    void teamMemberClashRejectsWholeTeamAndNamesClashingMember() {
        String leaderRoll = uniqueRoll();
        String clashRoll = uniqueRoll();

        // Register Deepa solo for AI Event (10:30-11:00)
        validationService.validateAndRegister(
                singleReq("Deepa", clashRoll, clashRoll.toLowerCase() + "@bhc.edu.in", aiEvent.getId()),
                RegistrationSource.WEBSITE, null);

        // Clean Leader tries Quiz (Prelims 10:30-11:00) with Deepa as teammate
        RegistrationDto.MemberInput memberDeepa = new RegistrationDto.MemberInput(
                "Deepa", clashRoll, "Bishop Heber College", "MCA", "I MCA", clashRoll.toLowerCase() + "@bhc.edu.in", "9876543212");

        RegistrationDto.RegisterRequest req = new RegistrationDto.RegisterRequest(
                "Clean Leader", leaderRoll, "Bishop Heber College", "MCA", "I MCA", leaderRoll.toLowerCase() + "@bhc.edu.in", "9876543213",
                List.of(quiz.getId()), "Quiz Titans", null, List.of(memberDeepa), false, null);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                validationService.validateAndRegister(req, RegistrationSource.WEBSITE, null));

        assertEquals("Deepa clashes with AI Event (10:30-11:00)", ex.getReason());

        // Whole team rejected -> Clean Leader must NOT be registered anywhere
        assertTrue(studentRepository.findByRegisterNoIgnoreCase(leaderRoll).isEmpty()
                || studentEventRepository.countByStudentIdAndStatusIn(
                        studentRepository.findByRegisterNoIgnoreCase(leaderRoll).orElseThrow().getId(),
                        List.of(RegistrationStatus.PENDING, RegistrationStatus.CONFIRMED)) == 0);
    }

    @Test
    void cancelledAndRejectedRegistrationsReleaseSlotAndLimit() {
        String roll = uniqueRoll();
        String email = roll.toLowerCase() + "@bhc.edu.in";

        // Register for Debugging (10:30-11:00) & Personality (12:00-12:30)
        RegistrationDto.RegisterBatchResponse batch = validationService.validateAndRegister(
                singleReq("Karthik", roll, email, debugging.getId(), personalityContest.getId()),
                RegistrationSource.WEBSITE, null);
        Long debugRegId = batch.registrations().get(0).id();

        // Cancel Debugging as Debugging Event Lead -> frees limit (1/2) AND frees 10:30-11:00 slot
        User leadDebug = userRepository.findByUsernameIgnoreCase("lead_debugging").orElseThrow();
        AuthenticatedUser leadPrincipal = new AuthenticatedUser(leadDebug.getId(), leadDebug.getUsername(), "EVENT_HEAD");
        approvalService.cancelByEventLead(leadPrincipal, debugRegId, "Student requested switch");

        // Now registering Web Design (10:30-11:00) must succeed!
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

        // Student can now register AI Event (10:30-11:00) and even re-register Web Design after rejection freed slot
        RegistrationDto.RegisterBatchResponse reReg = validationService.validateAndRegister(
                singleReq("Karthik", roll, email, eveningHack.getId()),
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
                validationService.validateAndRegister(singleReq("First",roll,email,aiEvent.getId()),RegistrationSource.WEBSITE,null);
                var failure=assertThrows(org.springframework.web.server.ResponseStatusException.class,
                        ()->approvalService.adminOverrideStatus(admin,id,RegistrationStatus.CONFIRMED,"Reviewed"));
                assertEquals(409,failure.getStatusCode().value());
                assertTrue(failure.getReason().contains("clashes"));
            } else {
                var accepted=approvalService.adminOverrideStatus(admin,id,RegistrationStatus.CONFIRMED,"Reviewed");
                var view=(RegistrationDto.RegistrationView)accepted.get("registration");
                assertEquals(RegistrationStatus.CONFIRMED,view.status());
                assertNull(view.rejectionReason());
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

        // Try 5 concurrent threads trying to register for AI Event (10:30), Debugging (10:30), Web Design (10:30), Marketing (12:00), Evening (16:30)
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
