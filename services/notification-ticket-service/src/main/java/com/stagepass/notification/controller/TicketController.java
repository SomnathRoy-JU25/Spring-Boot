package com.stagepass.notification.controller;

import com.stagepass.notification.service.TicketIssuanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tickets")
@Tag(name = "E-Tickets", description = "QR-encoded event ticket retrieval")
public class TicketController {

    private final TicketIssuanceService ticketIssuanceService;

    public TicketController(TicketIssuanceService ticketIssuanceService) {
        this.ticketIssuanceService = ticketIssuanceService;
    }

    @GetMapping(value = "/{bookingId}/qr", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(summary = "Download PNG QR code for a confirmed booking")
    public byte[] getTicketQr(Authentication authentication, @PathVariable Long bookingId) {
        Long userId = (Long) authentication.getPrincipal();
        return ticketIssuanceService.generateTicketQrPng(bookingId, userId);
    }
}
