package com.stagepass.booking.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "bookings")
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "user_email", nullable = false, length = 180)
    private String userEmail;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(name = "event_title", nullable = false, length = 180)
    private String eventTitle;

    @Column(name = "hold_token", nullable = false, length = 64)
    private String holdToken;

    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private BookingStatus status;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @OneToMany(mappedBy = "booking", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<BookingSeat> seats = new ArrayList<>();

    protected Booking() {
    }

    public Booking(Long userId, String userEmail, Long eventId, String eventTitle,
                   String holdToken, BigDecimal totalAmount, Instant expiresAt) {
        this.userId = userId;
        this.userEmail = userEmail;
        this.eventId = eventId;
        this.eventTitle = eventTitle;
        this.holdToken = holdToken;
        this.totalAmount = totalAmount;
        this.status = BookingStatus.PENDING_PAYMENT;
        this.expiresAt = expiresAt;
    }

    public void addSeat(Long showSeatId, BigDecimal priceSnapshot) {
        seats.add(new BookingSeat(this, showSeatId, priceSnapshot));
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getUserEmail() { return userEmail; }
    public Long getEventId() { return eventId; }
    public String getEventTitle() { return eventTitle; }
    public String getHoldToken() { return holdToken; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public BookingStatus getStatus() { return status; }
    public Instant getExpiresAt() { return expiresAt; }
    public List<BookingSeat> getSeats() { return seats; }

    public void attachIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
        this.updatedAt = Instant.now();
    }

    public void markConfirmed() {
        this.status = BookingStatus.CONFIRMED;
        this.updatedAt = Instant.now();
    }

    public void markExpired() {
        this.status = BookingStatus.EXPIRED;
        this.updatedAt = Instant.now();
    }

    public void markCancelled() {
        this.status = BookingStatus.CANCELLED;
        this.updatedAt = Instant.now();
    }
}
