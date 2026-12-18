package com.bhc.bootfeet.service;

import com.bhc.bootfeet.entity.Event;
import com.bhc.bootfeet.repository.EventRepository;
import com.bhc.bootfeet.repository.RegistrationRepository;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@Service
public class RegistrationFormService {
    public record Field(@NotBlank @Size(max = 80) String label, boolean required) {}
    public record Form(@NotNull @Size(max = 12) List<@NotNull @Valid Field> fields) {}
    public record Response(String code, String name, Map<String, String> answers) {}

    private final EventRepository events;
    private final RegistrationRepository registrations;
    private final ObjectMapper json;
    private final AuditService audit;

    public RegistrationFormService(EventRepository events, RegistrationRepository registrations,
                                   ObjectMapper json, AuditService audit) {
        this.events = events;
        this.registrations = registrations;
        this.json = json;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Form get(Long id, boolean publicView) {
        Event event = events.findById(id).filter(e -> !publicView || (e.isPublished() && e.isOpen()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event unavailable"));
        return read(event);
    }

    @Transactional
    public Form save(AuthenticatedUser admin, Long id, Form form) {
        Event event = events.findLockedById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        CompetitionService.requireUnfinished(event);
        Set<String> labels = new HashSet<>();
        List<Field> fields = new ArrayList<>();
        for (Field field : form.fields()) {
            String label = field.label().strip();
            if (!labels.add(label.toLowerCase(Locale.ROOT))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use a different label for each question");
            }
            fields.add(new Field(label, field.required()));
        }
        Form saved = new Form(fields);
        event.setRegistrationForm(encode(saved));
        audit.log(admin.userId(), admin.role(), "REGISTRATION_FORM_UPDATED", "EVENT", id.toString(),
                fields.size() + " website questions");
        return saved;
    }

    String validateAnswers(Event event, Map<Long, Map<String, String>> submitted) {
        Map<String, String> answers = submitted == null ? null : submitted.get(event.getId());
        Map<String, String> remaining = answers == null ? new HashMap<>() : new HashMap<>(answers);
        Map<String, String> snapshot = new LinkedHashMap<>();
        for (Field field : read(event).fields()) {
            String raw = remaining.remove(field.label());
            String value = raw == null ? "" : raw.strip();
            if (field.required() && value.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, event.getTitle() + " requires " + field.label());
            }
            if (value.length() > 300) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Answer exceeds 300 characters");
            snapshot.put(field.label(), value);
        }
        if (!remaining.isEmpty()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Registration form changed. Reload and try again.");
        return snapshot.isEmpty() ? null : encode(snapshot);
    }

    @Transactional(readOnly = true)
    public List<Response> responses(Long id) {
        return registrations.findByEventIdOrderByCreatedAtDesc(id).stream()
                .filter(r -> r.getFormAnswers() != null)
                .map(r -> new Response(r.getRegistrationCode(), r.getStudent().getName(), decode(r.getFormAnswers())))
                .toList();
    }

    private Form read(Event e) {
        if (e.getRegistrationForm() == null) return new Form(List.of());
        try { return json.readValue(e.getRegistrationForm(), Form.class); }
        catch (JsonProcessingException ex) { throw new IllegalStateException("Invalid saved registration form", ex); }
    }

    private Map<String, String> decode(String value) {
        try { return json.readValue(value, new TypeReference<>() {}); }
        catch (JsonProcessingException ex) { throw new IllegalStateException("Invalid registration response", ex); }
    }

    private String encode(Object value) {
        try { return json.writeValueAsString(value); }
        catch (JsonProcessingException ex) { throw new IllegalStateException("Failed to serialize registration form", ex); }
    }
}
