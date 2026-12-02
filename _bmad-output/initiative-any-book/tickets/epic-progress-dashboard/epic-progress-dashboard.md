---
id: 4
type: epic
title: "The owner sees reading progress"
parent: initiative-any-book
covers: [R4]
sources: []
companions: []
after: []
refined: false
risk: medium
---

# The owner sees reading progress

## Description

The dashboard and /api/dashboard already exist. This epic proves the numbers match what the reader recorded.

## Outcome

The owner sees at a glance how much they have read.

## Done when

- After reading in the reader, the dashboard shows updated totals and today's activity.
- With no books, the dashboard shows an empty state, not an error.
- Backend tests cover the aggregates and daily log.

## Boundaries

- Out: goals, streaks, and charts beyond the current daily view.

## References

- parent — _bmad-output/initiative-any-book/initiative-any-book.md, Requirements R4
