---
id: 2
type: epic
title: "The owner manages a PDF library"
parent: initiative-any-book
covers: [R2]
sources: []
companions: []
after: []
refined: false
risk: medium
---

# The owner manages a PDF library

## Description

Import, list, and delete already exist (BookController, Library.tsx). This epic proves them and the READING delete guard with tests.

## Outcome

The owner builds a library of PDFs safely stored in private R2.

## Done when

- Importing a PDF adds it to the list; a non-PDF is rejected visibly.
- Deleting a READING book returns 409 and the UI button is disabled; a finished book deletes and its R2 object is removed.
- Backend tests cover upload-url, register validation, ownership, and the 409.

## Boundaries

- Out: formats other than PDF. Must not change: bucket stays private, no R2 keys in the frontend.

## References

- parent — _bmad-output/initiative-any-book/initiative-any-book.md, Requirements R2
