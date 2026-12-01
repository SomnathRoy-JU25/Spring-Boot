package com.stagepass.catalog.controller;

import com.stagepass.catalog.dto.CatalogDtos.*;
import com.stagepass.catalog.service.CatalogService;
import com.stagepass.common.dto.CursorPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Event Catalog", description = "Venues, cursor-paginated event discovery, and seat layouts")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @PostMapping("/venues")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    @Operation(summary = "Create a new venue (ORGANIZER/ADMIN only)")
    public VenueResponse createVenue(@Valid @RequestBody CreateVenueRequest request) {
        return catalogService.createVenue(request);
    }

    @PostMapping("/events")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    @Operation(summary = "Publish a new event with seat tiers (ORGANIZER/ADMIN only)")
    public EventDetailResponse createEvent(Authentication authentication,
                                           @Valid @RequestBody CreateEventRequest request) {
        Long organizerId = (Long) authentication.getPrincipal();
        return catalogService.createEvent(organizerId, request);
    }

    @GetMapping("/events")
    @Operation(summary = "Browse published events using keyset cursor pagination")
    public CursorPage<EventSummaryResponse> listEvents(
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int size) {
        return catalogService.listEvents(city, cursor, size);
    }

    @GetMapping("/events/{eventId}")
    @Operation(summary = "Get cached event details by ID")
    public EventDetailResponse getEvent(@PathVariable Long eventId) {
        return catalogService.getEventDetails(eventId);
    }

    @GetMapping("/events/{eventId}/seats")
    @Operation(summary = "Fetch seat inventory for an event")
    public List<ShowSeatResponse> getEventSeats(@PathVariable Long eventId) {
        return catalogService.getEventSeats(eventId);
    }
}
