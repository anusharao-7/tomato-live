# Tomato Live — System Architecture

## 1. Overview

Tomato Live is a modular Spring Boot application for food-order processing, asynchronous rider dispatch, payment webhook handling, and live order tracking.

The system uses PostgreSQL for persistent application data and Redis for rider location and supporting real-time operations.

## 2. High-Level Architecture

```mermaid
flowchart TD
    Customer[Customer Frontend]
    Restaurant[Restaurant Actor]
    Rider[Rider Actor]
    API[Spring Boot REST API]

    Auth[Authentication and Authorization]
    Orders[Order Management]
    Dispatch[Dispatch Module]
    Location[Rider Location Module]
    Payment[Payment Webhook Module]
    Support[Order Support Module]
    Outbox[Dispatch Outbox and Workers]
    SSE[SSE Tracking Endpoint]

    DB[(PostgreSQL)]
    Redis[(Redis)]
    
    Customer --> API
    Restaurant --> API
    Rider --> API

    API --> Auth
    API --> Orders
    API --> Location
    API --> Payment
    API --> Support
    API --> SSE

    Orders --> DB
    Payment --> DB
    Support --> DB
    Dispatch --> DB
    Orders --> Outbox
    Outbox --> Dispatch
    Location --> Redis
    Dispatch --> Redis
    SSE --> DB
    SSE --> Redis
```

## 3. Main Components

### 3.1 Authentication and Authorization

- Customer registration and login.
- JWT-based authentication.
- Role-based access control.
- Protected API endpoints.

### 3.2 Order Management

Responsible for:

- Creating orders.
- Retrieving order details.
- Handling idempotency keys.
- Validating legal order status transitions.
- Persisting order information.

The order lifecycle includes:

`PLACED → ACCEPTED → READY → PICKED_UP → DELIVERED`

### 3.3 Rider Location

Riders submit location updates through the location API.

The backend:

- Receives latitude and longitude.
- Updates the rider's location in Redis GEO.
- Uses location freshness checks when considering rider availability.

### 3.4 Asynchronous Dispatch

Dispatch work is processed outside the order creation HTTP request.

The dispatch workflow uses an outbox-based background processing approach.

Background workers handle:

- Pending dispatch work.
- Rider offer generation.
- Offer expiration.
- Retry processing.
- Rider capacity and reservation safeguards.

### 3.5 Rider Offer Management

Riders can retrieve their offers and accept an offer.

The backend manages offer state and checks rider capacity to prevent over-allocation.

### 3.6 Order Tracking

The tracking endpoint uses Server-Sent Events (SSE).

It can send:

- An initial order snapshot.
- Available recent rider-location information.
- Subsequent order and tracking events.

Continuous production rider-location streaming remains subject to end-to-end verification.

### 3.7 Payment Webhook

The payment module:

- Validates HMAC-SHA256 signatures.
- Checks webhook timestamps.
- Prevents duplicate event processing.
- Validates payment amounts.
- Updates payment state.

### 3.8 Customer Support

The support endpoint retrieves order and payment information to answer customer questions.

The current implementation uses deterministic, rule-based responses rather than an external LLM integration.

## 4. Data and Infrastructure

| Component | Technology | Responsibility |
|---|---|---|
| Backend | Java 21, Spring Boot | API and business logic |
| Persistent storage | PostgreSQL | Orders, users, payments and related data |
| Location/cache | Redis | Rider geospatial information |
| API documentation | OpenAPI / Swagger | API discovery and testing |
| Containerization | Docker | Application packaging |
| Backend hosting | Render | API deployment |
| Database hosting | Neon | Managed PostgreSQL |
| Redis hosting | Upstash | Managed Redis |
| Frontend hosting | Vercel | Web application |

## 5. Important Design Decisions

### Asynchronous processing

Dispatch processing is separated from the customer-facing order request so that dispatch work does not need to complete before the API responds.

### Idempotency

Order creation uses an idempotency key to protect against duplicate requests.

### Rider capacity management

Offer reservation and active-load tracking help prevent riders from exceeding their configured capacity.

### Payment security

Webhook signatures are verified before processing payment events.

### Real-time updates

SSE provides a server-to-client event stream without requiring continuous client polling.

## 6. Deployment Architecture

```text
Browser
   |
   v
Vercel Frontend
   |
   v
Render Spring Boot API
   |                  |
   v                  v
Neon PostgreSQL    Upstash Redis
```

Production services use environment variables for connection settings and secrets.

## 7. Known Limitations

- Production rider offer generation and acceptance are not yet verified end-to-end.
- Continuous production rider-location streaming is not yet verified.
- Continuous ETA recalculation is not yet verified.
- Dedicated concurrency and load-simulation testing remains incomplete.
- The support module is rule-based and does not currently call an external AI model.

These limitations are documented separately from verified functionality.
