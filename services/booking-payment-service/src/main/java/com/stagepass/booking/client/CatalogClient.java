package com.stagepass.booking.client;

import java.math.BigDecimal;
import java.util.List;

public interface CatalogClient {

    record SeatQuote(Long eventId, String eventTitle, BigDecimal totalAmount, List<QuotedSeat> seats) {
    }

    record QuotedSeat(Long id, BigDecimal price) {
    }

    SeatQuote quoteAvailableSeats(Long eventId, List<Long> seatIds);

    void confirmSeatsBooked(Long eventId, List<Long> seatIds);
}
