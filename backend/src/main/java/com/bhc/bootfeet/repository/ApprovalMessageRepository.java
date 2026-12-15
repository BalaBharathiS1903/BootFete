package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.ApprovalMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ApprovalMessageRepository extends JpaRepository<ApprovalMessage, Long> {
    List<ApprovalMessage> findByVerificationIdOrderByCreatedAtAsc(Long verificationId);
}
