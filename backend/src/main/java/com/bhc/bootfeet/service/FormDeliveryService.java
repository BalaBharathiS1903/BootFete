package com.bhc.bootfeet.service;

import com.bhc.bootfeet.dto.RegistrationDto.RegisterBatchResponse;
import com.bhc.bootfeet.dto.RegistrationDto.RegisterRequest;
import com.bhc.bootfeet.entity.RegistrationSource;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;

@Service
public class FormDeliveryService {
    private final RegistrationValidationService validation;
    private final ObjectMapper mapper;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;

    public FormDeliveryService(RegistrationValidationService validation, ObjectMapper mapper,
                               JdbcTemplate jdbc, PlatformTransactionManager manager) {
        this.validation = validation;
        this.mapper = mapper;
        this.jdbc = jdbc;
        this.transaction = new TransactionTemplate(manager);
        transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    // Each event commits independently. A failed registration rolls back its receipt.
    public Optional<RegisterBatchResponse> register(String delivery, RegisterRequest request) {
        if (delivery == null) {
            return Optional.of(validation.validateAndRegister(request, RegistrationSource.GOOGLE_FORM, null));
        }
        Long eventId = request.eventIds().get(0);
        String hash = fingerprint(request);
        try {
            return transaction.execute(status -> {
                jdbc.update("INSERT INTO form_delivery_receipts (delivery_id,event_id,payload_hash) VALUES (?,?,?)",
                        delivery, eventId, hash);
                return Optional.of(validation.validateAndRegister(request, RegistrationSource.GOOGLE_FORM, null));
            });
        } catch (DuplicateKeyException duplicate) {
            var hashes = jdbc.queryForList(
                    "SELECT payload_hash FROM form_delivery_receipts WHERE delivery_id=? AND event_id=?",
                    String.class, delivery, eventId);
            if (hashes.isEmpty()) throw duplicate;
            if (!hash.equals(hashes.get(0))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Delivery ID reused with different data");
            }
            return Optional.empty();
        }
    }

    private String fingerprint(RegisterRequest request) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(mapper.writeValueAsBytes(request)));
        } catch (JsonProcessingException | NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Cannot fingerprint form delivery", ex);
        }
    }
}
