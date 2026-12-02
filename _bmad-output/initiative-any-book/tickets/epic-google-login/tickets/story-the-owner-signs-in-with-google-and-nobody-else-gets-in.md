---
id: 1
type: story
title: "The owner signs in with Google and nobody else gets in"
parent: epic-google-login
covers: [R1]
after: []
refined: true
hitl: true
risk: medium
---

# The owner signs in with Google and nobody else gets in

## Description

The owner signs in with Google, other emails are refused with a visible message, and signing out or an expired session returns to the login screen. A person provides Google OAuth credentials (see README) and signs in once in a browser.

## Requirements

1. **Allowed email signs in** (R1)
   **Given** the owner's Google email is in `ALLOWED_EMAILS`
   **When** they click "Đăng nhập với Google" at `http://localhost:5173`
   **Then** they land on the library
   **And** their email shows in the top bar.

2. **Other email is refused** (R1)
   **Given** a Google email that is not in `ALLOWED_EMAILS`, or `ALLOWED_EMAILS` is empty
   **When** they finish Google sign-in
   **Then** they return to the app's login screen with the message "Email này không được phép"
   **And** `/api/books` still returns 401 for them.

3. **Anonymous API access is blocked** (R1)
   **Given** no signed-in session
   **When** a client calls `/api/books`, `/api/dashboard` or `/api/translate`
   **Then** each returns 401
   **And** `/api/me` returns `authenticated: false`.

4. **Sign out** (R1)
   **Given** the owner is signed in
   **When** they click "Đăng xuất"
   **Then** the login screen shows
   **And** `/api/books` returns 401.

5. **Expired session** (R1)
   **Given** the owner is using the app and their session has ended
   **When** an API call returns 401
   **Then** the app returns to the login screen, not a blank or error page.

6. **Guarded by tests** (R1)
   **Given** `cd backend && mvn test`
   **When** it runs
   **Then** tests for criteria 2 and 3 (allow-list including the empty list, 401 on `/api/**`) exist and pass.

## Boundaries

- Must not change: Google SSO stays the only login; no password or local accounts (C1).
- Must not change: the Vite proxy keeps the login session same-origin; the app is opened at `http://localhost:5173`.

## References

- parent — _bmad-output/initiative-any-book/tickets/epic-google-login/epic-google-login.md, Requirements R1
- setup — README.md, "Chuẩn bị" (Google OAuth)

## Notes

- Human step: the owner provides Google OAuth credentials as env vars (never committed, C4) and signs in once to verify criteria 1, 2 and 4.
- Risk medium: login guards every other capability. Check beyond the criteria: the refusal path also leaves no session cookie that `/api/me` treats as authenticated.
