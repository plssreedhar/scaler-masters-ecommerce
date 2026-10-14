Scaffold the microservice `$ARGUMENTS` following CLAUDE.md.

1. Enter plan mode. Read CLAUDE.md, docs/prd-scoped.md and docs/services/ for already-built services.
2. Propose: entities + Flyway schema, endpoints (method, path, request/response DTOs), Kafka events produced/consumed, test plan. Wait for my approval.
3. Create the Maven module under services/$ARGUMENTS with its own pom (parent = root pom), add it to root <modules>.
4. Implement layer by layer (domain → repository → service → controller → events), with tests at each layer.
5. Run `mvn -pl services/$ARGUMENTS -am verify` until green.
6. Write docs/services/$ARGUMENTS.md (endpoints table, Mermaid class diagram, Mermaid ER diagram, decisions).
7. Append to docs/ai-usage-log.md and tick docs/progress.md.
8. Propose a commit message.
