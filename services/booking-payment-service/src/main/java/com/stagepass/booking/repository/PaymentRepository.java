package com.stagepass.booking.repository;

import com.stagepass.booking.domain.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByBookingId(Long bookingId);
    Optional<Payment> findByGatewayTxnId(String gatewayTxnId);
}
