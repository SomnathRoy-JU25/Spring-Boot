package com.stagepass.catalog.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "show_seats",
        uniqueConstraints = @UniqueConstraint(name = "uk_event_seat", columnNames = {"event_id", "row_label", "seat_number"}))
public class ShowSeat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(name = "row_label", nullable = false, length = 8)
    private String rowLabel;

    @Column(name = "seat_number", nullable = false)
    private int seatNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private SeatTier tier;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private SeatStatus status = SeatStatus.AVAILABLE;

    @Version
    @Column(nullable = false)
    private Long version = 0L;

    protected ShowSeat() {
    }

    public ShowSeat(Long eventId, String rowLabel, int seatNumber, SeatTier tier, BigDecimal price) {
        this.eventId = eventId;
        this.rowLabel = rowLabel;
        this.seatNumber = seatNumber;
        this.tier = tier;
        this.price = price;
        this.status = SeatStatus.AVAILABLE;
    }

    public Long getId() { return id; }
    public Long getEventId() { return eventId; }
    public String getRowLabel() { return rowLabel; }
    public int getSeatNumber() { return seatNumber; }
    public SeatTier getTier() { return tier; }
    public BigDecimal getPrice() { return price; }
    public SeatStatus getStatus() { return status; }
    public Long getVersion() { return version; }

    public void markBooked() {
        this.status = SeatStatus.BOOKED;
    }
}
