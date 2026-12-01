package com.stagepass.gateway.filter;

import com.stagepass.common.security.JwtTokenProvider;
import com.stagepass.common.security.SecurityHeaders;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Edge security filter that strips spoofed identity headers, injects correlation IDs,
 * validates JWTs on protected routes, and forwards verified identity headers downstream.
 */
@Component
public class JwtAuthenticationGatewayFilter implements GlobalFilter, Ordered {

    private static final String CORRELATION_HEADER = "X-Correlation-Id";

    private final JwtTokenProvider jwtTokenProvider;

    public JwtAuthenticationGatewayFilter(JwtTokenProvider jwtTokenProvider) {
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String headerTraceId = request.getHeaders().getFirst(CORRELATION_HEADER);
        final String traceId = StringUtils.hasText(headerTraceId) ? headerTraceId : UUID.randomUUID().toString();

        // Always strip client-supplied identity headers to prevent spoofing.
        ServerHttpRequest.Builder mutated = request.mutate()
                .headers(headers -> {
                    headers.remove(SecurityHeaders.USER_ID);
                    headers.remove(SecurityHeaders.USER_EMAIL);
                    headers.remove(SecurityHeaders.USER_ROLE);
                    headers.set(CORRELATION_HEADER, traceId);
                });

        exchange.getResponse().getHeaders().set(CORRELATION_HEADER, traceId);

        if (isPublicRoute(request)) {
            return chain.filter(exchange.mutate().request(mutated.build()).build());
        }

        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return unauthorized(exchange, "Missing or malformed Authorization header");
        }

        try {
            JwtTokenProvider.ParsedUser user = jwtTokenProvider.parseAndValidate(authHeader.substring(7));
            mutated.header(SecurityHeaders.USER_ID, String.valueOf(user.userId()))
                    .header(SecurityHeaders.USER_EMAIL, user.email())
                    .header(SecurityHeaders.USER_ROLE, user.role().name());
            return chain.filter(exchange.mutate().request(mutated.build()).build());
        } catch (Exception ex) {
            return unauthorized(exchange, "Invalid or expired JWT access token");
        }
    }

    private boolean isPublicRoute(ServerHttpRequest request) {
        String path = request.getURI().getPath();
        HttpMethod method = request.getMethod();
        if (path.startsWith("/api/v1/auth/register")
                || path.startsWith("/api/v1/auth/login")
                || path.startsWith("/api/v1/auth/refresh")
                || path.startsWith("/api/v1/auth/logout")
                || path.equals("/api/v1/payments/webhook")
                || path.startsWith("/actuator")) {
            return true;
        }
        return HttpMethod.GET.equals(method) && path.startsWith("/api/v1/events");
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        byte[] bytes = ("{\"title\":\"UNAUTHORIZED\",\"status\":401,\"detail\":\"" + message + "\"}")
                .getBytes(StandardCharsets.UTF_8);
        return exchange.getResponse().writeWith(
                Mono.just(exchange.getResponse().bufferFactory().wrap(bytes)));
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
