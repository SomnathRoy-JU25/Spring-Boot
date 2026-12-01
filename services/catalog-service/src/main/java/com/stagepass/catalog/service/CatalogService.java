package com.stagepass.catalog.service;

import com.stagepass.catalog.domain.*;
import com.stagepass.catalog.dto.CatalogDtos.*;
import com.stagepass.catalog.repository.EventRepository;
import com.stagepass.catalog.repository.ShowSeatRepository;
import com.stagepass.catalog.repository.VenueRepository;
import com.stagepass.common.dto.CursorPage;
import com.stagepass.common.exception.BadRequestException;
import com.stagepass.common.exception.ConflictException;
import com.stagepass.common.exception.ResourceNotFoundException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

@Service
public class CatalogService {

    private final VenueRepository venueRepository;
    private final EventRepository eventRepository;
    private final ShowSeatRepository showSeatRepository;

    public CatalogService(VenueRepository venueRepository,
                          EventRepository eventRepository,
                          ShowSeatRepository showSeatRepository) {
        this.venueRepository = venueRepository;
        this.eventRepository = eventRepository;
        this.showSeatRepository = showSeatRepository;
    }

    @Transactional
    public VenueResponse createVenue(CreateVenueRequest request) {
        Venue venue = venueRepository.save(new Venue(
                request.name().trim(),
                request.city().trim(),
                request.address().trim(),
                request.totalCapacity()
        ));
        return new VenueResponse(venue.getId(), venue.getName(), venue.getCity(),
                venue.getAddress(), venue.getTotalCapacity());
    }

    @Transactional
    public EventDetailResponse createEvent(Long organizerId, CreateEventRequest request) {
        Venue venue = venueRepository.findById(request.venueId())
                .orElseThrow(() -> new ResourceNotFoundException("VENUE_NOT_FOUND", "Venue not found"));

        Event event = eventRepository.save(new Event(
                organizerId,
                venue,
                request.title().trim(),
                request.category().trim().toUpperCase(),
                request.description(),
                request.startTime(),
                request.saleOpensAt()
        ));

        List<ShowSeat> seats = new ArrayList<>();
        for (SeatTierConfig tierConfig : request.seatTiers()) {
            for (int num = 1; num <= tierConfig.seatCount(); num++) {
                seats.add(new ShowSeat(
                        event.getId(),
                        tierConfig.rowLabel().trim().toUpperCase(),
                        num,
                        tierConfig.tier(),
                        tierConfig.price()
                ));
            }
        }
        showSeatRepository.saveAll(seats);
        return toDetailResponse(event);
    }

    @Transactional(readOnly = true)
    public CursorPage<EventSummaryResponse> listEvents(String city, String cursor, int size) {
        int clampedSize = Math.min(Math.max(size, 1), 50);
        CursorKey decoded = decodeCursor(cursor);

        List<Event> rows = eventRepository.findPublishedEventsAfterCursor(
                EventStatus.PUBLISHED,
                StringUtils.hasText(city) ? city.trim() : null,
                decoded != null ? decoded.startTime() : null,
                decoded != null ? decoded.id() : null,
                PageRequest.of(0, clampedSize + 1)
        );

        boolean hasNext = rows.size() > clampedSize;
        List<Event> pageItems = hasNext ? rows.subList(0, clampedSize) : rows;
        String nextCursor = hasNext ? encodeCursor(pageItems.get(pageItems.size() - 1)) : null;

        List<EventSummaryResponse> summaries = pageItems.stream()
                .map(e -> new EventSummaryResponse(
                        e.getId(),
                        e.getTitle(),
                        e.getCategory(),
                        e.getCity(),
                        e.getVenue().getName(),
                        e.getStartTime(),
                        e.getSaleOpensAt(),
                        e.getStatus()
                ))
                .toList();

        return new CursorPage<>(summaries, nextCursor, hasNext);
    }

