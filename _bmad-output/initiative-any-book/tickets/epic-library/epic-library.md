---
id: 2
type: epic
title: "The owner manages a PDF library"
parent: initiative-any-book
covers: [R2]
sources: []
companions: []
after: []
refined: true
risk: medium
---

# The owner manages a PDF library

## Description

Import, list, and delete already exist (BookController, Library.tsx). This epic proves them and the READING delete guard with tests.

## Outcome

The owner builds a library of PDFs safely stored in private R2.

## Requirements

- R2 (parent R2): The owner imports PDFs into private storage, browses their own library, and deletes books that are not being read; deleting a book being read is refused.

## Constraints

- C2 (parent C2): Books with status READING are not deletable: API 409, UI button disabled.
- C3 (parent C3): The R2 bucket is private; files reach the browser only through short-lived signed URLs; no R2 keys in frontend code.
- C4 (parent C4): R2 keys come from environment variables and are never committed.

## Done when

- Importing a PDF adds it to the list; a non-PDF is rejected visibly.
- Deleting a READING book returns 409 and the UI button is disabled; a finished book deletes and its R2 object is removed.
- Backend tests cover upload-url, register validation, ownership, and the 409.

## Boundaries

- Out: formats other than PDF. Must not change: bucket stays private, no R2 keys in the frontend.

## References

- parent — _bmad-output/initiative-any-book/initiative-any-book.md, Requirements R2
