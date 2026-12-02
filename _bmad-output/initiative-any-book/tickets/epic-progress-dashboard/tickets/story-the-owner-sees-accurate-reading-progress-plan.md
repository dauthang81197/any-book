---
title: 'The owner sees accurate reading progress'
type: feature
ticket: '1'
created: '2026-12-02'
status: built
baseline_revision: 'NO_VCS'
route: full
route_source: auto
risk: low
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** The dashboard shows book counts, total time and 30 days of activity, but if loading fails it shows "Đang tải…" forever, an empty library gives no explanation, and no test proves the totals, the 30-day window or the separation between accounts.

**Approach:** Add backend tests for the dashboard figures, and make the dashboard page show a visible error when loading fails and a short "no reading data yet" message when there is none.

## Boundaries & Constraints

**Always:** The numbers come from the progress the reader saves; the dashboard never writes progress. Nothing here exposes storage keys (C3). Tests need no network or real R2.

**Never:** No goals, streaks, exports, or charts beyond the existing 30-day daily bars. Do not change how progress is recorded (story 3.1) or the time zone handling (server and browser are assumed to share one).

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Counts | 3 books: reading, finished, not started | Total 3, reading 1, finished 1 | — |
| Time and daily | Logs of 60 s and 120 s on two days; book times 60 and 120 | Total time 180 s; daily rows carry each day's seconds and pages | — |
| Window | Logs 29 days ago and 30 days ago | The 29-days-ago row is included, the 30-days-ago row is not | — |
| Two owners | Each has books and logs | Each sees only their own numbers | — |
| No data | No books, or no reading yet | Zeros and the message "Chưa có dữ liệu đọc"; no error | — |
| Load failure | The dashboard or books request fails | A visible message "Không tải được tiến độ" | Not an endless "Đang tải…" |
| Anonymous | No session | 401 | Covered in story 1.1 |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/app/anybook/web/BookController.java` -- `GET /api/dashboard`: counts by status, `totalSeconds` summed from books, `daily` from logs since today minus 29 days. Do not change unless a test fails.
- `backend/src/main/java/app/anybook/repo/ReadingLogRepo.java` -- `findByOwnerEmailAndReadOnGreaterThanEqualOrderByReadOn`.
- `backend/src/test/java/app/anybook/web/ReadingProgressTest.java` -- pattern to copy: `@SpringBootTest`, MockMvc, `oidcLogin()`, `@MockitoBean R2Service`, repo cleanup, seeding helpers.
- `frontend/src/pages/Dashboard.tsx` -- loads `api.dashboard()` and `api.books()` separately with no error handling; renders stats, bars and table. Reuse `.error` and `.muted` classes from `frontend/src/index.css`.
- `frontend/src/api.ts` -- `api.dashboard`, `api.books`, `ApiError`; no change.

## Tasks & Acceptance

**Execution:**
- [x] `backend/src/test/java/app/anybook/web/DashboardTest.java` -- one test per matrix row from "Counts" to "Two owners" plus the empty case (zeros, empty `daily`) -- locks criteria 1, 2, 3, 5, 6.
- [x] `frontend/src/pages/Dashboard.tsx` -- load both requests together, show `<p className="error">Không tải được tiến độ</p>` when either fails, and a `<p className="muted">Chưa có dữ liệu đọc</p>` when there are no books or no recorded reading -- criteria 3 and 4.

**Acceptance Criteria:**
- Given 3 books (reading, finished, not started), then the dashboard returns 3 books, 1 reading and 1 finished.
- Given reading saved today, then total time and today's daily row include it.
- Given logs 29 and 30 days old, then only the 29-day-old one is in the daily list.
- Given two owners, then each sees only their own numbers.
- Given no books or no reading, then zeros and "Chưa có dữ liệu đọc" show, not an error.
- Given the request fails, then "Không tải được tiến độ" shows.
- Given `cd backend && mvn test` and `cd frontend && pnpm build`, then both succeed.

## Implementation Notes

## Plan Change Log

## Review Triage Log

Pass 1 (quick): 0 patched, 5 rejected.

| Verdict | Route | Finding and evidence |
|---|---|---|
| low | rejected | Books with time only outside the 30-day window show no "no data" message. Matches the plan's Design Note (no daily rows and zero total time); the message would be wrong for an owner who did read, since totals show that time. |
| false | rejected | `className="center error"` differs from the plan's `error`. Harmless: `.center` matches the existing loading line's layout. |
| false | rejected | Build and test success "not shown in the diff". Both commands were run: `mvn test` 32 pass, `pnpm build` ok, no lint warnings in `Dashboard.tsx`. |
| low | rejected | Load-failure and empty-state UI have no automated test. The plan asks for backend tests plus a manual check; the project has no frontend test setup. |
| false | rejected | Midnight flakiness from `LocalDate.now()` in tests: negligible and matches the controller. |

## Design Notes

"No reading yet" means no daily rows and zero total time, so a library of unopened books also shows the message while the zero counts still render. Combining both requests in one `Promise.all` gives a single failure path.

```tsx
Promise.all([api.dashboard(), api.books()]).then(([d, b]) => { setData(d); setBooks(b) }).catch(() => setFailed(true))
```

## Verification

**Commands:**
- `cd backend && mvn test` -- expected: BUILD SUCCESS, all tests pass (including earlier suites)
- `cd frontend && pnpm build` -- expected: `tsc -b` and vite build succeed
- `cd frontend && pnpm lint` -- expected: no new warnings in `Dashboard.tsx`

**Manual checks (the owner):**
- With reading saved today, open "Tiến độ": totals include it, today's bar is raised, and hovering shows the day's time and pages; the book's row matches the library card.
- With a new empty account or library, the page shows zeros and "Chưa có dữ liệu đọc".
- Stop the backend and open the page: "Không tải được tiến độ" shows.
