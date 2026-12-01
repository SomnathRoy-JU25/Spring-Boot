package com.stagepass.catalog;

import com.stagepass.common.domain.UserRole;
import com.stagepass.common.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CatalogServiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Value("${stagepass.internal-api-key}")
    private String internalKey;

    @Test
    void listsSeededEventsWithCursorPaginationAndBlocksCustomerFromCreatingEvent() throws Exception {
        mockMvc.perform(get("/api/v1/events").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(jsonPath("$.nextCursor").isNotEmpty());

        String customerJwt = jwtTokenProvider.generateAccessToken(1L, "user@stagepass.dev", UserRole.CUSTOMER);
        String venuePayload = """
                {
                  "name": "Test Arena",
                  "city": "Pune",
                  "address": "MG Road",
                  "totalCapacity": 500
                }
                """;

        mockMvc.perform(post("/api/v1/venues")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venuePayload))
                .andExpect(status().isForbidden());

        String organizerJwt = jwtTokenProvider.generateAccessToken(2L, "org@stagepass.dev", UserRole.ORGANIZER);
        mockMvc.perform(post("/api/v1/venues")
                        .header("Authorization", "Bearer " + organizerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(venuePayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.city").value("Pune"));
    }

    @Test
    void internalQuoteRequiresValidInternalKey() throws Exception {
        String quoteReq = """
                {
                  "eventId": 1,
                  "seatIds": [1, 2]
                }
                """;
        mockMvc.perform(post("/api/v1/internal/seats/quote")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(quoteReq))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/internal/seats/quote")
                        .header("X-Internal-Api-Key", internalKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(quoteReq))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(9998.00));
    }
}
