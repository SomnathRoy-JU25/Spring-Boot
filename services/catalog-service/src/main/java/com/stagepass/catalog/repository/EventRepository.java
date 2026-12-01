package com.stagepass.catalog.repository;

import com.stagepass.catalog.domain.Event;
import com.stagepass.catalog.domain.EventStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface EventRepository extends JpaRepository<Event, Long> {

    @Query("SELECT e FROM Event e JOIN FETCH e.venue WHERE e.id = :id")
    Optional<Event> findByIdWithVenue(@Param("id") Long id);

    @Query("""
            SELECT e FROM Event e
            JOIN FETCH e.venue v
            WHERE e.status = :status
              AND (:city IS NULL OR LOWER(e.city) = LOWER(:city))
              AND (:cursorTime IS NULL OR e.startTime > :cursorTime OR (e.startTime = :cursorTime AND e.id > :cursorId))
            ORDER BY e.startTime ASC, e.id ASC
            """)
    List<Event> findPublishedEventsAfterCursor(
            @Param("status") EventStatus status,
            @Param("city") String city,
            @Param("cursorTime") Instant cursorTime,
            @Param("cursorId") Long cursorId,
            Pageable pageable
    );
}
