---
title: 'The owner reads a PDF and resumes where they stopped'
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

**Problem:** The reader already renders pages, saves progress and marks books finished, but the server rules behind it (page clamping, status changes, the one-hour cap per save, the daily reading log) have no tests, and the browser behavior has never been checked end to end.

**Approach:** Add backend tests for the progress endpoint and the resume position, and give the owner a manual checklist for the browser-only criteria. Change production code only where a test or the manual check exposes a defect.

## Boundaries & Constraints

**Always:** Page text stays selectable so translation works (epic-translate-selection). The dashboard numbers come from the same saved progress (epic-progress-dashboard). The PDF reaches the browser only through the signed URL (C3). Tests need no network or real R2.

**Never:** No bookmarks, search, two-page view or notes-panel changes. No change to library or delete rules (story 2.1). Do not loosen clamping or the one-hour cap to make a test pass.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Resume position | Book with last page 7 | `GET /api/books/{id}` returns last page 7 | — |
| Normal save | Page 5 of 10, 30 s, book at page 1 | Last page 5, time +30 s, status READING, last-read time set, today's log has 30 s and 4 pages | — |
| Second save same day | Another save later today | Same log row grows; one row per book per day | — |
| Time cap | 99999 s, or a negative value | +3600 s at most per save; negative adds 0 | — |
| Page beyond end | Page 99 of 10 | Last page 10, status FINISHED | — |
| Page below start | Page 0 or less | Last page 1 | — |
| Last page | Page equals total | Status FINISHED | — |
| Total unknown | Total 0 in the request | Book's stored total is used for clamping | — |
| Other owner | Progress on another owner's book | 404, book unchanged | — |
| Load failure | File URL fails or object missing | Error message and "← Thư viện" link | Manual check |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/app/anybook/web/BookController.java` -- `PUT /api/books/{id}/progress` (clamps page to 1..total, caps seconds 0..3600, one `ReadingLog` per book per day, FINISHED when last page reached) and `GET /api/books/{id}`. Do not change unless a test fails.
- `backend/src/main/java/app/anybook/model/Book.java`, `ReadingLog.java` -- seed and assert through public fields.
- `backend/src/main/java/app/anybook/repo/BookRepo.java`, `ReadingLogRepo.java` -- `findByBookIdAndReadOn` returns the day's row.
- `backend/src/test/java/app/anybook/web/BookLibraryTest.java` -- pattern to copy: `@SpringBootTest`, MockMvc, `oidcLogin()`, `@MockitoBean R2Service`, repo cleanup in `@BeforeEach`.
- `frontend/src/pages/Reader.tsx` -- progress flush (page change after 800 ms, every 20 s, on tab hide and leave), visible-tab seconds, page and zoom controls (0.6–3), error view with "← Thư viện". Read-only unless the manual check finds a defect.

## Tasks & Acceptance

**Execution:**
- [x] `backend/src/test/java/app/anybook/web/ReadingProgressTest.java` -- one test per matrix row from "Resume position" to "Other owner"; seed books via `BookRepo`, assert `Book` and `ReadingLog` through the repos -- locks criteria 1, 3, 4, 5, 8.
- [x] `backend/src/main/java/app/anybook/web/BookController.java` -- only if a test shows a defect, make the smallest fix and note it under Implementation Notes -- keep behavior otherwise.

**Acceptance Criteria:**
- Given page 5 of a 10-page book, when progress saves, then the book resumes at page 5, shows reading, and today's log holds the time and pages.
- Given a save of more than an hour or a negative time, then at most 3600 s and never a decrease is recorded.
- Given a page past the end or below the start, then the page is clamped, and reaching the last page marks the book finished.
- Given another owner's book, then progress returns 404 and the book is unchanged.
- Given `cd backend && mvn test`, then all tests pass.

## Implementation Notes

## Plan Change Log

## Review Triage Log

Pass 1 (quick): 1 low patched, 1 rejected.

| Verdict | Route | Finding and evidence |
|---|---|---|
| low | patch | Page-below-start test seeded at page 1, so it could not catch the page being ignored or pages read going negative. Now seeds page 5, expects 1, and asserts `pagesRead` stays 0. |
| low | rejected | Time-cap test does not assert `pagesRead` on the negative-time save. Not required by the plan; the normal and second-save tests already cover the log's pages. |

## Design Notes

Existing behavior kept as is and not locked by a test: reopening a finished book and moving to an earlier page sets it back to reading (so it is undeletable until marked done again), and merely opening a not-started book makes it reading once progress saves (Assumption in story 2.1).

## Verification

**Commands:**
- `cd backend && mvn test` -- expected: BUILD SUCCESS, all tests pass (including the earlier suites)
- `cd frontend && pnpm build` -- expected: `tsc -b` and vite build succeed

**Manual checks (the owner, with a real book in the library):**
- Open a book: it shows the last page read, and the page box reads that page of the total.
- Use the arrow buttons, the page box, keyboard arrows or PageUp/PageDown and the zoom buttons: pages stay within 1..last, zoom within 60%–300%.
- Turn pages, leave to the library: the card shows the new page; reopen and it resumes there.
- Hide the tab for about a minute, come back, then check the Tiến độ page: that minute is not counted.
- Go to the last page: the library shows "Đã đọc xong" and "Xóa" is enabled.
- Break the link (for example stop the backend, or delete the object in R2) and open the book: an error and a "← Thư viện" link show.
