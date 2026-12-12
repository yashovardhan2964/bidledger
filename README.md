# BidLedger — Real-Time Auction Bidding Engine

A concurrency-safe, single-item auction system built with Spring Boot, designed to demonstrate real backend engineering — optimistic locking, idempotency, scheduled state transitions, and real-time updates via WebSocket.

## Problem it solves

Naive auction systems have a classic race condition: two users bidding the same amount at nearly the same time can both pass validation and both "win," leading to a lost update. BidLedger solves this using **optimistic concurrency control** with automatic retry, verified under real concurrent load using Testcontainers.

## Tech Stack

- **Java 17 + Spring Boot** — core framework
- **PostgreSQL** — relational database
- **Spring Data JPA + Hibernate** — ORM, with `@Version`-based optimistic locking
- **Spring Security + JWT** — stateless authentication
- **WebSocket (STOMP)** — real-time bid broadcasting
- **Spring `@Scheduled`** — automatic auction lifecycle transitions
- **Testcontainers + JUnit 5** — concurrency verified against a real Postgres instance, not mocks
- **Docker + Docker Compose** — containerized local development and deployment

## Key Engineering Decisions

- **Optimistic locking over pessimistic locking** — bid contention is bursty, not constant, so paying a lock cost on every write would hurt throughput. Optimistic locking only costs something when a real conflict happens, with retry + backoff handling the rare collision.
- **Idempotency keys with a database-level unique constraint** — prevents duplicate bids from network retries, with the database constraint as the real guarantee (not just an application-level check).
- **Immutable bid ledger** — every bid is append-only, never updated or deleted, giving a full audit trail independent of the fast-read "current highest bid" cache on the auction.

## Architecture

```
Controller → Service → Repository
```

- `controller/` — REST endpoints (Auth, Auction, Bid)
- `service/` — business logic (BidService contains the core optimistic-lock retry loop)
- `entity/` — User, Auction (has `@Version`), Bid (append-only)
- `security/` — JWT filter, UserDetails adapter, Spring Security config
- `scheduler/` — automatic auction lifecycle transitions
- `websocket/` — STOMP config + live bid broadcast

## API Endpoints

```
POST   /api/auth/register
POST   /api/auth/login
POST   /api/auctions                    (ADMIN only)
GET    /api/auctions
GET    /api/auctions/{id}
POST   /api/auctions/{id}/bids
GET    /api/auctions/{id}/bids
WS     /ws  → subscribe to /topic/auctions/{id}
```

## Running Locally

```bash
docker compose up --build
```

App available at `http://localhost:8080`

## Running Tests

```bash
./mvnw test
```

Requires Docker running (Testcontainers spins up a real Postgres instance for the concurrency test).

