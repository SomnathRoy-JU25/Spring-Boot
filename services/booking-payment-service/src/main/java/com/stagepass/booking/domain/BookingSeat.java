package com.stagepass.booking.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "booking_seats")
public class BookingSeat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false)
    private Booking booking;

    @Column(name = "show_seat_id", nullable = false)
    private Long showSeatId;

    @Column(name = "price_snapshot", nullable = false, precision = 10, scale = 2)
    private BigDecimal priceSnapshot;

    protected BookingSeat() {
    }

    public BookingSeat(Booking booking, Long showSeatId, BigDecimal priceSnapshot) {
        this.booking = booking;
        this.showSeatId = showSeatId;
        this.priceSnapshot = priceSnapshot;
    }

    public Long getId() { return id; }
    public Long getShowSeatId() { return showSeatId; }
    public BigDecimal getPriceSnapshot() { return priceSnapshot; }
}
