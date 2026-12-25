package com.bhc.bootfeet.service;

import java.time.LocalDateTime;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class OtpRateLimit {
    private final JdbcTemplate jdbc;
    public OtpRateLimit(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    // Keep the IP budget shared across Spring replicas. Commit before any account lookup.
    @Transactional
    public void check(String address) {
        var now = LocalDateTime.now();
        jdbc.update("delete from otp_ip_limits where window_start < ?", now.minusDays(1));
        jdbc.update("insert ignore into otp_ip_limits(address,window_start,sends) values(?,?,0)", address, now);
        jdbc.update("update otp_ip_limits set window_start=?, sends=0 where address=? and window_start<=?",
                now, address, now.minusMinutes(10));
        if (jdbc.update("update otp_ip_limits set sends=sends+1 where address=? and sends<30", address) == 0) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many requests. Try again later.");
        }
    }
}
