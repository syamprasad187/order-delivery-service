# Order Delivery Service

Backend for order delivery, rider dispatch and live tracking, built for the **Tomato Live** problem statement.

**Stack:** Java 21, Spring Boot, PostgreSQL, Redis

## Run locally

Requires JDK 21 and Docker.

1. Copy `.env.example` to `.env` and set your own passwords.
2. Start PostgreSQL and Redis: `docker compose up -d`
3. Start the application: `./mvnw spring-boot:run`

| URL | Purpose |
|---|---|
| http://localhost:8080/docs | API documentation |
| http://localhost:8080/actuator/health | Health check |

## Test

`./mvnw verify` runs the tests against temporary PostgreSQL and Redis containers.
