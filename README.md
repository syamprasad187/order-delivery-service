# Order Delivery Service

Backend for order delivery, rider dispatch and live tracking, built for the **Tomato Live** problem statement.

**Stack:** Java 21, Spring Boot, PostgreSQL, Redis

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

Created at startup when `DEMO_ACCOUNTS_ENABLED=true`. All of them use the password set in `DEMO_ACCOUNTS_PASSWORD`.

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

Railway builds the `Dockerfile` on every merge to `master`. The project has three services:

| Service | Source | Disk |
|---|---|---|
| Application | This repository, health check on `/actuator/health` | None |
| PostgreSQL | Railway database | One volume |
| Redis | `redis:8-alpine` image | None, because it only holds live rider locations |

The application needs the variables listed in `.env.example`.

## Known limitations

- Item prices come from the order request, because the brief defines no menu. A real system would look them up.
- `delivery_location` is optional, because the brief does not list it. A real system would require it.
- A rider who accepts an order and then goes silent keeps it. Before pickup, the restaurant can only cancel the order.
- The webhook secret in `.env.example` is public for the automated tests. Real payments need a private one.

## Test

`./mvnw verify` runs the tests against temporary PostgreSQL and Redis containers.
