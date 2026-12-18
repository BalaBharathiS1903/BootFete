package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.service.RegistrationFormService;
import com.bhc.bootfeet.service.RegistrationFormService.Form;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
public class RegistrationFormController {
    private final RegistrationFormService forms;

    public RegistrationFormController(RegistrationFormService forms) { this.forms = forms; }

    @GetMapping("/api/public/events/{id}/form")
    public Form publicForm(@PathVariable Long id) { return forms.get(id, true); }

    @GetMapping("/api/admin/events/{id}/form")
    public Form form(@PathVariable Long id) { return forms.get(id, false); }

    @PutMapping("/api/admin/events/{id}/form")
    public Form update(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable Long id,
                       @RequestBody @Valid Form form) { return forms.save(admin, id, form); }

    @GetMapping("/api/admin/events/{id}/form/responses")
    public List<RegistrationFormService.Response> responses(@PathVariable Long id) { return forms.responses(id); }
}
