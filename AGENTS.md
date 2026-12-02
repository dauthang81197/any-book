<!-- bmad:context -->
<!-- Verified 2026-12-02 (not a git repo, no SHA). Managed by bmad-project-context; edits inside this block are replaced on refresh. Keep anything you want preserved outside the markers. -->

## any-book

Personal book-library website (single user, not a product): Google SSO login, browse the library, read books in the browser, a dashboard of reading progress, and translate-on-hover for text. Spring Boot backend, Vite + React + TypeScript frontend (React Router, pdfjs-dist, react-markdown), book files in Cloudflare R2. Planning artifacts live in `_bmad-output/`.

## Policy

- Never commit secrets (Google OAuth client secret, R2 keys); read them from environment variables.

## Where things are

- Backend: `backend/` (Spring Boot, Maven); routes in `backend/src/main/java/app/anybook/web/BookController.java`.
- Frontend: `frontend/` (Vite); pages in `frontend/src/pages/`, API client in `frontend/src/api.ts`.
- Setup (Google OAuth, R2 CORS, env vars): `README.md`; variable names in `.env.example`.

## Running and verifying

- Backend (Java 21): `cd backend && mvn spring-boot:run`; needs the env vars in `.env.example` exported first. No tests exist yet.
- Frontend (Node 22, pnpm): `cd frontend && pnpm dev`; check changes with `pnpm build` (runs `tsc -b`), not just `pnpm lint`.
- Open the app at `http://localhost:5173`, not :8080; the Vite proxy keeps the Google login session same-origin.

## Conventions that differ from defaults

- Login is Google SSO only; do not add password or local-account auth.
- Books being read (`status = READING`) must not be deletable; the API returns 409 and the UI disables the button.
- Do not name a JPA column `day`; it is a reserved word in H2 and the table silently fails to create.
- The R2 bucket is private. The backend issues short-lived signed URLs and the frontend fetches book files only through them; never expose the bucket publicly or put R2 keys in frontend code.

<!-- /bmad:context -->
