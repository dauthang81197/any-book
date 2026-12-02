---
title: 'DevOps: CI/CD, Docker and PostgreSQL deploy'
type: chore
ticket: '6.1'
created: '2026-12-02'
status: built
baseline_revision: 'f184230bd7be1b9a9c217a0aeeb0a9a557a0bcfb'
route: full
route_source: auto
risk: medium
review: self
review_source: auto
lenses_ran: []
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** The app only runs locally on a file-based H2 database; nothing builds, tests, packages or deploys it automatically.

**Approach:** GitHub Actions for CI and release, two Docker images, a Compose stack with PostgreSQL, SSH deploy to a Linux host, and a nightly `pg_dump`. Product behaviour does not change.

## Boundaries & Constraints

**Always:** Secrets only via GitHub secrets and a server `.env`; R2 bucket stays private; Google SSO only; no JPA column named `day`; config from environment variables; H2 remains the default profile for local dev and tests, PostgreSQL is the `prod` profile.

**Never:** Migrate existing H2 data (decision: fresh PostgreSQL). No Kubernetes or managed cloud. No TLS inside the stack: the host reverse proxy terminates it. Domain and server stay env vars, never hard-coded. No product feature or auth changes.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Fresh prod start | Empty PostgreSQL, `SPRING_PROFILES_ACTIVE=prod` | Flyway V1 creates `book` and `reading_log`; app healthy | Hibernate `validate` fails startup on schema drift |
| Restart | `compose down && up` | Data kept in the named volume | n/a |
| Bad deploy | New image fails healthcheck | Previous version keeps running | Deploy job exits non-zero |
| CI failure | Failing `mvn test` or `pnpm build` | Check fails | n/a |

</frozen-after-approval>

## Code Map

- `backend/pom.xml` -- Spring Boot 3.4.1, Java 21; H2 runtime dep only; add `postgresql`, `flyway-core`, `flyway-database-postgresql`, `spring-boot-starter-actuator` (health).
- `backend/src/main/resources/application.yml` -- H2 datasource, `ddl-auto: update`; set `spring.flyway.enabled: false` here.
- `backend/src/main/java/app/anybook/model/Book.java`, `ReadingLog.java` -- schema source for the V1 migration (IDENTITY ids, `objectKey` unique, `(bookId, readOn)` unique, `notes` length 20000). Do not change.
- `backend/src/main/java/app/anybook/config/SecurityConfig.java` -- `/api/**` authenticated, `anyRequest` permitted (health endpoint works); logout at `/api/logout`; OAuth paths `/oauth2`, `/login`. Do not change.
- `frontend/vite.config.ts` -- dev proxy `/api`, `/oauth2`, `/login`; nginx must mirror these.
- `.env.example`, `README.md` -- document new variables and the runbook.

## Tasks & Acceptance

**Execution:**
- [x] `backend/pom.xml`, `backend/src/main/resources/application.yml` -- add dependencies; Flyway off by default
- [x] `backend/src/main/resources/application-prod.yml` -- PostgreSQL datasource from `SPRING_DATASOURCE_*`, Flyway on, `ddl-auto: validate`, actuator health exposed
- [x] `backend/src/main/resources/db/migration/V1__init.sql` -- baseline schema matching the entities
- [x] `backend/Dockerfile`, `backend/.dockerignore` -- multi-stage Maven build, JRE 21, non-root user
- [x] `frontend/Dockerfile`, `frontend/nginx.conf`, `frontend/.dockerignore` -- Node 22 + pnpm build, nginx with SPA fallback and proxy of `/api`, `/oauth2`, `/login` to `backend:8080` with forwarded headers
- [x] `docker-compose.yml` -- `db` (postgres 16, volume, healthcheck), `backend`, `frontend`; images from `${IMAGE_PREFIX}` and `${TAG}`; backend healthcheck
- [x] `.github/workflows/ci.yml` -- parallel `backend` (`mvn test`) and `frontend` (`pnpm build`) jobs on push and pull request
- [x] `.github/workflows/release.yml` -- after green CI on `main`: build and push both images to GHCR (`sha` and `latest`), then SSH deploy with rollback on failed health check
- [x] `deploy/backup.sh`, `deploy/deploy.sh` -- `pg_dump` with 7-day retention for cron; server-side pull, up, healthcheck, rollback
- [x] `.env.example`, `README.md` -- new variables, GitHub secrets list, first-time server setup, deploy, rollback, restore

**Acceptance Criteria:**
- Given a push to `main`, when the workflows run, then CI is green and images are published to GHCR.
- Given `docker compose up -d` with a filled `.env`, when the stack is healthy, then the SPA loads on the frontend port, `/api/me` answers through nginx, and login redirects return to the same origin.
- Given the stack runs against PostgreSQL, when `compose down && up` runs, then rows survive.
- Given a failing healthcheck after deploy, when `deploy.sh` finishes, then the previous tag is running and the job fails.
- Given `deploy/backup.sh`, when it runs twice, then dated dumps exist and ones older than 7 days are removed.

## Implementation Notes

- Verified locally: `mvn package`, `pnpm build`, `docker compose up` on PostgreSQL 16 (Flyway V1 + Hibernate `validate` pass), SPA and `/api/me` through nginx, OAuth redirect_uri same-origin, rows survive `down && up`, `backup.sh` dump contains data, `actionlint` clean.
- Not verified (needs server, domain, secrets): real GHCR push, SSH deploy, rollback path of `deploy.sh`, Google login on the production domain.
- `ci.yml` is also `workflow_call` so `release.yml` gates on it; on `main` CI therefore runs twice (push trigger plus the call).
- Backend Dockerfile has no `go-offline` step (flaky); uses a BuildKit Maven cache mount.
- Other uncommitted changes in the tree (SecurityConfig, TranslateService, frontend pages, `backend/src/test`) are not part of this story and were left out of the commit.

## Plan Change Log

## Review Triage Log

Quick review done inline (no subagent was authorized); no findings that block. Residual: duplicate CI run on `main` (low, accepted); GHCR token passed on the SSH command line is short-lived (low, accepted).

## Design Notes

- Flyway only in `prod`: keeps the zero-config local H2 flow from `AGENTS.md` intact. Hibernate `validate` makes entity/SQL drift fail loudly.
- `forward-headers-strategy: framework` is already set, so OAuth redirect URIs come out right behind nginx and the host proxy when both pass `X-Forwarded-*`.
- Deploy job pins the new tag in the server `.env` (`TAG=<sha>`), keeping the old value for rollback.

## Verification

**Commands:**
- `cd backend && mvn -q package -DskipTests` -- expected: builds, jar in `target/`
- `cd frontend && pnpm build` -- expected: exit 0
- `docker compose build` -- expected: both images build
- `docker compose up -d && docker compose ps` -- expected: `db`, `backend`, `frontend` healthy
- `curl -s localhost:${FRONTEND_PORT}/api/me` -- expected: JSON from backend via nginx
- `actionlint .github/workflows/*.yml` -- expected: no errors (if installed)

**Manual checks (if no CLI):**
- Real SSH deploy, GHCR push and Google login on the production domain need the server, domain and secrets: a person verifies them.
