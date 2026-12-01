package com.stagepass.booking.client;

import com.stagepass.common.exception.BadRequestException;
import com.stagepass.common.exception.ConflictException;
import com.stagepass.common.security.SecurityHeaders;
import com.stagepass.common.web.CorrelationIdFilter;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.List;

@Component
public class RestCatalogClient implements CatalogClient {

    private record SeatReservationPayload(Long eventId, List<Long> seatIds) {
    }

    private final RestClient restClient;
    private final String internalApiKey;

    public RestCatalogClient(
            @Value("${stagepass.services.catalog-url:http://localhost:8082}") String catalogUrl,
            @Value("${stagepass.internal-api-key}") String internalApiKey) {
        this.restClient = RestClient.builder().baseUrl(catalogUrl).build();
        this.internalApiKey = internalApiKey;
    }

    @Override
    public SeatQuote quoteAvailableSeats(Long eventId, List<Long> seatIds) {
        try {
            return restClient.post()
                    .uri("/api/v1/internal/seats/quote")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(SecurityHeaders.INTERNAL_API_KEY, internalApiKey)
                    .header(CorrelationIdFilter.CORRELATION_HEADER, currentTraceId())
                    .body(new SeatReservationPayload(eventId, seatIds))
                    .retrieve()
                    .body(SeatQuote.class);
        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode() == HttpStatus.CONFLICT) {
                throw new ConflictException("SEAT_ALREADY_BOOKED", "One or more selected seats are already booked");
            }
            throw new BadRequestException("CATALOG_REJECTED", "Invalid event or seats selected");
        }
    }

    @Override
    public void confirmSeatsBooked(Long eventId, List<Long> seatIds) {
        try {
            restClient.post()
                    .uri("/api/v1/internal/seats/confirm")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(SecurityHeaders.INTERNAL_API_KEY, internalApiKey)
                    .header(CorrelationIdFilter.CORRELATION_HEADER, currentTraceId())
                    .body(new SeatReservationPayload(eventId, seatIds))
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode() == HttpStatus.CONFLICT) {
                throw new ConflictException("SEAT_ALREADY_BOOKED", "Seat was already confirmed by another transaction");
            }
            throw ex;
        }
    }

    private String currentTraceId() {
        String traceId = MDC.get(CorrelationIdFilter.TRACE_ID_MDC_KEY);
        return traceId != null ? traceId : "";
    }
}
