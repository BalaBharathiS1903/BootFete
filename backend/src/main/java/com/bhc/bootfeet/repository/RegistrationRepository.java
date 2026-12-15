package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.PaymentStatus;
import com.bhc.bootfeet.entity.Registration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface RegistrationRepository extends JpaRepository<Registration, Long> {
    Optional<Registration> findByRegistrationCode(String registrationCode);
    Optional<Registration> findByRazorpayOrderId(String razorpayOrderId);
    List<Registration> findByStudentEmailIgnoreCaseOrderByCreatedAtDesc(String email);
    long countByPaymentStatus(PaymentStatus status);

    @Query("SELECT COALESCE(SUM(r.totalAmount), 0) FROM Registration r WHERE r.paymentStatus = 'PAID'")
    BigDecimal sumPaidRevenue();
}
