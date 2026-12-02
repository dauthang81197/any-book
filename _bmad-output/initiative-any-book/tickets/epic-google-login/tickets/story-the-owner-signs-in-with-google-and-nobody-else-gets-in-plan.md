---
title: 'The owner signs in with Google and nobody else gets in'
type: feature
ticket: '1'
created: '2026-12-02'
status: built
baseline_revision: 'NO_VCS'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Google sign-in works but a refused email lands on Spring's default `/login?error` page, an expired session leaves the app stuck on a broken screen, and no backend test guards the allow-list or the 401s.

**Approach:** Redirect login failures to the app with a flag the login screen turns into "Email này không được phép", make the API client send the app back to the login screen on any 401, and add backend tests for the allow-list, the 401s, `/api/me`, sign out and the failure redirect.

## Boundaries & Constraints

**Always:** Google SSO stays the only login (C1). Secrets only from env vars (C4). The app is opened at `http://localhost:5173` through the Vite proxy, so the session stays same-origin. `/api/me` stays public.

**Never:** No password or local accounts. No test change needing real Google credentials or network. Do not touch book, reader, dashboard or translate behavior (stories 2.1–5.1).

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Allowed email | Email in `ALLOWED_EMAILS` (any case) | Signed in, library shows | — |
| Other email | Email not listed, null, or list empty | Login refused, redirect to `{frontendUrl}/?login_error=1`, login screen shows the message | No session created |
| Anonymous API | No session, `/api/books`, `/api/dashboard`, `/api/translate` | 401 | — |
| Anonymous `/api/me` | No session | 200 `{authenticated:false}` | — |
| Sign out | Signed in, `POST /api/logout` | 204, then `/api/books` 401, login screen | — |
| Expired session | App open, an API call returns 401 | App returns to login screen | No blank or error page |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/app/anybook/config/SecurityConfig.java` -- filter chain and the allow-list lambda; add failure handler; extract the allow-list check into a package-private static method so it can be unit tested without Google.
- `backend/src/main/java/app/anybook/config/AppProps.java` -- `allowedEmailList()` (lower-cases, trims, empty = nobody); reuse as is.
- `backend/src/main/resources/application.yml` -- H2 file URL and OAuth placeholders; do not change, tests override.
- `backend/src/main/java/app/anybook/config/R2Config.java` -- builds S3 beans from props at startup; tests set dummy values, no network.
- `backend/src/test/java/app/anybook/` -- does not exist; create.
- `backend/pom.xml` -- already has `spring-boot-starter-test`; add `spring-security-test` (test scope, version managed by the parent).
- `frontend/src/api.ts` -- `req()` throws `ApiError` on non-OK; add 401 handling here (skip `/me`).
- `frontend/src/App.tsx` -- `me` state, login screen, logout; add the `login_error` message and the expired-session listener.
- `frontend/src/index.css` -- `.error` class already exists; reuse for the message.

## Tasks & Acceptance

**Execution:**
- [x] `backend/pom.xml` -- add `spring-security-test` test dependency -- MockMvc with security.
- [x] `backend/src/main/java/app/anybook/config/SecurityConfig.java` -- add `.failureHandler` on `oauth2Login` redirecting to `props.frontendUrl() + "/?login_error=1"`; move the allow-list decision to a static `isAllowed(String email, AppProps props)` used by the user service -- friendly refusal and testability.
- [x] `backend/src/test/resources/application.yml` -- in-memory H2, dummy R2 values (`account-id: test`, keys, bucket), dummy Google client id/secret, `allowed-emails: owner@example.com` -- tests run with no env vars or network.
- [x] `backend/src/test/java/app/anybook/config/SecurityConfigTest.java` -- `@SpringBootTest` + `@AutoConfigureMockMvc`: 401 on `/api/books`, `/api/dashboard`, `POST /api/translate`; `/api/me` 200 unauthenticated; `isAllowed` for listed, other-case, unlisted, null and empty-list emails; failure handler redirects to the `login_error` URL; logout returns 204 and the session no longer authenticates (use `oidcLogin()` post-processor).
- [x] `frontend/src/api.ts` -- on a 401 from any path except `/me`, `window.dispatchEvent(new Event('auth-expired'))` before throwing -- single place for expiry.
- [x] `frontend/src/App.tsx` -- listen for `auth-expired` and set unauthenticated; on first load read `login_error` from `location.search`, show `<p className="error">Email này không được phép</p>` on the login screen and strip the query with `history.replaceState` -- criteria 2 and 5.

**Acceptance Criteria:**
- Given an email not in `ALLOWED_EMAILS` (or an empty list), when Google sign-in finishes, then the login screen shows "Email này không được phép" and `/api/books` is still 401.
- Given no session, when `/api/books`, `/api/dashboard` or `/api/translate` is called, then each returns 401 and `/api/me` returns `authenticated:false`.
- Given a signed-in owner, when they sign out, then the login screen shows and `/api/books` returns 401.
- Given the app open and the session ended, when an API call returns 401, then the app shows the login screen.
- Given `cd backend && mvn test`, then the new tests pass.

## Implementation Notes

## Plan Change Log

## Review Triage Log

Pass 1 (quick): 0 high, 1 medium, 1 low patched, 2 rejected.

| Verdict | Route | Finding and evidence |
|---|---|---|
| medium | patch | Test `application.yml` shadowed the main one, so Flyway ran V1 migration on in-memory H2 alongside Hibernate. Confirmed in test log; added `flyway.enabled: false` and `open-in-view: false`; log now shows no Flyway run. |
| low | patch | Logout test only proved an invalidated session gives 401. Now asserts the session is authenticated before logout and anonymous after. |
| low | rejected | Every OAuth failure (not only a refused email) shows "Email này không được phép". Real but rare (Google error, state mismatch) and a fix needs a new error-code branch; plan specifies one flag. |
| false | rejected | `auth-expired` also fires for `/logout` and background progress calls. Matches the plan; extra `setMe` calls happen only when already unauthenticated and are harmless. |

## Design Notes

A plain DOM event keeps `api.ts` free of React: `App` is the only listener.

```ts
if (res.status === 401 && path !== '/me') window.dispatchEvent(new Event('auth-expired'))
```

The failure redirect goes to the frontend origin (`app.frontend-url`), not a relative path, because the backend answers on :8080 while the owner is on :5173.

## Verification

**Commands:**
- `cd backend && mvn -q test` -- expected: BUILD SUCCESS, new tests pass
- `cd frontend && pnpm build` -- expected: `tsc -b` and vite build succeed
- `cd frontend && pnpm lint` -- expected: no new errors

**Manual checks (the owner, needs real Google credentials per README):**
- Sign in with an allowed email: the library shows and the top bar shows the email.
- Sign in with an unlisted email: back on the login screen with "Email này không được phép".
- Click "Đăng xuất": the login screen shows; reload keeps it.
- After signing in, restart the backend (session lost) and click "Thư viện" or reload data: the app returns to the login screen.
