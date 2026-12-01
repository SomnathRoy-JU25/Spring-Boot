package com.stagepass.notification.domain;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "tickets")
public class TicketRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "booking_id", nullable = false, unique = true)
    private Long bookingId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(name = "event_title", nullable = false, length = 180)
    private String eventTitle;

    @Column(name = "ticket_code", nullable = false, unique = true, length = 64)
    private String ticketCode;

    @Column(name = "seat_summary", nullable = false, length = 255)
    private String seatSummary;

    @Column(name = "issued_at", nullable = false, updatable = false)
    private Instant issuedAt = Instant.now();

    protected TicketRecord() {
    }

    public TicketRecord(Long bookingId, Long userId, Long eventId, String eventTitle,
                        String ticketCode, String seatSummary) {
        this.bookingId = bookingId;
        this.userId = userId;
        this.eventId = eventId;
        this.eventTitle = eventTitle;
        this.ticketCode = ticketCode;
        this.seatSummary = seatSummary;
    }

    public Long getId() { return id; }
    public Long getBookingId() { return bookingId; }
    public Long getUserId() { return userId; }
    public Long getEventId() { return eventId; }
    public String getEventTitle() { return eventTitle; }
    public String getTicketCode() { return ticketCode; }
    public String getSeatSummary() { return seatSummary; }
}
