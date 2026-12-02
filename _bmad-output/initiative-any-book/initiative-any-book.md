---
id: any-book
type: initiative
title: "The owner keeps a personal PDF library, reads it in the browser, tracks progress and translates selected text to Vietnamese"
sources: [_bmad-output/brainstorm-any-book-reading-app/ideas.md, AGENTS.md]
companions: []
after: []
risk: medium
---

# any-book

## Description

A single-user web app: Google sign-in, a library of imported PDFs, an in-browser reader, a progress dashboard, and translate-on-select. The code already implements all five capabilities but has no tests and no end-to-end proof; this initiative verifies each one against the criteria below, fixes gaps, and locks behavior with automated tests.

## Outcome

The owner can rely on any-book for daily PDF reading: every capability works end to end on `http://localhost:5173` and is guarded by tests.

## Requirements

- R1: The owner signs in with Google SSO; only emails in `ALLOWED_EMAILS` get in; sign out works.
- R2: The owner imports PDFs, browses the library, and deletes books that are not being read.
- R3: The owner reads a PDF in the browser and resumes at the last page read.
- R4: The owner sees reading progress (books, time, daily activity) on a dashboard.
- R5: Selecting text in the reader shows a Vietnamese translation in a floating box next to the selection.

## Constraints

- C1: Google SSO only; no password or local-account auth.
- C2: A book with status `READING` is not deletable: the API returns 409 and the UI disables the button.
- C3: The R2 bucket is private; files reach the browser only through short-lived signed URLs; no R2 keys in frontend code.
- C4: Secrets (Google OAuth client secret, R2 keys) come from environment variables and are never committed.

## Done when

- Each epic's `Done when` checks pass on a live run at `http://localhost:5173`.
- `mvn test` and `pnpm build` both pass.
- A UI action that the API refuses (409, 401, failed translation) shows the owner a visible message, never a silent failure.

## Boundaries

- Out: personal vocabulary list (tap-a-word-to-save), formats other than PDF (no Markdown or EPUB reading), password or other login methods, multi-user features.
- Tracer path: sign in, import a PDF, open it, read a few pages, select a sentence and see its translation, then see the day's reading on the dashboard.

## References

- brainstorm — _bmad-output/brainstorm-any-book-reading-app/ideas.md
- project rules — AGENTS.md, README.md

## Notes

- Decision: 2026-12-02 — keep five epics, framed as verify-and-harden because the code already exists.
- Decision: 2026-12-02 — PDF only; vocabulary list out of scope.
- Decision: 2026-12-02 — the owner delegated review of epics 2–5; each has one story and its defaults are listed as Assumption lines in that story.
- Assumption: "Hover to translate" in `AGENTS.md` means select-to-translate, as the brainstorm decided.
