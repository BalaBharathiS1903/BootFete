package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.GoogleFormRequest;
import com.bhc.bootfeet.service.ImportService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/integrations")
public class IntegrationController {

    private final ImportService importService;

    public IntegrationController(ImportService importService) {
        this.importService = importService;
    }

    @PostMapping("/google-form")
    public org.springframework.http.ResponseEntity<Map<String, Object>> handleGoogleForm(
            @RequestHeader(value = "X-FORM-DELIVERY-ID", required = false) String deliveryId,
            @Valid @RequestBody GoogleFormRequest formReq) {
        var result = importService.processGoogleFormWebhook(formReq, deliveryId);
        int conflicts = (int) result.get("conflictCount");
        int created = (int) result.get("importedCount");
        return org.springframework.http.ResponseEntity.status(conflicts == 0 ? HttpStatus.OK
                : created == 0 ? HttpStatus.CONFLICT : HttpStatus.MULTI_STATUS).body(result);
    }
}
