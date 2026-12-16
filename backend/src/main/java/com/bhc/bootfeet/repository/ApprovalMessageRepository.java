package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.ApprovalMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ApprovalMessageRepository extends JpaRepository<ApprovalMessage, Long> {
    @Query("SELECT m FROM ApprovalMessage m JOIN FETCH m.sender WHERE m.verification.id = :verificationId ORDER BY m.createdAt ASC")
    List<ApprovalMessage> findByVerificationIdOrderByCreatedAtAsc(@Param("verificationId") Long verificationId);
}
