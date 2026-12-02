---
id: 1
type: story
title: "The owner reads a PDF and resumes where they stopped"
parent: epic-pdf-reader
covers: [R3]
after: ["2.1"]
refined: true
hitl: false
risk: low
---

# The owner reads a PDF and resumes where they stopped

## Description

The owner opens a book, turns pages and zooms, and the app remembers the last page read, the reading time and when the book is finished.

## Requirements

1. **Opens at the last page read** (R3)
   **Given** a book whose last page read is 7
   **When** the owner opens it
   **Then** page 7 shows
   **And** the page box reads 7 of the book's page count.

2. **Page and zoom controls** (R3)
   **Given** a book is open
   **When** the owner uses the arrow buttons, the page box, the keyboard arrows or PageUp/PageDown, and the zoom buttons
   **Then** the page changes accordingly, never below 1 or above the last page
   **And** zoom stays between 60% and 300% of the base size.

3. **Progress is saved** (R3)
   **Given** the owner turns pages and then leaves the reader, closes the tab, or waits 20 seconds
   **When** they return to the library and reopen the book
   **Then** the library card shows the new page and percentage
   **And** the book reopens at that page and shows "Đang đọc".

4. **Reading time counts only while visible** (R3)
   **Given** the reader tab is hidden for 60 seconds
   **When** progress next saves
   **Then** those 60 seconds are not added to the book's reading time
   **And** a single save adds at most one hour.

5. **Finishing a book** (R3)
   **Given** the owner reaches the last page
   **When** progress saves
   **Then** the book shows "Đã đọc xong"
   **And** its "Xóa" button becomes enabled.

6. **Load failure is visible** (R3)
   **Given** the book's file cannot be loaded (expired link or missing object)
   **When** the owner opens it
   **Then** an error message shows
   **And** a "← Thư viện" link leads back.

7. **PDF comes through a signed URL (C3)** (R3)
   **Given** a book is opened
   **When** the reader loads the file
   **Then** it uses only the short-lived signed URL from the API
   **And** no R2 key appears in the built frontend.

8. **Guarded by tests** (R3)
   **Given** `cd backend && mvn test`
   **When** it runs
   **Then** tests exist and pass for page clamping to the book's page count, status changes to reading and finished, the one-hour cap per save, and the daily reading log update

## Boundaries

- Must not change: the page text stays selectable so translation works (epic-translate-selection); the dashboard numbers come from the same saved progress (epic-progress-dashboard).
- Out: bookmarks, search in book, two-page view, notes editing polish (the existing Markdown notes panel is left as is).

## References

- parent — _bmad-output/initiative-any-book/tickets/epic-pdf-reader/epic-pdf-reader.md, Requirements R3


## Notes

- Assumption: the existing notes panel (Markdown) stays as is and is not verified by this story, since no requirement covers it.
- Assumption: zoom level is not remembered between visits.
