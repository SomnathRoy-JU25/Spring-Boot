package com.stagepass.catalog.controller;

import com.stagepass.catalog.dto.CatalogDtos.SeatQuoteResponse;
import com.stagepass.catalog.dto.CatalogDtos.SeatReservationRequest;
import com.stagepass.catalog.service.CatalogService;
import com.stagepass.common.exception.UnauthorizedException;
import com.stagepass.common.security.SecurityHeaders;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@RestController
@RequestMapping("/api/v1/internal/seats")
public class InternalSeatController {

    private final CatalogService catalogService;
    private final String internalApiKey;

    public InternalSeatController(CatalogService catalogService,
                                  @Value("${stagepass.internal-api-key}") String internalApiKey) {
        this.catalogService = catalogService;
        this.internalApiKey = internalApiKey;
    }

    @PostMapping("/quote")
    public SeatQuoteResponse quoteSeats(
            @RequestHeader(value = SecurityHeaders.INTERNAL_API_KEY, required = false) String key,
            @Valid @RequestBody SeatReservationRequest request) {
        verifyInternalKey(key);
        return catalogService.quoteAvailableSeats(request);
    }

    @PostMapping("/confirm")
    public void confirmSeats(
            @RequestHeader(value = SecurityHeaders.INTERNAL_API_KEY, required = false) String key,
            @Valid @RequestBody SeatReservationRequest request) {
        verifyInternalKey(key);
        catalogService.confirmSeatsBooked(request);
    }

    private void verifyInternalKey(String provided) {
        if (provided == null || !MessageDigest.isEqual(
                provided.getBytes(StandardCharsets.UTF_8),
                internalApiKey.getBytes(StandardCharsets.UTF_8))) {
            throw new UnauthorizedException("INVALID_INTERNAL_KEY", "Missing or invalid internal API key");
        }
    }
}
