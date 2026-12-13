# BidLedger — Real-Time Auction Bidding Engine

A concurrency-safe, single-item auction system built with Spring Boot, designed to demonstrate real backend engineering — optimistic locking, idempotency, scheduled state transitions, and real-time updates via WebSocket.

## Screenshots

### Live bid updates
An admin and a user bid on the same auction; both windows update without a page refresh.

![Live bid update across two browser windows](docs/screenshots/03-live-bid-update.gif)

### Login and registration
![Login and register page](docs/screenshots/01-login.png)

### Role-based views
Only admins see the form to create auctions.

| Admin | User |
|---|---|
| ![Admin auction list with create form](docs/screenshots/02-auction-list-admin.png) | ![User auction list](docs/screenshots/02b-auction-list-user.png) |

### Bid history
Every accepted bid is listed with the bidder, amount and time.

![Auction detail with bid history](docs/screenshots/04-bid-history.png)

### Bid validation

| Bid below the minimum increment | Highest bidder bidding again |
|---|---|
| ![Error for a bid that is too low](docs/screenshots/05a-bid-too-low.png) | ![Error for outbidding yourself](docs/screenshots/05b-self-outbid.png) |

### Concurrency test
`ConcurrentBiddingTest` passing (50 concurrent bidding threads).

![Concurrency test passing](docs/screenshots/06-concurrency-test.png)

### Running with Docker Compose
The app and PostgreSQL run as two containers.

![Docker Compose containers running](docs/screenshots/07-docker-compose.png)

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

  ## Architecture

```mermaid
flowchart TD
    Browser["Browser (HTML/JS)"]
    Filter["JwtAuthFilter (Spring Security)"]
    Controllers["Controllers: Auth, Auction, Bid"]
    BidService["BidService: idempotency check + retry loop"]
    BidTx["BidTransactionService: validate, update auction, insert bid (one transaction)"]
    Broadcast["BidBroadcastService"]
    Broker["STOMP broker /topic/auctions/{id}"]
    Repos["Spring Data JPA repositories"]
    DB[("PostgreSQL")]
    Sched["AuctionLifecycleScheduler (@Scheduled)"]

    Browser -->|"REST + JWT"| Filter --> Controllers
    Controllers --> BidService --> BidTx --> Repos --> DB
    BidService -->|"after commit"| Broadcast --> Broker -->|"live push"| Browser
    Sched --> Repos
```

**Layers:** controllers handle HTTP only, services hold the business rules and concurrency logic, repositories talk to PostgreSQL.

**How a bid is placed:**
1. Check the idempotency key. If it was already used, return the original bid.
2. `BidTransactionService` validates (auction active, amount at least highest + increment, not self-outbid), updates the auction and inserts the bid in one transaction.
3. The auction row has a `@Version` column. If another bid committed first, the update fails and `BidService` retries with fresh data (max 5 attempts, with backoff).
4. After a successful commit, the new highest bid is pushed to all subscribers of that auction over WebSocket.

**Data model:** `users`, `auctions` (has `version`, current highest bid and bidder), `bids` (append-only, unique `idempotency_key`).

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

