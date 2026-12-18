package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    List<AuditLog> findByActionInOrderByIdDesc(List<String> actions);
    List<AuditLog> findTop100ByOrderByCreatedAtDesc();
    List<AuditLog> findByOverrideFlagTrueOrderByCreatedAtDesc();
}
