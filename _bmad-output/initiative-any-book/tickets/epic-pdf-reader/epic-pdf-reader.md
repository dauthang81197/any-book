---
id: 3
type: epic
title: "The owner reads PDFs in the browser"
parent: initiative-any-book
covers: [R3]
sources: []
companions: []
after: []
refined: true
risk: medium
---

# The owner reads PDFs in the browser

## Description

The reader already renders pages with a text layer and saves progress (Reader.tsx, progress endpoint). This epic proves it and fixes gaps.

## Outcome

The owner reads a PDF in the browser and always resumes where they left off.

## Requirements

- R3 (parent R3): The owner reads a PDF in the browser, with page and zoom controls, and the app remembers the last page, reading time and finished state.

## Constraints

- C3 (parent C3): The PDF reaches the browser only through a short-lived signed URL; no R2 keys in frontend code.

## Done when

- Opening a book shows the last page read; page and zoom controls and keyboard navigation work.
- Progress saves on page change and on leaving; reaching the last page marks the book finished.
- A file that fails to load shows a visible error with a way back to the library.

## Boundaries

- Out: notes editing polish and non-PDF formats. Touch point: translate popup — owner: epic-translate-selection.

## References

- parent — _bmad-output/initiative-any-book/initiative-any-book.md, Requirements R3
