package com.bhc.bootfeet.service;

import com.bhc.bootfeet.entity.AuditLog;
import com.bhc.bootfeet.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void log(Long actorUserId, String actorRole, String action, String entityType, String entityId, String details) {
        AuditLog entry = new AuditLog();
        entry.setActorUserId(actorUserId);
        entry.setActorRole(actorRole);
        entry.setAction(action);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setDetails(details);
        entry.setOverrideFlag(false);
        auditLogRepository.save(entry);
    }

    @Transactional
    public void logOverride(Long actorUserId, String actorRole, String action, String entityType, String entityId, String details, String reason) {
        AuditLog entry = new AuditLog();
        entry.setActorUserId(actorUserId);
        entry.setActorRole(actorRole);
        entry.setAction(action);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setDetails(details);
        entry.setOverrideFlag(true);
        entry.setReason(reason);
        auditLogRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public List<AuditLog> listRecentLogs() {
        return auditLogRepository.findTop100ByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public List<AuditLog> listOverrides() {
        return auditLogRepository.findByOverrideFlagTrueOrderByCreatedAtDesc();
    }
}
