package com.stagepass.notification.repository;

import com.stagepass.notification.domain.TicketRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TicketRecordRepository extends JpaRepository<TicketRecord, Long> {
    Optional<TicketRecord> findByBookingId(Long bookingId);
}
