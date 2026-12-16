package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.PaymentStatus;
import com.bhc.bootfeet.entity.Registration;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface RegistrationRepository extends JpaRepository<Registration, Long> {
    Optional<Registration> findByRegistrationCode(String registrationCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Registration r WHERE r.registrationCode = :code")
    Optional<Registration> findByRegistrationCodeForUpdate(@Param("code") String code);

    Optional<Registration> findByRazorpayOrderId(String razorpayOrderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Registration r WHERE r.razorpayOrderId = :orderId")
    Optional<Registration> findByRazorpayOrderIdForUpdate(@Param("orderId") String orderId);

    boolean existsByUtrNumberIgnoreCaseAndIdNot(String utrNumber, Long id);

    @Query("""
            SELECT DISTINCT r FROM Registration r
            JOIN FETCH r.student
            LEFT JOIN FETCH r.registrationEvents re
            LEFT JOIN FETCH re.event
            WHERE LOWER(r.student.email) = LOWER(:email)
            ORDER BY r.createdAt DESC
            """)
    List<Registration> findByStudentEmailIgnoreCaseOrderByCreatedAtDesc(@Param("email") String email);

    @Query("""
            SELECT DISTINCT r FROM Registration r
            JOIN FETCH r.student
            LEFT JOIN FETCH r.registrationEvents re
            LEFT JOIN FETCH re.event
            WHERE r.student.id = :studentId
            ORDER BY r.createdAt DESC
            """)
    List<Registration> findByStudentIdOrderByCreatedAtDesc(@Param("studentId") Long studentId);

    @Query("""
            SELECT DISTINCT r FROM Registration r
            JOIN FETCH r.student s
            LEFT JOIN FETCH r.registrationEvents re
            LEFT JOIN FETCH re.event
            WHERE (:status IS NULL OR r.paymentStatus = :status)
              AND (:source IS NULL OR r.source = :source)
              AND (:eventId IS NULL OR EXISTS (
                    SELECT 1 FROM RegistrationEvent re2
                    WHERE re2.registration.id = r.id AND re2.event.id = :eventId
              ))
              AND (:query IS NULL OR
                   LOWER(r.registrationCode) LIKE LOWER(CONCAT('%', :query, '%')) OR
                   LOWER(s.registerNo) LIKE LOWER(CONCAT('%', :query, '%')) OR
                   LOWER(s.name) LIKE LOWER(CONCAT('%', :query, '%')) OR
                   LOWER(s.email) LIKE LOWER(CONCAT('%', :query, '%')))
            ORDER BY r.createdAt DESC
            """)
    List<Registration> findFilteredRegistrations(
            @Param("query") String query,
            @Param("eventId") Long eventId,
            @Param("source") com.bhc.bootfeet.entity.RegistrationSource source,
            @Param("status") PaymentStatus status);

    @Query(
            value = """
            SELECT r.id FROM Registration r
            JOIN r.student s
            WHERE (:status IS NULL OR r.paymentStatus = :status)
              AND (:source IS NULL OR r.source = :source)
              AND (:eventId IS NULL OR EXISTS (
                    SELECT 1 FROM RegistrationEvent re2
                    WHERE re2.registration.id = r.id AND re2.event.id = :eventId
              ))
              AND (:query IS NULL OR
                   LOWER(r.registrationCode) LIKE LOWER(CONCAT('%', :query, '%')) OR
                   LOWER(s.registerNo) LIKE LOWER(CONCAT('%', :query, '%')) OR
                   LOWER(s.name) LIKE LOWER(CONCAT('%', :query, '%')) OR
                   LOWER(s.email) LIKE LOWER(CONCAT('%', :query, '%')))
            ORDER BY r.createdAt DESC
            """,
            countQuery = """
            SELECT COUNT(r.id) FROM Registration r
            JOIN r.student s
            WHERE (:status IS NULL OR r.paymentStatus = :status)
              AND (:source IS NULL OR r.source = :source)
              AND (:eventId IS NULL OR EXISTS (
                    SELECT 1 FROM RegistrationEvent re2
                    WHERE re2.registration.id = r.id AND re2.event.id = :eventId
              ))
              AND (:query IS NULL OR
                   LOWER(r.registrationCode) LIKE LOWER(CONCAT('%', :query, '%')) OR
                   LOWER(s.registerNo) LIKE LOWER(CONCAT('%', :query, '%')) OR
                   LOWER(s.name) LIKE LOWER(CONCAT('%', :query, '%')) OR
                   LOWER(s.email) LIKE LOWER(CONCAT('%', :query, '%')))
            """
    )
    Page<Long> findFilteredRegistrationIds(
            @Param("query") String query,
            @Param("eventId") Long eventId,
            @Param("source") com.bhc.bootfeet.entity.RegistrationSource source,
            @Param("status") PaymentStatus status,
            Pageable pageable);

    @Query("""
            SELECT DISTINCT r FROM Registration r
            JOIN FETCH r.student
            LEFT JOIN FETCH r.registrationEvents re
            LEFT JOIN FETCH re.event
            WHERE r.id IN :ids
            ORDER BY r.createdAt DESC
            """)
    List<Registration> findAllByIdInWithDetails(@Param("ids") List<Long> ids);

    long countByPaymentStatus(PaymentStatus status);

    @Query("SELECT COALESCE(SUM(r.totalAmount), 0) FROM Registration r WHERE r.paymentStatus = 'PAID'")
    BigDecimal sumPaidRevenue();
}
