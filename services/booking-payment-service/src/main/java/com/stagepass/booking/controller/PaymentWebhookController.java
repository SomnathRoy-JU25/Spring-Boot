package com.stagepass.booking.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stagepass.booking.dto.BookingDtos.PaymentWebhookRequest;
import com.stagepass.booking.security.HmacSignatureVerifier;
import com.stagepass.booking.service.BookingService;
import com.stagepass.common.exception.UnauthorizedException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

@RestController
@RequestMapping("/api/v1/payments")
@Tag(name = "Payment Webhooks", description = "HMAC-verified asynchronous payment gateway callbacks")
public class PaymentWebhookController {

    private final BookingService bookingService;
    private final HmacSignatureVerifier hmacVerifier;
    private final ObjectMapper objectMapper;
    private final Validator validator;

    public PaymentWebhookController(BookingService bookingService,
                                    HmacSignatureVerifier hmacVerifier,
                                    ObjectMapper objectMapper,
                                    Validator validator) {
        this.bookingService = bookingService;
        this.hmacVerifier = hmacVerifier;
        this.objectMapper = objectMapper;
        this.validator = validator;
    }

    @PostMapping("/webhook")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Process HMAC-SHA256 signed payment outcome webhook")
    public void handleWebhook(
            @RequestHeader(value = "X-Payment-Signature", required = false) String signature,
            @RequestBody String rawPayload) throws Exception {
        if (!hmacVerifier.isValid(rawPayload, signature)) {
            throw new UnauthorizedException("INVALID_WEBHOOK_SIGNATURE", "Invalid payment webhook HMAC signature");
        }
        PaymentWebhookRequest request = objectMapper.readValue(rawPayload, PaymentWebhookRequest.class);
        Set<ConstraintViolation<PaymentWebhookRequest>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new IllegalArgumentException(violations.iterator().next().getMessage());
        }
        bookingService.processPaymentWebhook(request);
    }
}
