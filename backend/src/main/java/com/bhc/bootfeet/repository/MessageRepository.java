package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.Message;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {

    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE Message m SET m.sentViaEmail=true WHERE m.id=:id AND m.emailRequested=true")
    void markSent(@Param("id") Long id);

    @EntityGraph(attributePaths = {"sender", "recipient", "event", "registration"})
    List<Message> findByRegistrationIdOrderByCreatedAtAsc(Long registrationId);

    @EntityGraph(attributePaths = {"sender", "recipient", "event", "registration"})
    List<Message> findByEventIdOrderByCreatedAtDesc(Long eventId);

    @EntityGraph(attributePaths = {"sender", "recipient", "event", "registration"})
    @Query("SELECT m FROM Message m WHERE m.event.id = :eventId AND (m.recipient.id = :userId OR m.sender.id = :userId OR (m.recipientScope = 'ALL' AND m.recipient IS NULL) OR m.recipientScope = 'EVENT_STUDENTS') ORDER BY m.createdAt DESC")
    List<Message> findEventMessagesForParticipant(@Param("eventId") Long eventId, @Param("userId") Long userId);

    @EntityGraph(attributePaths = {"sender", "recipient", "event", "registration"})
    List<Message> findByRecipientIdOrderByCreatedAtDesc(Long recipientUserId);

    @EntityGraph(attributePaths = {"sender", "recipient", "event", "registration"})
    List<Message> findAllByOrderByCreatedAtDesc();
}