    @Cacheable(cacheNames = "event-details", key = "#eventId")
    @Transactional(readOnly = true)
    public EventDetailResponse getEventDetails(Long eventId) {
        Event event = eventRepository.findByIdWithVenue(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("EVENT_NOT_FOUND", "Event not found"));
        return toDetailResponse(event);
    }

    @Transactional(readOnly = true)
    public List<ShowSeatResponse> getEventSeats(Long eventId) {
        if (!eventRepository.existsById(eventId)) {
            throw new ResourceNotFoundException("EVENT_NOT_FOUND", "Event not found");
        }
        return showSeatRepository.findByEventIdOrderByRowLabelAscSeatNumberAsc(eventId).stream()
                .map(this::toSeatResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public SeatQuoteResponse quoteAvailableSeats(SeatReservationRequest request) {
        Event event = eventRepository.findById(request.eventId())
                .orElseThrow(() -> new ResourceNotFoundException("EVENT_NOT_FOUND", "Event not found"));

        List<ShowSeat> seats = loadAndValidateRequestedSeats(request.eventId(), request.seatIds());
        BigDecimal total = seats.stream()
                .map(ShowSeat::getPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new SeatQuoteResponse(
                event.getId(),
                event.getTitle(),
                total,
                seats.stream().map(this::toSeatResponse).toList()
        );
    }

    /**
     * Marks seats as BOOKED inside an optimistic-locked transaction.
     */
    @CacheEvict(cacheNames = "event-details", key = "#request.eventId()")
    @Transactional
    public void confirmSeatsBooked(SeatReservationRequest request) {
        List<ShowSeat> seats = loadAndValidateRequestedSeats(request.eventId(), request.seatIds());
        seats.forEach(ShowSeat::markBooked);
        showSeatRepository.saveAll(seats);
    }

    private List<ShowSeat> loadAndValidateRequestedSeats(Long eventId, List<Long> seatIds) {
        List<Long> uniqueIds = seatIds.stream().distinct().toList();
        List<ShowSeat> seats = showSeatRepository.findByEventIdAndIdIn(eventId, uniqueIds);
        if (seats.size() != uniqueIds.size()) {
            throw new BadRequestException("INVALID_SEATS", "One or more requested seats do not belong to this event");
        }
        for (ShowSeat seat : seats) {
            if (seat.getStatus() != SeatStatus.AVAILABLE) {
                throw new ConflictException("SEAT_ALREADY_BOOKED",
                        "Seat " + seat.getRowLabel() + seat.getSeatNumber() + " is already booked");
            }
        }
        return seats;
    }

    private EventDetailResponse toDetailResponse(Event e) {
        return new EventDetailResponse(
                e.getId(),
                e.getOrganizerId(),
                e.getTitle(),
                e.getCategory(),
                e.getCity(),
                e.getVenue().getName(),
                e.getVenue().getAddress(),
                e.getDescription(),
                e.getStartTime(),
                e.getSaleOpensAt(),
                e.getStatus()
        );
    }

    private ShowSeatResponse toSeatResponse(ShowSeat s) {
        return new ShowSeatResponse(s.getId(), s.getRowLabel(), s.getSeatNumber(), s.getTier(), s.getPrice(), s.getStatus());
    }

    private record CursorKey(Instant startTime, Long id) {
    }

    private String encodeCursor(Event lastEvent) {
        String raw = lastEvent.getStartTime().toEpochMilli() + ":" + lastEvent.getId();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    private CursorKey decodeCursor(String cursor) {
        if (!StringUtils.hasText(cursor)) {
            return null;
        }
        try {
            String decoded = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            String[] parts = decoded.split(":");
            if (parts.length != 2) {
                throw new BadRequestException("INVALID_CURSOR", "Malformed pagination cursor");
            }
            return new CursorKey(Instant.ofEpochMilli(Long.parseLong(parts[0])), Long.parseLong(parts[1]));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("INVALID_CURSOR", "Malformed pagination cursor");
        }
    }
}
