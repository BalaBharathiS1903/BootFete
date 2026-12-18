package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.service.PushService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/auth/push")
public class PushController {
    public record Subscription(@NotBlank @Size(min = 32, max = 4096) String token) {}
    private final PushService push;

    public PushController(PushService push) {
        this.push = push;
    }

    @GetMapping
    public Map<String, String> configuration() {
        return push.configuration();
    }

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void subscribe(@AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody Subscription request) {
        push.subscribe(user.userId(), request.token());
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unsubscribe(@AuthenticationPrincipal AuthenticatedUser user) {
        push.unsubscribe(user.userId());
    }
}
