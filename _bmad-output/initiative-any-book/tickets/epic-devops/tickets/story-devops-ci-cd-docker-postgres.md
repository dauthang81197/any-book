---
id: 1
type: story
title: "DevOps: CI/CD, Docker and PostgreSQL deploy"
parent: epic-devops
covers: []
after: []
refined: false
hitl: true
risk: medium
---

# DevOps: CI/CD, Docker and PostgreSQL deploy

## Description

Build and test on every push with GitHub Actions, package backend and frontend as Docker images, move the database from H2 to PostgreSQL, and deploy to a Linux server with Docker Compose. A person provides the server, domain, and GitHub secrets.

## Requirements

1. **CI on push and pull request**
   **Given** a push or PR to `main`
   **When** the GitHub Actions workflow runs
   **Then** it runs `mvn test` (Java 21) and `pnpm build` (Node 22, pnpm cache) in parallel jobs
   **And** a failing job fails the check.

2. **Backend image**
   **Given** `backend/Dockerfile` (multi-stage, JRE 21, non-root user)
   **When** `docker build` runs
   **Then** the image starts Spring Boot on 8080 with config only from environment variables
   **And** it contains no secrets.

3. **Frontend image**
   **Given** `frontend/Dockerfile` (build with Node 22, serve with nginx)
   **When** the container runs
   **Then** it serves the SPA with history fallback and proxies `/api` and the OAuth paths to the backend, so login stays same-origin.

4. **PostgreSQL instead of H2**
   **Given** the `postgres` JDBC driver and `SPRING_DATASOURCE_*` environment variables
   **When** the backend starts against PostgreSQL
   **Then** all tables are created and the existing flows work (import, read, progress, dashboard)
   **And** H2 stays only for local dev and tests; `ddl-auto: update` is replaced by Flyway migrations for the PostgreSQL profile.

5. **Compose stack**
   **Given** `docker-compose.yml` with `db` (postgres, named volume, healthcheck), `backend`, `frontend`
   **When** `docker compose up -d` runs with a `.env` file
   **Then** the services start in dependency order
   **And** data survives `docker compose down && up`.

6. **Image publishing**
   **Given** a push to `main` with green CI
   **When** the release job runs
   **Then** both images are pushed to GHCR tagged with the commit SHA and `latest`, using `GITHUB_TOKEN`.

7. **Deploy to Linux**
   **Given** a Linux server (Docker, a deploy user, SSH key in GitHub secrets)
   **When** the deploy job runs after publishing
   **Then** it SSHes in, pulls the new tag and runs `docker compose up -d`
   **And** a failed healthcheck leaves the previous version running.

8. **Backup and runbook**
   **Given** the deployed stack
   **When** the nightly cron runs `pg_dump`
   **Then** a dated dump is kept (7 days retained)
   **And** `README.md` documents secrets, first-time server setup, deploy, rollback, and restore.

## Boundaries

- No change to product features, auth model, or R2 access rules.
- No Kubernetes, no managed cloud services beyond what is listed.
- TLS: reverse proxy (Caddy or nginx + certbot) on the host; choice left to the person.

## Open questions

- Which server and domain? Google OAuth redirect URI must be updated to the production domain.
- Keep existing H2 data or start fresh on PostgreSQL?
