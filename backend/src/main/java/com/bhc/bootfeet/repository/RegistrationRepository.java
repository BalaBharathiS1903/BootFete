package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.Registration;
import com.bhc.bootfeet.entity.RegistrationSource;
import com.bhc.bootfeet.entity.RegistrationStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RegistrationRepository extends JpaRepository<Registration, Long> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    Optional<Registration> findLockedById(Long id);

    boolean existsByIdAndStatusAndConfirmedAt(Long id, RegistrationStatus status, java.time.LocalDateTime confirmedAt);

    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE Registration r SET r.emailSent=true WHERE r.id=:id AND r.confirmedAt=:confirmedAt AND r.status=com.bhc.bootfeet.entity.RegistrationStatus.CONFIRMED")
    void markConfirmationSent(@Param("id") Long id, @Param("confirmedAt") java.time.LocalDateTime confirmedAt);

    boolean existsByEventIdAndWinnerPlaceAndIdNot(Long eventId, Integer place, Long id);
    @EntityGraph(attributePaths = {"student", "team", "team.leader"})
    List<Registration> findTop5ByOrderByCreatedAtDescIdDesc();

    @EntityGraph(attributePaths = {"team", "event"})
    List<Registration> findByTeamArchivedFalseOrderByCreatedAtDescIdDesc();

    boolean existsByRegistrationCode(String registrationCode);

    @EntityGraph(attributePaths = {"event", "student", "student.user", "team", "overrideBy"})
    Optional<Registration> findByRegistrationCode(String registrationCode);

    @EntityGraph(attributePaths = {"event", "student", "student.user", "team", "overrideBy"})
    Optional<Registration> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"event", "student", "student.user", "team", "overrideBy"})
    List<Registration> findByEventIdOrderByCreatedAtDesc(Long eventId);

    @EntityGraph(attributePaths = {"event", "student", "student.user", "team", "overrideBy"})
    List<Registration> findByTeamIdOrderByCreatedAtDesc(Long teamId);

    @EntityGraph(attributePaths = {"event", "student", "student.user", "team", "overrideBy"})
    List<Registration> findByStudentEmailIgnoreCaseOrderByCreatedAtDesc(String email);

    @EntityGraph(attributePaths = {"event", "student", "student.user", "team", "overrideBy"})
    @Query("SELECT r FROM Registration r LEFT JOIN r.team t " +
           "WHERE (:eventId IS NULL OR r.event.id = :eventId) " +
           "AND (:status IS NULL OR r.status = :status) " +
           "AND (:source IS NULL OR r.source = :source) " +
           "AND (:q IS NULL OR LOWER(r.registrationCode) LIKE :q OR LOWER(r.student.registerNo) LIKE :q " +
           "     OR LOWER(r.student.name) LIKE :q OR LOWER(r.student.email) LIKE :q " +
           "     OR LOWER(t.teamName) LIKE :q OR LOWER(t.teamCode) LIKE :q " +
           "     OR EXISTS (SELECT se.id FROM StudentEvent se WHERE se.registration = r AND " +
           "         (LOWER(se.student.name) LIKE :q OR LOWER(se.student.registerNo) LIKE :q))) " +
           "ORDER BY r.createdAt DESC, r.id DESC")
    List<Registration> searchRegistrations(
            @Param("eventId") Long eventId,
            @Param("status") RegistrationStatus status,
            @Param("source") RegistrationSource source,
            @Param("q") String q, org.springframework.data.domain.Pageable page);

    @Query("select r.event.id, count(r), sum(case when r.status='CONFIRMED' then 1 else 0 end) " +
           "from Registration r where r.status not in ('REJECTED','CANCELLED') group by r.event.id")
    List<Object[]> totalsByEvent();

    @Query("select count(r)>0 from Registration r where r.event.id=:eventId and r.status not in ('REJECTED','CANCELLED') " +
           "and lower(r.student.department)=lower(:department) and lower(r.student.college)=lower(:college)")
    boolean departmentEntered(@Param("eventId") Long eventId,@Param("department") String department,@Param("college") String college);

    long countByStatus(RegistrationStatus status);

    long countByEventIdAndStatusIn(Long eventId, Collection<RegistrationStatus> statuses);

    long countByTeamIdAndStatusIn(Long teamId, Collection<RegistrationStatus> statuses);

    boolean existsByEventId(Long eventId);

    Optional<Registration> findByTeamIdAndEventId(Long teamId, Long eventId);

    @Query("SELECT r.event.id, r.event.title, COUNT(r) FROM Registration r WHERE r.status NOT IN ('CANCELLED', 'REJECTED') GROUP BY r.event.id, r.event.title")
    List<Object[]> countActiveRegistrationsPerEvent();
}
