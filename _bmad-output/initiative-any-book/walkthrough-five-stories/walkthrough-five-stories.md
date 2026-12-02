# Walkthrough: stories 1.1–5.1 (verify and harden)

Current block: **7 Periphery**. Status key: [ ] not accepted yet, [x] accepted by you.

- [x] **1. Intent** (accepted, unchanged)
- [x] **2. Broad strokes** (accepted, unchanged)
- [x] **3. Sign-in refusal and expired session** (accepted, unchanged)
- [x] **4. Backend tests that lock server behavior** (accepted, unchanged)
- [x] **5. Dashboard error and empty states** (accepted, unchanged)
- [x] **6. Translation failures** (accepted, unchanged)
- [ ] **7. Periphery** (current, in progress)

## 1. Intent

any-book already had Google sign-in, a PDF library, a reader, a dashboard and select-to-translate, but no tests and no proof they held to the rules in the project (books being read cannot be deleted, private bucket with signed URLs, Google sign-in only). The initiative [initiative-any-book.md](../../../_bmad-output/initiative-any-book/initiative-any-book.md) therefore framed all five capabilities as "verify and harden": lock the behavior with tests, and fix only the gaps the code showed against the stories' criteria.

Source: the initiative's Description and Outcome, plus the five story files under [tickets](../../../_bmad-output/initiative-any-book/tickets/). Plans with their review triage are beside each story.

## 2. Broad strokes

Four small production changes, plus six new test files. Everything else already worked.

- Sign-in refusal: [SecurityConfig.java](../../../backend/src/main/java/app/anybook/config/SecurityConfig.java) now redirects a failed login to the app, and [App.tsx](../../../frontend/src/App.tsx) turns that into a message.
- Expired session: [api.ts](../../../frontend/src/api.ts) announces any 401, and App.tsx returns to the login screen.
- Dashboard states: [Dashboard.tsx](../../../frontend/src/pages/Dashboard.tsx) shows an error and an empty message.
- Translation: [TranslateService.java](../../../backend/src/main/java/app/anybook/web/TranslateService.java) rejects provider warnings, and [Reader.tsx](../../../frontend/src/pages/Reader.tsx) explains an over-long selection.
- Tests: [backend/src/test](../../../backend/src/test/java/app/anybook/) holds 44 tests across six files.

## 3. Sign-in refusal and expired session (story 1.1)

Before, a refused Google email landed on Spring's default login page, and a session that ended mid-use left the app stuck. Now the failure handler sends the owner to the app with a flag, and any 401 (except from the "who am I" call) raises one browser event that the app listens to.

- Failure redirect: [SecurityConfig.java:41](../../../backend/src/main/java/app/anybook/config/SecurityConfig.java#L41)
- Allow-list pulled into a testable method: [SecurityConfig.java:60](../../../backend/src/main/java/app/anybook/config/SecurityConfig.java#L60)
- The 401 event: [api.ts:45](../../../frontend/src/api.ts#L45)
- Flag read, URL cleaned, message shown: [App.tsx:10](../../../frontend/src/App.tsx#L10), [App.tsx:37](../../../frontend/src/App.tsx#L37)
- Expired-session listener: [App.tsx:26](../../../frontend/src/App.tsx#L26)
- Tests: [SecurityConfigTest.java](../../../backend/src/test/java/app/anybook/config/SecurityConfigTest.java)

## 4. Backend tests that lock server behavior (stories 2.1, 3.1, 4.1)

No production code changed here. Each test file seeds the in-memory database through the real repositories and calls the real controller with security on; only the storage service is faked. A reviewer should read these as the written-down rules.

- Library: 409 for a book being read, per-owner privacy, file removal, bad uploads: [BookLibraryTest.java](../../../backend/src/test/java/app/anybook/web/BookLibraryTest.java)
- Reading progress: page clamping, time cap per save, one log row per day, finishing: [ReadingProgressTest.java](../../../backend/src/test/java/app/anybook/web/ReadingProgressTest.java)
- Dashboard figures and the 30-day window: [DashboardTest.java](../../../backend/src/test/java/app/anybook/web/DashboardTest.java)

## 5. Dashboard error and empty states (story 4.1)

The page used to wait forever if a request failed and said nothing for an empty library. The two requests now load together, so one failure path shows "Không tải được tiến độ", and a short message shows when there is no reading data.

- Combined load and failure: [Dashboard.tsx:19](../../../frontend/src/pages/Dashboard.tsx#L19)
- Empty-state rule: [Dashboard.tsx:34](../../../frontend/src/pages/Dashboard.tsx#L34)

## 6. Translation failures (story 5.1)

The free provider answers "success" with a quota or length warning as its text. The service now treats a non-200 status, a warning prefix or blank text as a failure, which the controller already maps to 502 and the box shows as "Không dịch được.". The service takes the HTTP client builder so tests can fake the provider.

- Provider rules: [TranslateService.java:37](../../../backend/src/main/java/app/anybook/web/TranslateService.java#L37)
- Injected builder: [TranslateService.java:16](../../../backend/src/main/java/app/anybook/web/TranslateService.java#L16)
- Over-long selection notice: [Reader.tsx:179](../../../frontend/src/pages/Reader.tsx#L179), shown at [Reader.tsx:251](../../../frontend/src/pages/Reader.tsx#L251)
- Tests: [TranslateServiceTest.java](../../../backend/src/test/java/app/anybook/web/TranslateServiceTest.java), [TranslateEndpointTest.java](../../../backend/src/test/java/app/anybook/web/TranslateEndpointTest.java)

## 7. Periphery

- Test configuration (in-memory H2, Flyway off, dummy keys): [application.yml](../../../backend/src/test/resources/application.yml)
- Test dependency for sign-in tests: [pom.xml](../../../backend/pom.xml)
- Ticket tree, plans and triage logs: [tickets](../../../_bmad-output/initiative-any-book/tickets/)
