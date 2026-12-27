# Order Delivery Service

Backend for order delivery, rider dispatch and live tracking, built for the **Tomato Live** problem statement.

**Stack:** Java 21, Spring Boot, PostgreSQL, Redis, Gemini

**Live API:** https://order-delivery-service-production.up.railway.app/docs

See [ARCHITECTURE.md](ARCHITECTURE.md) for the design, data model and trade-offs.

## Feature status

| | Feature | Status |
|---|---|---|
| M1 | Accounts, roles, validation and one error format | Done |
| M2 | Order lifecycle and idempotent order creation | Done |
| M3 | Rider positions, offline after 60 silent seconds | Done |
| M4 | Dispatch with 30-second offers, safe under parallel requests | Done |
| M5 | Live tracking with an updating ETA | Done |
| M6 | Signed, idempotent payment webhook | Done |
| M7 | AI support and delay reasons for operations | Done |
| Bonus | Rate limiting: 20 support questions per user and 10 failed logins per email each minute | Done |
| | Simulator, batching and surge handling | Not built |

## Run locally

Requires JDK 21 and Docker.

1. Copy `.env.example` to `.env`, set your own passwords and a random `JWT_SECRET` of at least 32 characters.
2. Start PostgreSQL and Redis: `docker compose up -d`
3. Start the application: `./mvnw spring-boot:run`

| URL | Purpose |
|---|---|
| http://localhost:8080/docs | API documentation |
| http://localhost:8080/actuator/health | Health check |

## Test logins

All of them use the same password. On the live API it is `demo@123`. Locally it is the value of
`DEMO_ACCOUNTS_PASSWORD`, and the accounts are created at startup when `DEMO_ACCOUNTS_ENABLED=true`.

| Role | Email |
|---|---|
| Customer | customer@demo.test |
| Restaurant | restaurant@demo.test |
| Rider | rider@demo.test |
| Admin | admin@demo.test |

## Try a payment

An order is accepted only after the payment provider confirms it. This script plays that role:

```powershell
.\scripts\send-payment.ps1 -OrderId <order id> -Amount <order total>
```

## Deliver an order

1. The restaurant sets a paid order to `READY`. A background worker offers it to the nearest online rider within 5 km.
2. The rider sends `POST /api/riders/{id}/location` every 5 seconds to stay online.
3. The rider reads `GET /api/riders/{id}/offers` and accepts within 30 seconds. Otherwise the next rider gets the offer.
4. The rider sets the order to `PICKED_UP` and then `DELIVERED`.

## Deploy

Railway builds the `Dockerfile` on every merge to `master`. The live system has three parts:

| Service | Source | Disk |
|---|---|---|
| Application | This repository, health check on `/actuator/health` | None |
| PostgreSQL | Supabase, in the same region | Managed |
| Redis | `redis:8-alpine` image | None, because it only holds live rider locations |

The application needs the variables listed in `.env.example`.

## Follow an order live

`GET /api/orders/{id}/track` is a stream of Server-Sent Events. Every event holds the full current state:

```
data:{"order_id":"...","status":"PICKED_UP","rider_id":"...","rider_location":{"lat":17.441,"lng":78.349},"eta_seconds":540,"estimated_delivery_at":"...","updated_at":"..."}
```

An event arrives at once, on every status change, on every rider position, and at least every 15 seconds. The stream
ends when the order is delivered or cancelled.

```bash
curl -N -H "Authorization: Bearer <token>" http://localhost:8080/api/orders/<order id>/track
```

Browsers cannot send headers with `EventSource`, so this path also accepts `?access_token=<token>`.

The estimate adds the remaining preparation time and the remaining distance at 25 km/h. It uses typical distances when
the rider or the delivery location is unknown.

## Ask the support assistant

```bash
curl -X POST http://localhost:8080/api/support/ask -H "Authorization: Bearer <token>" \
  -H "Content-Type: application/json" -d '{"question": "Why is my order late?", "order_id": "<order id>"}'
```

`order_id` is optional. The answer comes with a `report` from the database that holds the status and the delay reasons.
Set `GEMINI_API_KEY` to let Gemini word the answers. Admins can list all late orders with `GET /api/support/delays`.

## Known limitations

- Item prices come from the order request, because the brief defines no menu. A real system would look them up.
- Browsers have to send the login token in the tracking URL, where proxies may log it. A real system would issue a
  short-lived token for one order instead.
- `delivery_location` is optional, because the brief does not list it. A real system would require it.
- A rider who accepts an order and then goes silent keeps it. Before pickup, the restaurant can only cancel the order.
- The webhook secret in `.env.example` is public for the automated tests. Real payments need a private one.

## Test

`./mvnw verify` runs the tests against temporary PostgreSQL and Redis containers.

## AI usage log

I used Claude Code as a coding assistant. It generated most of the code, tests and documentation, working to my
requirements and rules.

**What I did**

- Chose the stack, scope and order of work, and built the mandatory features before any bonus
- Set the coding standards: SOLID, Clean Architecture, no unnecessary code or tests, and a review after every feature
- Tested the order, payment, dispatch and tracking flows by hand, and questioned behaviour I did not expect
- Decided which review findings and suggestions to accept, postpone or reject
- Managed the Git branches, pull requests and merges
- Set up and deployed the live system on Railway and Supabase

**What AI did**

- Generated code and tests, and reviewed each feature
- Ran load tests, which exposed a Redis connection problem and a database connection problem, both fixed before release
- Drafted the documentation

At runtime, the support assistant uses `gemini-3.5-flash-lite`, with `gemini-3.8-flash` as the backup.
