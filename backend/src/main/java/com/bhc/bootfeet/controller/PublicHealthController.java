package com.bhc.bootfeet.controller;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/public")
public class PublicHealthController {

    private final JdbcTemplate jdbcTemplate;
    private final ApplicationAvailability availability;
    private final ObjectProvider<RedisConnectionFactory> redisConnectionFactoryProvider;

    public PublicHealthController(
            JdbcTemplate jdbcTemplate,
            ApplicationAvailability availability,
            ObjectProvider<RedisConnectionFactory> redisConnectionFactoryProvider) {
        this.jdbcTemplate = jdbcTemplate;
        this.availability = availability;
        this.redisConnectionFactoryProvider = redisConnectionFactoryProvider;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> status = new LinkedHashMap<>();
        boolean dbUp = false;
        try {
            Integer one = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            dbUp = (one != null && one == 1);
        } catch (Exception ignored) {
            dbUp = false;
        }

        String redisStatus = "DISABLED";
        RedisConnectionFactory redisFactory = redisConnectionFactoryProvider.getIfAvailable();
        if (redisFactory != null) {
            try (RedisConnection conn = redisFactory.getConnection()) {
                String pong = conn.ping();
                redisStatus = (pong != null && !pong.isBlank()) ? "UP" : "DOWN";
            } catch (Exception ex) {
                redisStatus = "DOWN";
            }
        }

        boolean ready = dbUp && availability.getReadinessState() == ReadinessState.ACCEPTING_TRAFFIC;
        status.put("status", ready ? "UP" : "DOWN");
        status.put("database", dbUp ? "UP" : "DOWN");
        status.put("redis", redisStatus);

        return ResponseEntity
                .status(ready ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE)
                .body(status);
    }
}
