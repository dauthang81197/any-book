---
id: 1
type: epic
title: "The owner signs in with Google"
parent: initiative-any-book
covers: [R1]
sources: []
companions: []
after: []
refined: true
risk: medium
---

# The owner signs in with Google

## Description

Google SSO login already exists (SecurityConfig, /api/me, login screen). This epic proves it and guards it with tests.

## Outcome

The owner gets into the app with Google and nobody else does.

## Requirements

- R1 (parent R1): The owner signs in with Google SSO; only emails in `ALLOWED_EMAILS` get in; a refused email sees a visible message; sign out and an expired session return to the login screen.

## Constraints

- C1 (parent C1): Google SSO only; no password or local-account auth.
- C4 (parent C4): Google OAuth secrets come from environment variables and are never committed.

## Done when

- A signed-in allowed email reaches the library; a non-allowed email is refused with a visible message.
- Signing out returns to the login screen and /api calls return 401.
- Backend tests cover the allow-list and the unauthenticated 401.

## Boundaries

- Out: password or local accounts. Must not change: the Vite proxy keeps login same-origin.

## References

- parent — _bmad-output/initiative-any-book/initiative-any-book.md, Requirements R1
