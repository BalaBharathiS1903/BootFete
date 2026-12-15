package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.PayLookupResponse;
import com.bhc.bootfeet.dto.RegistrationRequest;
import com.bhc.bootfeet.dto.RegistrationResponse;
import com.bhc.bootfeet.entity.RegistrationSource;
import com.bhc.bootfeet.service.RegistrationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/public/registrations")
public class PublicRegistrationController {

    private final RegistrationService registrationService;

    public PublicRegistrationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationResponse register(@Valid @RequestBody RegistrationRequest request) {
        return registrationService.register(request, RegistrationSource.WEBSITE);
    }

    @GetMapping("/pay/{registrationCode}")
    public PayLookupResponse lookupForPayment(@PathVariable String registrationCode) {
        return registrationService.lookupForPayment(registrationCode);
    }

    @PostMapping("/history")
    public List<RegistrationResponse> getHistoryByEmail(@RequestBody Map<String, String> body) {
        String email = body.get("email");
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email is required");
        }
        return registrationService.getHistoryByEmail(email);
    }

    @GetMapping("/history")
    public List<RegistrationResponse> getHistoryByEmailQuery(@RequestParam String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email is required");
        }
        return registrationService.getHistoryByEmail(email);
    }

    @PostMapping(value = "/manual-upi", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public RegistrationResponse submitManualUpi(
            @RequestParam("registrationCode") String registrationCode,
            @RequestParam("utrNumber") String utrNumber,
            @RequestParam(value = "screenshot", required = false) MultipartFile screenshot) {
        if (registrationCode == null || registrationCode.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Registration code is required");
        }
        return registrationService.submitManualUtr(registrationCode, utrNumber, screenshot);
    }
}
