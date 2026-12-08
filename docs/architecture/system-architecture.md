# NEXORA System Architecture

## 1. Project Overview

NEXORA is an enterprise Project and Workforce
Management Platform.

It enables organizations to manage employees,
projects, tasks, approvals, documents and reports.

## 2. Architecture Style

Microservices Architecture.

## 3. Technology Stack

- Java 21
- Spring Boot
- Spring Cloud
- Maven
- Spring Security
- Spring Data JPA
- PostgreSQL
- Redis
- Apache Kafka
- Docker
- Jenkins
- Kubernetes
- AWS
- Prometheus
- Grafana

## 4. Core Microservices

1. API Gateway
2. Discovery Server
3. Identity Service
4. Organization Service
5. Employee Service
6. Project Service
7. Task Service
8. Notification Service
9. Document Service
10. Approval Service
11. Reporting Service
12. Audit Service

## 5. Communication

- REST for synchronous communication.
- Kafka for asynchronous communication.

## 6. Database Strategy

Each microservice owns its data and database.

No service directly accesses another service's database.

## 7. Security

- JWT authentication
- Role-Based Access Control
- Organization-level tenant isolation
- Secure service-to-service communication

## 8. Deployment

Each service will be independently containerized
and deployed.