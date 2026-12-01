package com.stagepass.booking.controller;

import com.stagepass.booking.dto.BookingDtos.*;
import com.stagepass.booking.security.GatewayOrJwtAuthFilter.AuthenticatedPrincipal;
import com.stagepass.booking.service.BookingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/bookings")
@Tag(name = "Bookings & Checkout", description = "Atomic seat holds, idempotent checkout, and booking history")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping("/hold")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Atomically lock up to 6 seats for 10 minutes and create a PENDING_PAYMENT booking")
    public BookingResponse holdSeats(Authentication authentication,
                                     @Valid @RequestBody HoldSeatsRequest request) {
        AuthenticatedPrincipal principal = (AuthenticatedPrincipal) authentication.getPrincipal();
        return bookingService.holdSeats(principal.userId(), principal.email(), request);
    }

    @PostMapping("/{bookingId}/checkout")
    @Operation(summary = "Idempotently initiate payment for an active seat hold")
    public CheckoutResponse checkout(Authentication authentication,
                                     @PathVariable Long bookingId,
                                     @RequestHeader("Idempotency-Key") String idempotencyKey) {
        AuthenticatedPrincipal principal = (AuthenticatedPrincipal) authentication.getPrincipal();
        return bookingService.initiateCheckout(principal.userId(), bookingId, idempotencyKey);
    }

    @GetMapping("/me")
    @Operation(summary = "List bookings for the authenticated user")
    public List<BookingResponse> myBookings(Authentication authentication) {
        AuthenticatedPrincipal principal = (AuthenticatedPrincipal) authentication.getPrincipal();
        return bookingService.getUserBookings(principal.userId());
    }
}
