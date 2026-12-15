package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.GoogleFormRequest;
import com.bhc.bootfeet.dto.RegistrationRequest;
import com.bhc.bootfeet.dto.RegistrationResponse;
import com.bhc.bootfeet.entity.RegistrationSource;
import com.bhc.bootfeet.service.GoogleSheetSyncService;
import com.bhc.bootfeet.service.RegistrationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/integrations")
public class IntegrationController {

    private final GoogleSheetSyncService googleSheetSyncService;
    private final RegistrationService registrationService;

    public IntegrationController(GoogleSheetSyncService googleSheetSyncService, RegistrationService registrationService) {
        this.googleSheetSyncService = googleSheetSyncService;
        this.registrationService = registrationService;
    }

    @PostMapping("/google-form")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationResponse handleGoogleForm(@Valid @RequestBody GoogleFormRequest formReq) {
        List<Long> eventIds = googleSheetSyncService.resolveEventIds(formReq.eventTitles());

        RegistrationRequest regReq = new RegistrationRequest(
                formReq.name(),
                formReq.registerNo(),
                formReq.college() != null && !formReq.college().isBlank() ? formReq.college() : "Bishop Heber College",
                formReq.department(),
                formReq.year(),
                formReq.email(),
                formReq.phone(),
                eventIds
        );
        return registrationService.register(regReq, RegistrationSource.GOOGLE_FORM);
    }
}
