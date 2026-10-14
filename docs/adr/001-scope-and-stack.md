# ADR 001: Scope and technology stack

**Status:** Accepted — 2026-10-14

## Context
18 days to deliver working microservices + a 40-page report, solo, alongside a full-time job.

## Decision
Java 21 + Spring Boot 3.5 microservices, MySQL (db-per-service), Redis, Kafka, Spring Cloud Gateway,
Docker Compose locally, AWS EC2 + RDS for deployment. Cut Kong, MongoDB, Elasticsearch, SES to stretch goals.

## Consequences
+ Single language/framework, fast iteration with Claude Code
+ Kafka-based choreography saga still demonstrates distributed-systems concepts
− Search quality lower than Elasticsearch; documented as limitation/improvement
