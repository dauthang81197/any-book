---
id: 6
type: epic
title: "The app builds, ships and runs reliably"
parent: initiative-any-book
covers: []
sources: []
companions: []
after: []
refined: false
risk: medium
---

# The app builds, ships and runs reliably

## Description

Today the app only runs locally (`mvn spring-boot:run`, `pnpm dev`) on an H2 file database. This epic, owned by the DevOps side, adds CI, Docker images, PostgreSQL and a Linux deploy. It changes no product behaviour.

## Outcome

A push to `main` is built and tested automatically, and the same images run on a Linux server against PostgreSQL.

## Constraints

- Never commit secrets (Google OAuth, R2 keys, DB password): GitHub Actions secrets and server env files only.
- The R2 bucket stays private; login stays Google SSO only.
- Do not name a JPA column `day`.
