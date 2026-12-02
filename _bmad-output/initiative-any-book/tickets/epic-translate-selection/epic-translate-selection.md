---
id: 5
type: epic
title: "Selected text is translated to Vietnamese"
parent: initiative-any-book
covers: [R5]
sources: []
companions: []
after: []
refined: false
risk: medium
---

# Selected text is translated to Vietnamese

## Description

Select-to-translate already exists (Reader.tsx popup, /api/translate, TranslateService). This epic proves it and handles failures.

## Outcome

The owner understands foreign text without leaving the page.

## Done when

- Selecting a word or sentence shows a floating box with its Vietnamese translation next to the selection.
- A failed or rate-limited translation shows a visible error in the box.
- Text over the length limit and empty selection are handled without a broken popup.

## Boundaries

- Out: saving words to a vocabulary list; languages other than Vietnamese.

## References

- parent — _bmad-output/initiative-any-book/initiative-any-book.md, Requirements R5
