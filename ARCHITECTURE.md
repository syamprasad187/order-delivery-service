# Architecture

One Spring Boot application, one PostgreSQL database and one Redis server. PostgreSQL holds everything that must not be
lost. Redis holds only live rider positions, rate limit counters and messages between servers.

```mermaid
flowchart LR
    Customer & Restaurant & Rider -->|REST + JWT| App[Spring Boot application]
    Provider[Payment provider] -->|signed webhook| App
    App -->|live events, SSE| Customer
    App <-->|orders, offers, queue| PG[(PostgreSQL)]
    App <-->|positions, pub/sub| Redis[(Redis)]
    Worker[Dispatch worker, inside the application] <--> PG
    Worker -->|nearest riders| Redis
    App -->|function calls| Gemini[Gemini API]
```

## Code structure

Each feature is a package: `account`, `restaurant`, `rider`, `order`, `payment`, `dispatch`, `tracking`, `support` and
`evaluation`. Shared technical code is in `shared`. Inside a feature:

| Layer | Contains |
|---|---|
| `domain` | Business rules and repository interfaces, without database or web code |
| `application` | Use cases and transactions |
| `infrastructure` | PostgreSQL, Redis and Gemini |
| `web` | Controllers and JSON |

`order` does not know about `dispatch` or `tracking`. It publishes events, and they react to them.

## Data model

```mermaid
erDiagram
    accounts ||--o| restaurants : "is a"
    accounts ||--o| riders : "is a"
    accounts ||--o{ orders : places
    restaurants ||--o{ orders : prepares
    riders |o--o{ orders : delivers
    orders ||--|{ order_items : contains
    orders ||--|{ order_status_history : records
    orders ||--o{ payment_events : "paid by"
    orders ||--o{ offers : "offered as"
    riders ||--o{ offers : receives
    orders ||--o| dispatch_queue : "waits in"
```

The database enforces the most important rules itself:

| Rule | Enforced by |
|---|---|
| A repeated request creates one order | Unique `(customer_id, idempotency_key)` |
| A payment event is processed once | Primary key on the provider's event id |
| An order has one live offer | Partial unique index on `offers` |
| A rider never exceeds their capacity | Check on `riders.slots_in_use` |
| An unpaid order is never accepted | Check on `orders` |

## Order lifecycle

```mermaid
stateDiagram-v2
    [*] --> PLACED
    PLACED --> ACCEPTED: payment webhook
    ACCEPTED --> READY: restaurant
    READY --> PICKED_UP: assigned rider
    PICKED_UP --> DELIVERED: assigned rider
    PLACED --> CANCELLED
    ACCEPTED --> CANCELLED
    READY --> CANCELLED
```

## Dispatch

1. The change to `READY` and the entry in `dispatch_queue` are one transaction, so no ready order is missed.
2. The worker claims an order with `FOR UPDATE SKIP LOCKED`. Several workers can run without taking the same order.
3. It asks Redis for online riders within 5 km and picks one with a free slot. Riders who were offered this order less
   often come first, then the nearest.
4. One `UPDATE ... WHERE slots_in_use < capacity` reserves the slot, and a 30-second offer is created.
5. Without an answer, the offer expires, the slot is freed and the next rider is asked.

**No double assignment:** dispatching, accepting and cancelling all lock the order row first, so they never overlap.
The unique index on live offers is a second barrier.

**Late accept:** the database clock decides whether an offer has expired, so all servers agree. A late accept gets
`409 OFFER_EXPIRED`, even if the worker has not cleaned up the offer yet.

**Crash safety:** a claimed order becomes due again after 5 seconds if its worker disappears.

## Rider positions

A position report is one Redis script and never touches PostgreSQL: it stores the position and the time, and announces
the move. Only the latest position is kept. Riders who were silent for 60 seconds are ignored and removed.

10,000 riders reporting every 5 seconds are 2,000 reports per second. The application servers scale out first, and Redis
can then be split by city, because dispatch only searches near a restaurant.

## Live tracking and ETA

Clients receive the full state with every event, so a lost event does no harm. Redis pub/sub informs every server about
changes, and all streams are refreshed every 15 seconds in any case.

The ETA is the remaining preparation (15 minutes from payment) plus the remaining distance × 1.3 at 25 km/h.

## Payments

The signature is an HMAC-SHA256 over the timestamp and the raw body, compared in constant time. Timestamps more than
5 minutes away are rejected. A repeated event answers 200 and changes nothing.

## AI support

Gemini can only call read-only functions that return what the asking customer may see. Its first reply has to be a
function call. The status and delay reasons in the response always come from the database, and an answer is discarded when
no order was looked up. If Gemini is slow or unavailable, the customer gets the same facts from a template.

Delay reasons are rules, not AI, so the operations team can rely on them at `GET /api/support/delays`.

## Rate limiting

Support questions are limited per user, because each one uses the shared AI quota. Failed logins are limited per email,
which slows down password guessing. The counters are in Redis, so they hold across servers. Orders and rider positions
are not limited, because heavy traffic there is normal.

## Trade-offs

| Decision | Reason | Cost |
|---|---|---|
| Queue in PostgreSQL instead of RabbitMQ or Kafka | Commits together with the order, and nothing extra to run | Polls every 0.5 seconds; a broker suits far higher volumes |
| One application instead of microservices | One transaction covers an order and its offer; simple to run | Parts cannot be scaled separately |
| Server-Sent Events instead of WebSockets | Updates only flow to the client, and browsers reconnect by themselves | Browsers must send the token in the URL |
| Straight-line distance instead of a routing service | Free and fast | The ETA ignores traffic and real roads |
| Redis without persistence | Positions are only useful for a minute and return within seconds | Riders are briefly offline after a Redis restart |
| 24-hour tokens without revocation | Simple, and no lookup per request | A stolen token works until it expires |
