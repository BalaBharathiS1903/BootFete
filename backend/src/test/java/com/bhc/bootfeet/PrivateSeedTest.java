package com.bhc.bootfeet;

import com.bhc.bootfeet.config.DataSeeder;
import com.bhc.bootfeet.controller.HeadAccessController;
import com.bhc.bootfeet.config.FestivalProgram;
import com.bhc.bootfeet.repository.EventRepository;
import com.bhc.bootfeet.repository.RoundRepository;
import com.bhc.bootfeet.repository.VenueRepository;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
    "spring.datasource.url=jdbc:h2:mem:head_seed;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
    "server.address=127.0.0.1","app.seed.fixture-users=false",
    "app.frontend-url=http://127.0.0.1:5187","HEAD_SEED_PATH=heads.private.csv"})
@ActiveProfiles("test")
class PrivateSeedTest {
    @Autowired DataSeeder seed;
    @Autowired EventRepository events;
    @Autowired RoundRepository rounds;
    @Autowired VenueRepository venues;
    @Autowired HeadAccessController access;
    @MockBean JavaMailSender mail;
    @LocalServerPort int port;

    @Test
    @org.springframework.transaction.annotation.Transactional
    void upgradesManagedEventAndReusesVenuesOnRepeat() {
        var program = FestivalProgram.DAY;
        var first = program.events().get(0);
        var event = events.findByTitleIgnoreCase(first.title()).orElseThrow();
        var lab = venues.findByNameIgnoreCase("Lab").orElseThrow();
        lab.setName("LAB");
        event.setNickname(null);
        event.getRounds().clear();
        events.flush();

        seed.run();
        assertEquals(first.nickname(), event.getNickname());
        assertEquals(lab.getId(), event.getRounds().get(0).getVenue().getId());
        var ids = rounds.findAll().stream().map(r -> r.getId()).sorted().toList();
        seed.run();
        assertEquals(5, venues.count());
        assertEquals(8, events.count());
        assertEquals(11, ids.size());
        assertEquals(ids, rounds.findAll().stream().map(r -> r.getId()).sorted().toList());
        for (var definition : program.events()) {
            var saved = events.findByTitleIgnoreCase(definition.title()).orElseThrow();
            assertEquals(definition.nickname(), saved.getNickname());
            for (var slot : definition.rounds()) {
                var round = rounds.findByEventIdAndRoundType(saved.getId(), slot.type()).orElseThrow();
                assertTrue(slot.venueName().equalsIgnoreCase(round.getVenue().getName()));
                assertEquals(program.date(), round.getRoundDate());
                assertEquals(slot.start(), round.getStartTime());
                assertEquals(slot.end(), round.getEndTime());
            }
        }
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void nicknameUpgradePreservesExistingRoundIdentityAndSchedule() {
        var event = events.findByTitleIgnoreCase("Debugging").orElseThrow();
        var saved = event.getRounds().get(0);
        var start = java.time.LocalTime.of(9, 15);
        event.setNickname(null);
        saved.setRoundType(com.bhc.bootfeet.entity.RoundType.PRELIMS);
        saved.setStartTime(start);
        events.flush();

        seed.run();
        events.flush();
        assertEquals("BUGQUEST", event.getNickname());
        assertEquals(1, event.getRounds().size());
        var retained = rounds.findById(saved.getId()).orElseThrow();
        assertEquals(com.bhc.bootfeet.entity.RoundType.PRELIMS, retained.getRoundType());
        assertEquals(start, retained.getStartTime());
    }

    @Test
    void repeatSeed() {
        seed.run();
        var rows=access.list();
        assertEquals(8,rows.size());
        if (java.nio.file.Files.isRegularFile(java.nio.file.Path.of("heads.private.csv"))) {
            assertEquals(6,rows.stream().filter(row -> row.email()!=null).count());
            assertTrue(rows.stream().anyMatch(row -> "joash_2027".equals(row.username())));
            assertEquals(2,rows.stream().filter(row -> "To be confirmed".equals(row.status())).count());
        }
        verifyNoInteractions(mail);
    }

    @Test
    @EnabledIfEnvironmentVariable(named="RUN_BROWSER",matches="true")
    void portalSmoke() throws Exception {
        boolean seeded=access.list().stream().anyMatch(row -> "joash_2027".equals(row.username()));
        ProcessBuilder runner = new ProcessBuilder("node","qa/smoke.mjs",String.valueOf(port),Boolean.toString(seeded));
        runner.directory(new java.io.File("../frontend"));
        if (seeded) runner.environment().put("SMOKE_HEAD_EMAIL", access.list().stream()
                .filter(row -> "joash_2027".equals(row.username())).findFirst().orElseThrow().email());
        runner.redirectErrorStream(true);
        java.io.File log=new java.io.File("target/portal-smoke.log").getAbsoluteFile();
        runner.redirectOutput(log);
        var process = runner.start();
        try {
            when(mail.createMimeMessage()).thenAnswer(i -> new MimeMessage((Session)null));
            doAnswer(i -> {
                MimeMessage message=i.getArgument(0);
                var outer=(jakarta.mail.Multipart)message.getContent();
                var related=(jakarta.mail.Multipart)outer.getBodyPart(0).getContent();
                var alternatives=(jakarta.mail.Multipart)related.getBodyPart(0).getContent();
                String body=(String)alternatives.getBodyPart(0).getContent();
                var match=java.util.regex.Pattern.compile("Your OTP: ([0-9]{6})").matcher(body);
                if (match.find()) {
                    String role=body.contains("joash_2027") ? "head" : "admin";
                    process.getOutputStream().write((role+" "+match.group(1)+"\n").getBytes());
                    process.getOutputStream().flush();
                }
                return null;
            }).when(mail).send(any(MimeMessage.class));
            assertTrue(process.waitFor(240,TimeUnit.SECONDS),"Browser test timed out");
            assertEquals(0,process.exitValue(),"See target/portal-smoke.log");
        } finally { process.destroyForcibly(); }
    }
}
