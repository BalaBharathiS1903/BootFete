package com.bhc.bootfeet.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.auth.oauth2.GoogleCredentials;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.Map;

@Service
public class PushService {
    public record MessageNotice(Long userId) {}
    private static final Logger log = LoggerFactory.getLogger(PushService.class);
    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    private final String project;
    private final String vapid;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final GoogleCredentials credentials;

    public PushService(StringRedisTemplate redis, ObjectMapper json,
            @Value("${FIREBASE_PROJECT_ID:}") String project,
            @Value("${FIREBASE_VAPID_PUBLIC_KEY:}") String vapid) {
        this.redis = redis;
        this.json = json;
        this.project = project;
        this.vapid = vapid;
        GoogleCredentials configured = null;
        if (project.matches("[a-z][a-z0-9-]{4,28}[a-z0-9]") && vapid.matches("B[A-Za-z0-9_-]{86}")) {
            try {
                configured = GoogleCredentials.getApplicationDefault()
                        .createScoped("https://www.googleapis.com/auth/firebase.messaging");
            } catch (IOException ex) {
                log.warn("Firebase server credentials unavailable. Browser push is disabled.");
            }
        }
        credentials = configured;
    }

    public Map<String, String> configuration() {
        return credentials == null ? Map.of() : Map.of("projectId", project, "vapidKey", vapid);
    }

    private String key(Long userId) {
        return "bootfete:push:" + project + ":" + userId;
    }

    public void subscribe(Long userId, String token) {
        if (credentials == null) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Push unavailable");
        redis.opsForValue().set(key(userId), token, Duration.ofDays(30));
    }

    public void unsubscribe(Long userId) {
        if (credentials != null) redis.delete(key(userId));
    }

    @Async
    @TransactionalEventListener
    public void notifyRecipient(MessageNotice notice) {
        if (credentials == null) return;
        try {
            String token = redis.opsForValue().get(key(notice.userId()));
            if (token == null) return;
            credentials.refreshIfExpired();
            var payload = Map.of("message", Map.of("token", token, "notification", Map.of(
                    "title", "BOOTFETE", "body", "You have a new message. Sign in to view it.")));
            var request = HttpRequest.newBuilder(URI.create("https://fcm.googleapis.com/v1/projects/"
                            + project + "/messages:send"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + credentials.getAccessToken().getTokenValue())
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload))).build();
            int status = http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status != 200) log.warn("Firebase delivery returned HTTP {}", status);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException ex) {
            log.warn("Firebase delivery failed ({})", ex.getClass().getSimpleName());
        }
    }
}
