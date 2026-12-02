---
id: 1
type: story
title: "The owner imports, browses and deletes PDFs safely"
parent: epic-library
covers: [R2]
after: ["1.1"]
refined: true
hitl: true
risk: medium
---

# The owner imports, browses and deletes PDFs safely

## Description

The owner imports PDFs into private R2 storage, sees only their own books, and deletes books that are not being read. A person provides R2 credentials and bucket CORS (see README).

## Requirements

1. **Import a PDF** (R2)
   **Given** R2 is configured and the owner is signed in
   **When** they pick a PDF with "+ Import PDF"
   **Then** the book appears in the library with its file name as title, its page count and status "Chưa đọc"
   **And** the file is stored in the private bucket.

2. **Unreadable file is rejected** (R2)
   **Given** a file that is not a readable PDF
   **When** the owner imports it
   **Then** an error message shows
   **And** no book is added.

3. **Failed upload is visible** (R2)
   **Given** the upload to storage fails (for example bucket CORS is wrong)
   **When** the owner imports a PDF
   **Then** an error message names the failure
   **And** no book is added, and registering an object that was never uploaded is refused with 400.

4. **Books are private to their owner** (R2)
   **Given** two allowed accounts each import a book
   **When** each opens the library
   **Then** each sees only their own books
   **And** requesting the other account's book by id returns 404.

5. **Reading book cannot be deleted (C2)** (R2)
   **Given** a book with status "Đang đọc"
   **When** the owner looks at its card or calls `DELETE /api/books/{id}`
   **Then** the "Xóa" button is disabled with a tooltip, and the API returns 409
   **And** the book remains in the library.

6. **Not-reading book can be deleted** (R2)
   **Given** a book that is "Chưa đọc" or "Đã đọc xong", or a reading book the owner marks with "Đã xong"
   **When** the owner confirms "Xóa"
   **Then** the book disappears from the library
   **And** its file is removed from the bucket and its reading history is removed.

7. **Files only through signed URLs (C3)** (R2)
   **Given** a book in the library
   **When** the app asks for its file
   **Then** it receives a short-lived signed URL (30 minutes)
   **And** a request for the object without a signature is refused, and no R2 key appears in the built frontend.

8. **Guarded by tests** (R2)
   **Given** `cd backend && mvn test` with storage stubbed
   **When** it runs
   **Then** tests for criteria 4, 5 and 6 exist and pass
   **And** criterion 3's refusal of a missing object is covered.

## Boundaries

- Must not change: books with status READING stay undeletable (C2); the bucket stays private (C3).
- Out: formats other than PDF, bulk import, folders or tags, renaming books.

## References

- parent — _bmad-output/initiative-any-book/tickets/epic-library/epic-library.md, Requirements R2
- setup — README.md, "Chuẩn bị" (R2 bucket and CORS)

## Notes

- Human step: the owner creates the private R2 bucket, sets CORS and exports R2 env vars (never committed, C4) so criteria 1, 3 and 7 can be checked live.
- Assumption: opening a book in the reader makes it "Đang đọc" (progress is saved on leaving), so it becomes undeletable until marked done; this is existing behavior and is kept.
- Assumption: no size limit on imports in this version.
- Risk medium: deletion is irreversible. Check beyond the criteria: a failed storage delete does not leave a database row pointing at a missing file, or the reverse, without the owner seeing an error.
