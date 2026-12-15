package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
}
