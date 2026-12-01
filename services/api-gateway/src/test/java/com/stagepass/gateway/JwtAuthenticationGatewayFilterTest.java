package com.stagepass.gateway;

import com.stagepass.common.domain.UserRole;
import com.stagepass.common.security.JwtTokenProvider;
import com.stagepass.common.security.SecurityHeaders;
import com.stagepass.gateway.filter.JwtAuthenticationGatewayFilter;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class JwtAuthenticationGatewayFilterTest {

    private final JwtTokenProvider jwtProvider =
            new JwtTokenProvider("stagepass-test-super-secret-signing-key-32-bytes", 900);
    private final JwtAuthenticationGatewayFilter filter = new JwtAuthenticationGatewayFilter(jwtProvider);

    @Test
    void rejectsProtectedRouteWithoutTokenEvenWhenSpoofedHeadersProvided() {
        MockServerHttpRequest request = MockServerHttpRequest.post("/api/v1/bookings/hold")
                .header(SecurityHeaders.USER_ID, "999")
                .header(SecurityHeaders.USER_ROLE, "ADMIN")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, ex -> Mono.empty()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void overwritesSpoofedHeadersWithVerifiedJwtClaims() {
        String token = jwtProvider.generateAccessToken(42L, "real@stagepass.dev", UserRole.CUSTOMER);
        MockServerHttpRequest request = MockServerHttpRequest.post("/api/v1/bookings/hold")
                .header(SecurityHeaders.USER_ID, "999")
                .header(SecurityHeaders.USER_ROLE, "ADMIN")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        AtomicReference<String> forwardedId = new AtomicReference<>();
        AtomicReference<String> forwardedRole = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            forwardedId.set(ex.getRequest().getHeaders().getFirst(SecurityHeaders.USER_ID));
            forwardedRole.set(ex.getRequest().getHeaders().getFirst(SecurityHeaders.USER_ROLE));
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(forwardedId.get()).isEqualTo("42");
        assertThat(forwardedRole.get()).isEqualTo("CUSTOMER");
    }
}
