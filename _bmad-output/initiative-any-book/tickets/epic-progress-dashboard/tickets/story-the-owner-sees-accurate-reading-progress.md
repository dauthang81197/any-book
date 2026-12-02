---
id: 1
type: story
title: "The owner sees accurate reading progress"
parent: epic-progress-dashboard
covers: [R4]
after: ["3.1"]
refined: true
hitl: false
risk: low
---

# The owner sees accurate reading progress

## Description

The dashboard shows book counts, total reading time and the last 30 days of activity, matching what the reader recorded, and says so plainly when there is nothing yet or loading fails.

## Requirements

1. **Book counts match the library** (R4)
   **Given** a library with 3 books: one reading, one finished, one not started
   **When** the owner opens the dashboard
   **Then** it shows 3 books, 1 reading and 1 finished

2. **Reading is reflected** (R4)
   **Given** the owner has just read for a known time and pages in the reader
   **When** they open the dashboard
   **Then** total time includes that session, today's bar is raised, and its tooltip shows that day's time and pages
   **And** the book's row shows the same page and total as the library card.

3. **Empty state** (R4)
   **Given** no books or no reading yet
   **When** the owner opens the dashboard
   **Then** zeros and a short message that there is no reading data yet show, not an error

4. **Failure is visible** (R4)
   **Given** the dashboard request fails
   **When** the owner opens it
   **Then** an error message shows instead of an endless "Đang tải…"

5. **Only the owner's data** (R4)
   **Given** two allowed accounts with different reading
   **When** each opens the dashboard
   **Then** each sees only their own numbers

6. **Guarded by tests** (R4)
   **Given** `cd backend && mvn test`
   **When** it runs
   **Then** tests exist and pass for the totals, the 30-day window (older days excluded) and separation between accounts

## Boundaries

- Must not change: the numbers come from the progress the reader saves; the dashboard never writes progress.
- Out: goals, streaks, charts beyond the 30-day daily bars, exporting data.

## References

- parent — _bmad-output/initiative-any-book/tickets/epic-progress-dashboard/epic-progress-dashboard.md, Requirements R4


## Notes

- Assumption: the server and the owner's browser share a time zone, so "today" is the same day in both; a time-zone fix is out of scope.
- Assumption: the 30-day window stays as is.
