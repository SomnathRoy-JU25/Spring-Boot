package com.stagepass.booking.dto;

import com.stagepass.booking.domain.BookingStatus;
import com.stagepass.booking.domain.PaymentStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class BookingDtos {

    private BookingDtos() {
    }

    public record HoldSeatsRequest(
            @NotNull Long eventId,
            @NotEmpty @Size(max = 6, message = "Maximum 6 seats per booking") List<Long> seatIds
    ) {
    }

    public record BookingResponse(
            Long bookingId,
            Long eventId,
            String eventTitle,
            List<Long> seatIds,
            BigDecimal totalAmount,
            BookingStatus status,
            Instant expiresAt
    ) {
    }

    public record CheckoutResponse(
            Long bookingId,
            Long paymentId,
            String gatewayTxnId,
            BigDecimal amount,
            PaymentStatus paymentStatus,
            BookingStatus bookingStatus
    ) {
    }

    public enum WebhookPaymentOutcome {
        SUCCEEDED,
        FAILED
    }

    public record PaymentWebhookRequest(
            @NotBlank String gatewayTxnId,
            @NotNull WebhookPaymentOutcome outcome
    ) {
    }
}
