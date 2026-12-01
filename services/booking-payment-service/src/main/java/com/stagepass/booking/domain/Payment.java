package com.stagepass.booking.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "payments")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "booking_id", nullable = false, unique = true)
    private Long bookingId;

    @Column(name = "gateway_txn_id", nullable = false, unique = true, length = 100)
    private String gatewayTxnId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private PaymentStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected Payment() {
    }

    public Payment(Long bookingId, String gatewayTxnId, BigDecimal amount) {
        this.bookingId = bookingId;
        this.gatewayTxnId = gatewayTxnId;
        this.amount = amount;
        this.status = PaymentStatus.INITIATED;
    }

    public Long getId() { return id; }
    public Long getBookingId() { return bookingId; }
    public String getGatewayTxnId() { return gatewayTxnId; }
    public BigDecimal getAmount() { return amount; }
    public PaymentStatus getStatus() { return status; }

    public void updateStatus(PaymentStatus newStatus) {
        this.status = newStatus;
        this.updatedAt = Instant.now();
    }
}
