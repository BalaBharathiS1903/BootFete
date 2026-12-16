package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.RegistrationEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;

public interface RegistrationEventRepository extends JpaRepository<RegistrationEvent, Long> {
    boolean existsByStudentIdAndEventId(Long studentId, Long eventId);
    boolean existsByEventId(Long eventId);
    long countByEventId(Long eventId);

    @Query("SELECT re.event.id, re.event.title, COUNT(re) FROM RegistrationEvent re GROUP BY re.event.id, re.event.title")
    List<Object[]> countRegistrationsPerEvent();

    @Query("""
            SELECT re FROM RegistrationEvent re
            JOIN FETCH re.registration
            JOIN FETCH re.event
            JOIN FETCH re.student
            WHERE NOT EXISTS (
                SELECT 1 FROM StudentVerification sv
                WHERE sv.registration.id = re.registration.id AND sv.event.id = re.event.id
            )
            """)
    List<RegistrationEvent> findUnverifiedRegistrationEvents();
}
