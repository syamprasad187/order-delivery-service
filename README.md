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

## Known limitations

- Item prices come from the order request, because the brief defines no menu. A real system would look them up.
- The webhook secret in `.env.example` is public for the automated tests. Real payments need a private one.

## Test

`./mvnw verify` runs the tests against temporary PostgreSQL and Redis containers.
