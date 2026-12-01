package com.stagepass.catalog.dto;

import com.stagepass.catalog.domain.EventStatus;
import com.stagepass.catalog.domain.SeatStatus;
import com.stagepass.catalog.domain.SeatTier;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class CatalogDtos {

    private CatalogDtos() {
    }

    public record CreateVenueRequest(
            @NotBlank @Size(max = 150) String name,
            @NotBlank @Size(max = 80) String city,
            @NotBlank @Size(max = 255) String address,
            @Min(10) @Max(100000) int totalCapacity
    ) {
    }

    public record VenueResponse(Long id, String name, String city, String address, int totalCapacity) {
    }

    public record SeatTierConfig(
            @NotNull SeatTier tier,
            @NotBlank @Size(max = 8) String rowLabel,
            @Min(1) @Max(100) int seatCount,
            @NotNull @DecimalMin("1.00") BigDecimal price
    ) {
    }

    public record CreateEventRequest(
            @NotNull Long venueId,
            @NotBlank @Size(max = 180) String title,
            @NotBlank @Size(max = 64) String category,
            @Size(max = 2000) String description,
            @NotNull @Future Instant startTime,
            @NotNull Instant saleOpensAt,
            @NotEmpty @Valid List<SeatTierConfig> seatTiers
    ) {
    }

    public record EventSummaryResponse(
            Long id,
            String title,
            String category,
            String city,
            String venueName,
            Instant startTime,
            Instant saleOpensAt,
            EventStatus status
    ) implements Serializable {
    }

    public record EventDetailResponse(
            Long id,
            Long organizerId,
            String title,
            String category,
            String city,
            String venueName,
            String venueAddress,
            String description,
            Instant startTime,
            Instant saleOpensAt,
            EventStatus status
    ) implements Serializable {
    }

    public record ShowSeatResponse(
            Long id,
            String rowLabel,
            int seatNumber,
            SeatTier tier,
            BigDecimal price,
            SeatStatus status
    ) {
    }

    public record SeatReservationRequest(
            @NotNull Long eventId,
            @NotEmpty List<Long> seatIds
    ) {
    }

    public record SeatQuoteResponse(
            Long eventId,
            String eventTitle,
            BigDecimal totalAmount,
            List<ShowSeatResponse> seats
    ) {
    }
}
