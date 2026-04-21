# Banking & Payments API Platform

A production-grade fintech API platform replicating core Plaid/Razorpay capabilities. Built with real financial-industry standards: double-entry bookkeeping, Saga distributed transactions, idempotency, reactive non-blocking I/O, and full observability.

## Tech Stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring WebFlux (reactive), Spring Data R2DBC |
| Messaging | Apache Kafka (Saga orchestration) |
| Databases | PostgreSQL 16 (ACID ledger), Redis 7 (idempotency, rate limiting) |
| Resilience | Resilience4j circuit breaker |
| Observability | OpenTelemetry → Jaeger, Prometheus, Grafana |
| Frontend | React 18, TypeScript, Vite, React Query, Recharts, Tailwind CSS |
| Infrastructure | Docker Compose (local), GitHub Actions (CI) |

## Architecture

```
┌─────────────┐     HTTP      ┌──────────────────────────────────────────┐
│  React      │ ◄──────────► │  Spring WebFlux API  (:8080)             │
│  Dashboard  │              │                                          │
│  (:3000)    │              │  Idempotency Filter → Rate Limit Filter  │
└─────────────┘              │  ↓                                       │
                             │  AccountController  TransferController   │
                             │  ↓                  ↓                   │
                             │  LedgerService      TransferService      │
                             │  (double-entry)     (Saga kickoff)       │
                             └──────────┬───────────────┬──────────────┘
                                        │               │
                              ┌─────────▼──┐    ┌───────▼───────┐
                              │ PostgreSQL  │    │     Kafka     │
                              │ (R2DBC)    │    │  Saga Topics  │
                              └────────────┘    └───────┬───────┘
                                                        │
                              ┌─────────────────────────▼─────────────┐
                              │         TransferSagaOrchestrator       │
                              │                                        │
                              │  1. debit-source  → ledger DEBIT      │
                              │  2. credit-dest   → payment rail (CB) │
                              │  3. notify-webhook → webhook POST      │
                              │  4. debit-reversed → compensation      │
                              └────────────────────────────────────────┘
```

### Financial Engineering Rules
- **No stored balance** — always computed from `ledger_entries` (`SUM(CREDIT) - SUM(DEBIT)`)
- **BIGINT amounts only** — paise/cents, never `FLOAT` or `DECIMAL`
- **Double-entry** — every transfer creates exactly 2 ledger rows atomically
- **Idempotency** — 24h Redis TTL; duplicate `Idempotency-Key` returns cached response
- **Saga compensation** — if credit fails, `debit-reversed` event credits source back

---

## Prerequisites

- Docker + Docker Compose
- Java 21 JDK
- Node.js 20+
- Maven 3.9+

---

## Setup & Run

### 1. Start all infrastructure

```bash
docker compose up -d
```

Waits for Postgres, Redis, Kafka, Jaeger, Prometheus, and Grafana to be healthy.

### 2. Start the API service

```bash
cd api-service
mvn spring-boot:run
```

Flyway runs migrations automatically on startup. API is ready at `http://localhost:8080`.

### 3. Start the frontend

```bash
cd frontend
npm install
npm run dev
```

Dashboard is available at `http://localhost:3000`.

---

## Access Points

| Service | URL | Credentials |
|---|---|---|
| React Dashboard | http://localhost:3000 | — |
| API (Swagger / direct) | http://localhost:8080/api/v1 | `X-API-Key: demo-key` |
| Grafana | http://localhost:3001 | admin / admin |
| Jaeger UI | http://localhost:16686 | — |
| Prometheus | http://localhost:9090 | — |
| Kafka UI | http://localhost:8090 | — |

---

## API Reference

### Accounts

```bash
# Create account
curl -X POST http://localhost:8080/api/v1/accounts \
  -H "Content-Type: application/json" \
  -H "X-API-Key: demo-key" \
  -d '{"ownerName": "Alice Kumar", "currency": "INR"}'

# List all accounts (with computed balances)
curl http://localhost:8080/api/v1/accounts -H "X-API-Key: demo-key"

# Get single account
curl http://localhost:8080/api/v1/accounts/{id} -H "X-API-Key: demo-key"
```

### Transfers

```bash
# Initiate transfer (Idempotency-Key required)
curl -X POST http://localhost:8080/api/v1/transfers \
  -H "Content-Type: application/json" \
  -H "X-API-Key: demo-key" \
  -H "Idempotency-Key: $(uuidgen)" \
  -d '{
    "sourceAccountId": "<uuid>",
    "destinationAccountId": "<uuid>",
    "amountPaise": 50000,
    "currency": "INR"
  }'

# Get transfer status
curl http://localhost:8080/api/v1/transfers/{id} -H "X-API-Key: demo-key"
```

### Ledger

```bash
# Get account balance (computed from ledger)
curl http://localhost:8080/api/v1/ledger/accounts/{id}/balance -H "X-API-Key: demo-key"

# Get ledger entries for account
curl http://localhost:8080/api/v1/ledger/accounts/{id}/entries -H "X-API-Key: demo-key"
```

---

## Transfer Saga Flow

```
POST /transfers
      │
      ▼
[PENDING] ──► Kafka: transfer.debit-source
                      │
                      ▼
              [PROCESSING] + ledger DEBIT on source
                      │
                      ▼
              Kafka: transfer.credit-destination
                      │
                      ├── SUCCESS ──► [COMPLETED] + Kafka: transfer.notify-webhook
                      │
                      └── FAILURE ──► [FAILED] + Kafka: transfer.debit-reversed
                                                         │
                                                         ▼
                                                 [REVERSED] + ledger CREDIT on source
```

---

## Observability

### Distributed Tracing (Jaeger)
Every HTTP request and Kafka message is traced end-to-end. Open http://localhost:16686, select service `payments-api`, and inspect Transfer Saga spans.

### Metrics (Grafana)
Pre-built dashboard at http://localhost:3001 shows:
- HTTP request rate and P50/P95 latency
- Circuit breaker state for the payment rail
- JVM heap memory usage

### Health & Metrics Endpoints
```
GET /actuator/health
GET /actuator/prometheus
GET /actuator/circuitbreakers
```

---

## Running Tests

```bash
cd api-service
mvn test
```

Unit tests use Mockito. Integration tests use Testcontainers (Postgres + Kafka spin up automatically — no local install needed).

---

## Project Structure

```
banking-payments-platform/
├── docker-compose.yml          # All infrastructure services
├── api-service/
│   └── src/main/java/com/payments/
│       ├── account/            # Account CRUD + balance-from-ledger
│       ├── transfer/           # Transfer initiation + Saga orchestration
│       │   └── saga/           # Kafka listeners, circuit breaker, compensation
│       ├── ledger/             # Double-entry bookkeeping engine
│       ├── idempotency/        # Redis-backed idempotency WebFilter
│       ├── ratelimit/          # Token bucket rate limiter (Redis Lua)
│       ├── webhook/            # Outbound webhook delivery
│       └── config/             # R2DBC, Redis, Kafka, Flyway, Resilience4j
├── frontend/
│   └── src/
│       ├── pages/              # Dashboard, Accounts, Transactions
│       ├── components/         # TransferModal
│       └── api/                # Typed API client
├── monitoring/
│   ├── prometheus/prometheus.yml
│   └── grafana/
│       ├── datasources/        # Prometheus + Jaeger datasources
│       └── dashboards/         # Pre-built payments dashboard (JSON)
└── .github/workflows/ci.yml    # CI: test + build on push
```
