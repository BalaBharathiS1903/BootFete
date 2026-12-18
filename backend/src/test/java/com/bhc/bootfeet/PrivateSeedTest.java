package com.bhc.bootfeet;

import com.bhc.bootfeet.config.DataSeeder;
import com.bhc.bootfeet.controller.HeadAccessController;
import com.bhc.bootfeet.service.AuthService;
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
    @Autowired HeadAccessController access;
    @Autowired AuthService auth;
    @MockBean JavaMailSender mail;
    @LocalServerPort int port;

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
            auth.requestCode("admin");
            if (seeded) auth.requestCode("joash_2027");
            assertTrue(process.waitFor(130,TimeUnit.SECONDS),"Browser test timed out");
            assertEquals(0,process.exitValue(),"See target/portal-smoke.log");
        } finally { process.destroyForcibly(); }
    }
}
