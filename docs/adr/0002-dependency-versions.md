# ADR-0002: Pinned platform versions (Java 17 baseline)

- **Status:** Replaced by [ADR-0012](0012-versions-december-2026.md)
- **Date:** 2026-10-19

## Context

The implementation environment provides **JDK 17** (and JDK 11 as the default `JAVA_HOME`,
which cannot run Spring Boot 3). Spring Boot 3.3.x is the current, well-supported line.
We want reproducible builds and a path to JDK 21 without rewriting anything.

## Decision

- Target **Java 17** as the language/baseline, pinned in the parent POM.
- Use **Spring Boot 3.3.5** and **Spring Cloud 2023.0.5** (compatible with Boot 3.3).
- Use **springdoc-openapi 2.6.0** for OpenAPI/Swagger UI.
- Add an opt-in **`jdk21` Maven profile** that re-targets bytecode/compiler to 21 so the
  project builds unchanged on newer JDKs.
- Integration tests use **Testcontainers** (BOM-managed by Spring Boot).

## Consequences

- Builds are reproducible and runnable on the available JDK 17.
- No source changes are needed to move to JDK 21 later; only the profile is used.
- Version bumps are deliberate and centralized in `pom.xml`.
