# StagePass — High-Concurrency Event Ticketing & Distributed Booking Backend

A production-style Java 21 / Spring Boot 3.4 microservices backend designed to handle concurrent ticket reservations without overselling, dual-write inconsistencies, or payment-settlement race conditions.

## Architecture Overview

| Service | Port | Responsibility |
| :--- | :--- | :--- |
| `api-gateway` | `8080` | Edge JWT verification, identity header sanitization, correlation IDs, Redis rate limiting |
| `auth-service` | `8081` | Registration, BCrypt auth, RBAC (`CUSTOMER`, `ORGANIZER`, `ADMIN`), rotating refresh tokens with reuse detection |
| `catalog-service` | `8082` | Venues, events, `@Version` optimistic-locked seats, keyset cursor pagination, Redis cache-aside |
| `booking-payment-service` | `8083` | Atomic multi-seat holds (Redis Lua / local), `Idempotency-Key` checkout, HMAC webhooks, compensating refunds, Transactional Outbox |
| `notification-ticket-service` | `8084` | Idempotent Kafka consumer (`processed_events`), Retry/DLT handling, ZXing QR ticket PNG generation |

## Quick Start (Zero-Setup `local` Profile)

Every service defaults to the `local` profile (H2 in MySQL mode + in-memory lock/outbox transport) so you can run and test immediately in Spring Tool Suite / IntelliJ / CLI:

```bash
# Run all tests across every microservice
mvn test

# Start individual services in separate terminals
mvn -pl services/auth-service spring-boot:run
mvn -pl services/catalog-service spring-boot:run
mvn -pl services/booking-payment-service spring-boot:run
mvn -pl services/notification-ticket-service spring-boot:run
mvn -pl services/api-gateway spring-boot:run
```

## Full Production-Like Stack (`docker` Profile)

```bash
cd infra
docker compose up --build
```

This boots MySQL 8 (`auth_db`, `catalog_db`, `booking_db`, `notification_db`), Redis 7, Apache Kafka 3.8 (KRaft), Prometheus, Grafana, and all 5 Spring Boot services.
