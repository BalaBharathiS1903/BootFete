package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.RegistrationDto;
import com.bhc.bootfeet.entity.RegistrationSource;
import com.bhc.bootfeet.service.RegistrationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/public")
public class PublicRegistrationController {

    public record LookupRequest(
            @NotBlank(message = "Email is required") @Email(message = "Valid email is required") String email,
            @NotBlank(message = "Roll/Register number is required") String registerNo
    ) {}

    private final RegistrationService registrationService;

    public PublicRegistrationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @PostMapping("/registrations")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationDto.PublicBatchResponse register(@Valid @RequestBody RegistrationDto.RegisterRequest request) {
        var result = registrationService.register(request, RegistrationSource.WEBSITE, null);
        return new RegistrationDto.PublicBatchResponse(
                result.registrations().stream().map(RegistrationDto.PublicRegistration::from).toList(),
                result.teamCode(), result.teamAccessToken(), result.teamPagePath());
    }

    @PostMapping("/registrations/department")
    @ResponseStatus(HttpStatus.CREATED)
    public List<RegistrationDto.PublicBatchResponse> department(
            @Valid @RequestBody RegistrationDto.DepartmentRequest request) {
        return registrationService.registerDepartment(request).stream()
                .map(result -> new RegistrationDto.PublicBatchResponse(
                        result.registrations().stream().map(RegistrationDto.PublicRegistration::from).toList(),
                        result.teamCode(), result.teamAccessToken(), result.teamPagePath()))
                .toList();
    }

    @PostMapping("/registrations/history")
    public List<RegistrationDto.PublicRegistration> lookupHistory(@Valid @RequestBody LookupRequest request) {
        return registrationService.lookupByEmailAndRegisterNo(request.email(), request.registerNo());
    }

    @GetMapping("/teams/{accessToken}")
    public RegistrationDto.TeamPageView getTeamPage(@PathVariable String accessToken) {
        return registrationService.getTeamPage(accessToken);
    }
}
