package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.*;
import com.bhc.bootfeet.security.*;
import com.bhc.bootfeet.service.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api/auth/records")
public class RecordController {
    private final ApprovalService approvals;
    private final EventAccessGuard guard;
    private final MessageRepository messages;
    private final AuditService audit;

    public RecordController(ApprovalService approvals, EventAccessGuard guard, MessageRepository messages, AuditService audit) {
        this.approvals=approvals;
        this.guard=guard;
        this.messages=messages;
        this.audit=audit;
    }

    public record Entry(@Size(max=1000) String notes, @Size(max=150) String teamName) {}
    public record Announcement(@Size(max=150) String subject,@NotBlank @Size(max=5000) String body) {}

    @PutMapping("/entries/{id}")
    public void update(@AuthenticationPrincipal AuthenticatedUser actor, @PathVariable Long id, @Valid @RequestBody Entry entry) {
        approvals.editEntry(actor,id,entry.notes(),entry.teamName());
    }

    @DeleteMapping("/entries/{id}")
    public void remove(@AuthenticationPrincipal AuthenticatedUser actor, @PathVariable Long id) {
        approvals.deleteEntry(actor,id);
    }

    @DeleteMapping("/teams/{id}")
    public void removeTeam(@AuthenticationPrincipal AuthenticatedUser actor, @PathVariable Long id) {
        approvals.archiveTeam(actor,id);
    }

    private Message owned(AuthenticatedUser actor,Long id) {
        var message = messages.findById(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
        guard.assertCanAccessEvent(actor,message.getEvent().getId());
        if (!actor.role().equals("ADMIN") && !message.getSender().getId().equals(actor.userId()))
            throw new ResponseStatusException(FORBIDDEN,"Only the author or admin can change a message");
        return message;
    }

    @Transactional
    @PutMapping("/messages/{id}")
    public void edit(@AuthenticationPrincipal AuthenticatedUser actor,@PathVariable Long id,@Valid @RequestBody Announcement body) {
        var message = owned(actor,id);
        message.setSubject(body.subject());
        message.setBody(body.body().trim());
        audit.log(actor.userId(),actor.role(),"MESSAGE_EDITED","MESSAGE",id.toString(),"Portal copy changed");
    }

    @Transactional
    @DeleteMapping("/messages/{id}")
    public void delete(@AuthenticationPrincipal AuthenticatedUser actor,@PathVariable Long id) {
        var message = owned(actor,id);
        message.archive();
        audit.log(actor.userId(),actor.role(),"MESSAGE_DELETED","MESSAGE",id.toString(),"Portal copy archived");
    }
}
