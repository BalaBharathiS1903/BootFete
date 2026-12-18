package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.repository.EventRepository;
import com.bhc.bootfeet.service.AuthService;
import com.bhc.bootfeet.security.AuthenticatedUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/admin/head-access")
public record HeadAccessController(EventRepository events, AuthService auth) {
    public record Row(Long id, String event, String name, String email, String username, String status,
                      java.time.LocalDateTime lastSent, String delivery) {}

    @GetMapping
    public List<Row> list() {
        return events.findAllByOrderByIdAsc().stream().map(e -> {
            var u = e.getEventHead();
            boolean ready = u != null && u.isActive();
            return new Row(e.getId(), e.getTitle(), ready ? u.getFullName() :
                    e.getInformation() == null ? "To be confirmed" : e.getInformation().head(),
                    ready ? u.getEmail() : null, ready ? u.getUsername() : null,
                    ready ? "Confirmed" : "To be confirmed", ready ? u.getLoginMailAt() : null,
                    ready ? u.getLoginMailState() : null);
        }).toList();
    }

    @PostMapping("/{id}")
    public Map<String,String> send(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser admin) {
        return Map.of("delivery",auth.invite(id, admin));
    }
}
