# Tomato Live — Order Dispatch & Live Tracking Backend

A Spring Boot backend for food-order management, asynchronous rider dispatch, order tracking, payment webhook processing, and customer order support.

**Live application:** https://tomato-live-frontend-7dc3.vercel.app/  
**Backend API:** https://tomato-live-api-eu2i.onrender.com  
**API documentation:** https://tomato-live-api-eu2i.onrender.com/docs  
**Health check:** https://tomato-live-api-eu2i.onrender.com/actuator/health

## Tech Stack

- Java 21
- Spring Boot
- Spring Security and JWT authentication
- Spring Data JPA / Hibernate
- PostgreSQL
- Redis
- Server-Sent Events (SSE)
- Maven
- Docker
- Render (backend deployment)
- Neon PostgreSQL
- Upstash Redis
- Vercel (frontend deployment)

## Core Features

- Customer registration and login with JWT authentication.
- Role-based authorization.
- Order creation with idempotency-key handling.
- Order lifecycle and status transition management.
- Rider location ingestion and Redis geospatial storage.
- Asynchronous dispatch processing using an outbox-based worker.
- Rider offer generation, expiry, and acceptance logic.
- Rider capacity and reservation safeguards.
- Real-time order event streaming using SSE.
- Payment webhook signature verification and duplicate-event protection.
- Customer order support using order and payment information.
- OpenAPI documentation.

## API Endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/auth/register` | Register a customer |
| POST | `/api/auth/login` | Authenticate a user |
| POST | `/api/orders` | Create an order |
| GET | `/api/orders/{id}` | Retrieve an order |
| POST | `/api/orders/{id}/status` | Update order status |
| GET | `/api/orders/{id}/track` | Stream order tracking events |
| POST | `/api/riders` | Create a rider |
| POST | `/api/riders/{id}/location` | Update rider location |
| GET | `/api/riders/{id}/offers` | Retrieve rider offers |
| POST | `/api/riders/{id}/offers/{offerId}/accept` | Accept a rider offer |
| POST | `/api/payments/webhook` | Process payment webhook |
| POST | `/api/support/ask` | Ask about an order |
| POST | `/api/eval/actors` | Create evaluation actors |

See the live Swagger documentation at `/docs` for request and response schemas.

## Architecture Overview

The application uses a modular Spring Boot backend.

1. **Authentication:** JWT-based authentication and role-based access control.
2. **Order management:** Creates orders, handles idempotency, and validates status transitions.
3. **Rider management:** Receives rider location updates and tracks rider availability.
4. **Dispatch:** Background workers process dispatch tasks, manage offers, and handle expiry/retry.
5. **Tracking:** SSE streams order updates to connected clients.
6. **Payments:** Validates webhook signatures and processes payment events.
7. **Support:** Provides order-related answers based on stored order and payment information.

Dispatch processing is separated from the order HTTP request flow.

## Local Development

### Prerequisites

- Java 21
- Docker Desktop
- Git
- Maven Wrapper included in this repository

### Start dependencies

```powershell
docker compose up -d
```

### Run the backend

```powershell
.\mvnw.cmd spring-boot:run
```

The local API is available at:

`http://localhost:8081`

### Run tests

```powershell
.\mvnw.cmd test
```

### Build the application

```powershell
.\mvnw.cmd clean package
```

## Environment Configuration

Configure database, Redis, authentication, and webhook settings using environment variables.

Refer to `.env.example` for the required variable names.

Never commit actual passwords, JWT secrets, database connection strings containing credentials, or private tokens.

## Deployment

- Backend: Render using Docker.
- Database: Neon PostgreSQL.
- Redis: Upstash Redis with TLS.
- Frontend: Vercel.

The Render free instance may sleep when inactive, so the first request after inactivity can take longer.

## Verification Status

### Verified

- Backend health endpoint.
- OpenAPI documentation.
- Customer registration and login.
- Production order creation and retrieval.
- Production payment webhook test.
- Restaurant status progression through `PLACED`, `ACCEPTED`, and `READY`.
- Customer order page and status timeline.
- Customer support response for the current order state.
- Local Maven test execution.
- Frontend production build.

### Partially verified / remaining work

- Production rider offer generation and acceptance have not been verified end-to-end.
- Production live rider location streaming has not been verified end-to-end.
- Continuous ETA updates have not been verified.
- Dedicated concurrency/race-condition tests and large-scale load simulation remain to be completed.
- Additional bonus features require separate verification.

## Security Notes

- Authentication uses JWT.
- Payment webhook requests use HMAC-SHA256 signature validation.
- Sensitive configuration is supplied through environment variables.
- Evaluation-only functionality should be controlled using `APP_EVAL_ENABLED`.

## Project Status

This is a working prototype built for an AI-powered food-order dispatch and tracking challenge. The verification status above distinguishes tested functionality from features that still need end-to-end validation.


## Test Login and Evaluation

### Customer login
- Register a customer using `POST /api/auth/register`.
- Authenticate using `POST /api/auth/login`.
- Use the returned JWT as a Bearer token for protected customer endpoints.

### Evaluation actors
- Evaluation actor creation is available through `POST /api/eval/actors`.
- Set `APP_EVAL_ENABLED=true` on the deployment when evaluation access is required.
- The endpoint returns rider, restaurant, and customer IDs and tokens for testing.
- Use the returned tokens with the corresponding role-specific endpoints.

No production passwords or JWT tokens are committed to this repository.

## AI Usage Log

AI tools, including ChatGPT, were used as development assistance during this project.

Areas where AI assistance was used:
- Architecture planning and technical design discussions.
- Spring Boot implementation guidance and code generation.
- Debugging build errors, API issues, and deployment configuration.
- Generating API testing commands and troubleshooting responses.
- Documentation preparation and code explanation.

The developer configured the project, executed commands, deployed the services, tested application flows, and reviewed implementation results.

Known incomplete features and unverified production behavior are explicitly documented rather than presented as completed.
