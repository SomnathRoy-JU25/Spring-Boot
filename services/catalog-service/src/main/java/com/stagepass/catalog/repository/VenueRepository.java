package com.stagepass.catalog.repository;

import com.stagepass.catalog.domain.Venue;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VenueRepository extends JpaRepository<Venue, Long> {
}
