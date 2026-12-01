package com.stagepass.catalog.repository;

import com.stagepass.catalog.domain.ShowSeat;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShowSeatRepository extends JpaRepository<ShowSeat, Long> {
    List<ShowSeat> findByEventIdOrderByRowLabelAscSeatNumberAsc(Long eventId);
    List<ShowSeat> findByEventIdAndIdIn(Long eventId, List<Long> seatIds);
}
