package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.PayLookupResponse;
import com.bhc.bootfeet.dto.RegistrationRequest;
import com.bhc.bootfeet.dto.RegistrationResponse;
import com.bhc.bootfeet.entity.RegistrationSource;
import com.bhc.bootfeet.service.FileStorageService;
import com.bhc.bootfeet.service.RegistrationService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/public")
public class PublicRegistrationController {

    private final RegistrationService registrationService;
    private final FileStorageService fileStorageService;

    public PublicRegistrationController(
            RegistrationService registrationService,
            FileStorageService fileStorageService) {
        this.registrationService = registrationService;
        this.fileStorageService = fileStorageService;
    }

    @PostMapping("/registrations")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationResponse register(@Valid @RequestBody RegistrationRequest request) {
        return registrationService.register(request, RegistrationSource.WEBSITE);
    }

    @GetMapping("/registrations/pay/{registrationCode}")
    public PayLookupResponse lookupForPayment(@PathVariable String registrationCode) {
        return registrationService.lookupForPayment(registrationCode);
    }

    @PostMapping("/registrations/history")
    public List<RegistrationResponse> getHistoryByEmail(@RequestBody Map<String, String> body) {
        String email = body != null ? body.get("email") : null;
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email is required");
        }
        return registrationService.getHistoryByEmail(email);
    }

    @GetMapping("/registrations/history")
    public List<RegistrationResponse> getHistoryByEmailQuery(@RequestParam String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email is required");
        }
        return registrationService.getHistoryByEmail(email);
    }

    @PostMapping(value = "/registrations/manual-upi", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public RegistrationResponse submitManualUpi(
            @RequestParam("registrationCode") String registrationCode,
            @RequestParam("utrNumber") String utrNumber,
            @RequestParam(value = "screenshot", required = false) MultipartFile screenshot) {
        if (registrationCode == null || registrationCode.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Registration code is required");
        }
        return registrationService.submitManualUtr(registrationCode, utrNumber, screenshot);
    }

    @GetMapping("/payment-qr")
    public ResponseEntity<byte[]> getPublicPaymentQr() {
        FileStorageService.StoredImage img = fileStorageService.loadQrImage();
        return ResponseEntity.ok()
                .contentType(img.mediaType())
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"upi-qr\"")
                .body(img.bytes());
    }
}
