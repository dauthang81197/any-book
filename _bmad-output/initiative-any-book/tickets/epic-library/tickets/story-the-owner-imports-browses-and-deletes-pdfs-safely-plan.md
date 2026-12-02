---
title: 'The owner imports, browses and deletes PDFs safely'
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

**Problem:** Import, listing and deletion already work, but nothing proves that the READING delete guard (409), per-owner privacy, the removal of the stored file and the rejection of missing uploads hold, and nothing shows that no R2 key reaches the frontend.

**Approach:** Add backend tests that exercise the real controller, repositories and security with the storage service stubbed, and add a check that the built frontend carries no storage keys or endpoints. Change production code only where a test exposes a defect.

## Boundaries & Constraints

**Always:** Books with status READING are not deletable: API 409, UI button disabled (C2). The bucket stays private; the browser gets only signed URLs (C3). Tests need no network, env vars or real R2.

**Never:** No change to reader, dashboard or translate behavior (stories 3.1–5.1). No formats other than PDF, no bulk import, renaming, tags. Do not weaken the 409 or loosen ownership checks to make a test pass.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Register uploaded PDF | Key `books/<uuid>.pdf`, object exists | 201, book with owner email, status NOT_STARTED | — |
| Register bad key | Key not under `books/` or not `.pdf` | 400 | No book saved |
| Register missing object | Key valid, storage reports no object | 400 | No book saved |
| Upload URL | Signed-in owner | `objectKey` under `books/` ending `.pdf` and the signed URL | — |
| List own books | Two owners each with a book | Each sees only their own | — |
| Other owner's book | Get, file-url or delete by another owner's id | 404 | Book untouched |
| Delete READING | Status READING | 409, book stays, storage delete not called | UI shows the message |
| Delete not reading | Status NOT_STARTED or FINISHED | Success, row and its reading logs gone, storage delete called with its key | — |
| Mark done then delete | READING, then status FINISHED | Delete succeeds | — |
| Storage delete fails | Storage throws on delete | Error response, book and logs remain | UI shows an error |
| File URL | Owner's book | `{url}` is the signed URL from storage service | — |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/app/anybook/web/BookController.java` -- all routes under test: `/api/books`, `/upload-url`, `/{id}/file-url`, `/{id}/status`, `DELETE /{id}` (409 on READING; storage delete before DB delete inside `@Transactional`). Do not change unless a test fails.
- `backend/src/main/java/app/anybook/web/R2Service.java` -- stub with `@MockitoBean`; never hit real R2.
- `backend/src/main/java/app/anybook/repo/BookRepo.java`, `ReadingLogRepo.java` -- real repos on in-memory H2; use them to seed and assert.
- `backend/src/main/java/app/anybook/model/Book.java`, `ReadingLog.java` -- public fields; seed `status`, `ownerEmail`, `objectKey` (unique).
- `backend/src/test/java/app/anybook/config/SecurityConfigTest.java` -- pattern to copy: `@SpringBootTest`, `@AutoConfigureMockMvc`, `oidcLogin().idToken(t -> t.claim("email", ...))`.
- `backend/src/test/resources/application.yml` -- test config (Flyway off, in-memory H2); reuse.
- `frontend/src/pages/Library.tsx` -- UI guard (`locked` disables Xóa) and visible errors; read-only for the manual check and the secrets grep.

## Tasks & Acceptance

**Execution:**
- [x] `backend/src/test/java/app/anybook/web/BookLibraryTest.java` -- `@SpringBootTest` + MockMvc + `@MockitoBean R2Service`; clear both repos in `@BeforeEach`; one test per matrix row (use two owners `owner@example.com`, `other@example.com`) -- locks criteria 3–6, 8.
- [x] `backend/src/main/java/app/anybook/web/BookController.java` -- only if a test shows a defect, make the smallest fix and note it under Implementation Notes -- keep behavior otherwise.

**Acceptance Criteria:**
- Given a book with status READING, when `DELETE /api/books/{id}` is called, then 409 and the book remains.
- Given a NOT_STARTED, FINISHED or marked-done book, when it is deleted, then it and its reading logs are gone and its file was deleted by key.
- Given a register call for a missing object or a bad key, then 400 and no book is saved.
- Given two owners, then each lists only their own books and gets 404 for the other's id.
- Given `cd backend && mvn test`, then all tests pass.
- Given a built frontend, then it contains no R2 keys or storage endpoints.

## Implementation Notes

## Plan Change Log

## Review Triage Log

Pass 1 (quick): 2 medium patched, 3 rejected.

| Verdict | Route | Finding and evidence |
|---|---|---|
| medium | patch | Storage-delete-failure test swallowed any exception and did not check the call. Now asserts an error (5xx or thrown), `r2.delete` was called, and book and logs remain. |
| low | patch | Other-owner test did not check the book was unchanged. Now asserts its status is still FINISHED. |
| false | rejected | Frontend secrets check "not delivered": the Verification command was run (build ok, grep exit 1, no matches); a recorded run is the evidence, no code defect. |
| low | rejected | Reading-book test seeds no logs. Negligible: the 409 path returns before any deletion and storage delete is asserted not called. |
| false | rejected | Shared mock across loop iterations: each seeded `objectKey` is a fresh UUID, so `verify(r2).delete(key)` is unambiguous. |

## Design Notes

Stubbing only `R2Service` keeps real security, validation, JPA and transactions in play, which is where the guarantees live. Seed READING books directly through `BookRepo` rather than driving the reader.

## Verification

**Commands:**
- `cd backend && mvn test` -- expected: BUILD SUCCESS, all tests pass (including `SecurityConfigTest`)
- `cd frontend && pnpm build && grep -rIlE "R2_ACCESS_KEY|R2_SECRET_KEY|r2\.cloudflarestorage" src dist; test $? -eq 1` -- expected: no file matches (grep exits 1)

**Manual checks (the owner, needs R2 credentials and bucket CORS per README):**
- Import a real PDF: it appears with its file name, page count and "Chưa đọc".
- Import a non-PDF renamed `.pdf`: an error shows and nothing is added.
- Open a book, leave, return to the library: "Xóa" is disabled with a tooltip; click "Đã xong", then "Xóa" works and the object disappears from the bucket.
- Request the object URL without its signature (strip the query): the bucket refuses it.
