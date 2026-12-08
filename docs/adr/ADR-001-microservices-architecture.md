# ADR-001: Adopt Microservices Architecture

## Status
Accepted

## Context

NEXORA contains multiple business capabilities
that require independent development, deployment
and scaling.

## Decision

We will use Microservices Architecture.

Each service will have:

- Independent Spring Boot application
- Independent Maven build
- Independent database ownership
- Independent API contracts
- Independent deployment lifecycle
- Unit and integration tests

## Communication

REST will handle synchronous communication.

Apache Kafka will handle asynchronous
event-driven communication.

## Database Ownership

Each service owns its data.

Cross-service database access is prohibited.

## Consequences

Benefits:
- Independent deployment
- Independent scaling
- Clear business ownership
- Better fault isolation when properly designed

Trade-offs:
- Distributed transactions
- Network failures
- Eventual consistency
- Operational complexity