package com.stagepass.booking.repository;

import com.stagepass.booking.domain.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @Query("SELECT DISTINCT b FROM Booking b LEFT JOIN FETCH b.seats WHERE b.id = :id")
    Optional<Booking> findByIdWithSeats(@Param("id") Long id);

    Optional<Booking> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);

    List<Booking> findByUserIdOrderByCreatedAtDesc(Long userId);
}
