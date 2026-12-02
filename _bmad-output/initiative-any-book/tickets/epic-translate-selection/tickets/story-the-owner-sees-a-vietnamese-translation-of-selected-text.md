---
id: 1
type: story
title: "The owner sees a Vietnamese translation of selected text"
parent: epic-translate-selection
covers: [R5]
after: ["3.1"]
refined: true
hitl: false
risk: low
---

# The owner sees a Vietnamese translation of selected text

## Description

Selecting text in the reader shows its Vietnamese translation in a floating box next to the selection, and every failure shows a clear message instead of nothing or a wrong text.

## Requirements

1. **Selection is translated** (R5)
   **Given** a book is open
   **When** the owner selects a word or sentence
   **Then** a floating box appears next to the selection with the selected text (shortened after 120 characters)
   **And** it shows "Đang dịch…" and then the Vietnamese translation.

2. **Box goes away** (R5)
   **Given** the box is showing
   **When** the owner clears the selection or changes page
   **Then** the box disappears

3. **Failure is visible** (R5)
   **Given** the translation provider fails or is unreachable
   **When** the owner selects text
   **Then** the box shows "Không dịch được."

4. **Provider warnings are not shown as translations** (R5)
   **Given** the free provider answers successfully but its text is a quota or usage warning
   **When** the owner selects text
   **Then** the box shows "Không dịch được." and the warning is not presented as a translation

5. **Over-long selection is explained** (R5)
   **Given** a selection longer than 1000 characters
   **When** the owner releases the mouse
   **Then** the box shows "Đoạn chọn quá dài, hãy chọn ngắn hơn" instead of nothing

6. **Latest selection wins** (R5)
   **Given** the owner makes two selections in quick succession
   **When** the first translation arrives after the second selection
   **Then** the box shows only the translation of the latest selection

7. **Guarded by tests** (R5)
   **Given** `cd backend && mvn test` with the provider stubbed
   **When** it runs
   **Then** tests exist and pass for the free-provider path, the keyed Google path, the quota-warning case, and a blank or over-1000-character request being refused with 400

## Boundaries

- Must not change: the translation call needs a signed-in session (401 otherwise); the translation target stays Vietnamese.
- Out: saving words or a vocabulary list, other target languages, translating the whole page, pronunciation.

## References

- parent — _bmad-output/initiative-any-book/tickets/epic-translate-selection/epic-translate-selection.md, Requirements R5
- parent — _bmad-output/brainstorm-any-book-reading-app/ideas.md, floating box idea

## Notes

- Assumption: "translate on hover" in AGENTS.md means select-to-translate, as decided in the brainstorm.
- Assumption: the free MyMemory provider stays the default; a Google Translate key is optional via env var (never committed, C4).
- Assumption: the 1000-character limit stays; the free provider may refuse selections near it, which shows as a failure.
