package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.MessageDto;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.service.MessagingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/messages")
public class MessagingController {

    private final MessagingService messagingService;

    public MessagingController(MessagingService messagingService) {
        this.messagingService = messagingService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MessageDto.MessageView sendMessage(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody MessageDto.SendMessageRequest req) {
        return messagingService.sendMessage(principal, req);
    }

    @GetMapping("/registration/{registrationId}")
    public List<MessageDto.MessageView> listByRegistration(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long registrationId) {
        return messagingService.listByRegistration(principal, registrationId);
    }

    @GetMapping("/event/{eventId}")
    public List<MessageDto.MessageView> listByEvent(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long eventId) {
        return messagingService.listByEvent(principal, eventId);
    }

    @GetMapping("/admin/all")
    @PreAuthorize("hasRole('ADMIN')")
    public List<MessageDto.MessageView> listAllForAdmin() {
        return messagingService.listAllForAdmin();
    }
}
