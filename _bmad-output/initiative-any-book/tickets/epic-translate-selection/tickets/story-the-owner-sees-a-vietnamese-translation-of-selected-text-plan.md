---
title: 'The owner sees a Vietnamese translation of selected text'
type: feature
ticket: '1'
created: '2026-12-02'
status: built
baseline_revision: 'NO_VCS'
route: full
route_source: auto
risk: low
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Select-to-translate works, but the free provider (MyMemory) can answer "success" with a quota or length warning that the app then shows as if it were the translation, a selection over 1000 characters silently does nothing, and no test covers the translation service.

**Approach:** Make the service treat a provider warning or empty result as a failure, show a clear message for an over-long selection in the floating box, and add backend tests for the service and the translate endpoint with the provider stubbed.

## Boundaries & Constraints

**Always:** The translate call needs a signed-in session (401 otherwise). The target stays Vietnamese. A Google Translate key, if used, comes from an environment variable and is never committed (C4). Tests need no network or real provider.

**Never:** No vocabulary list or saving words, no other languages, no whole-page translation. Do not change the 1000-character limit or the reader's text layer. Do not call the real provider from tests.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Free provider OK | No key, provider status 200 with text | The Vietnamese text is returned | — |
| Keyed provider OK | Key set, Google returns text | The text is returned and the Google endpoint is used | — |
| Provider warning | Free provider status 200 but text starts with its warning, or status not 200 (quota, length) | Service fails; API answers 502 | Box shows "Không dịch được." |
| Empty result | Provider returns blank text | Service fails; API answers 502 | Box shows "Không dịch được." |
| Provider unreachable | Provider errors | API answers 502 | Box shows "Không dịch được." |
| Blank text | Request text blank | 400 | — |
| Too long | Request over 1000 characters | 400 | — |
| Over-long selection | Selection over 1000 characters in the reader | Box shows "Đoạn chọn quá dài, hãy chọn ngắn hơn"; no request sent | — |
| Two selections | The first reply arrives after the second selection | Box shows only the latest selection's result | — |
| Anonymous | No session | 401 | Covered in story 1.1 |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/app/anybook/web/TranslateService.java` -- `translate(text)`: keyed Google v2 path, else MyMemory GET; reads `/data/translations/0/translatedText` or `/responseData/translatedText` and ignores MyMemory's `responseStatus`. Holds `RestClient.create()` in a field; change to take `RestClient.Builder` in the constructor so tests can bind a mock server.
- `backend/src/main/java/app/anybook/web/BookController.java` -- `POST /api/translate`: `@NotBlank @Size(max = 1000)`, maps any service exception to 502. Do not change.
- `backend/src/main/java/app/anybook/config/AppProps.java` -- `Translate(googleApiKey, target)`; build instances directly in unit tests.
- `backend/src/test/java/app/anybook/web/DashboardTest.java` -- pattern to copy for MockMvc tests (`@SpringBootTest`, `oidcLogin()`, `@MockitoBean`).
- `frontend/src/pages/Reader.tsx` -- `onMouseUp` returns silently when the selection is over 1000 characters; `popup` state and the `.popup` box render "Đang dịch…", the result or "Không dịch được."; stale replies are ignored by comparing `cur?.text === text`. Add a notice for the over-long case.

## Tasks & Acceptance

**Execution:**
- [x] `backend/src/main/java/app/anybook/web/TranslateService.java` -- inject `RestClient.Builder`; on the free path throw when `responseStatus` is not 200, the text is blank, or it starts with "MYMEMORY WARNING"; throw on blank text for the keyed path too -- criteria 3 and 4.
- [x] `backend/src/test/java/app/anybook/web/TranslateServiceTest.java` -- plain unit test with `MockRestServiceServer`: free path success, keyed path success (Google URL used), warning text, non-200 status, blank text -- locks the service rows.
- [x] `backend/src/test/java/app/anybook/web/TranslateEndpointTest.java` -- `@SpringBootTest` + MockMvc with `@MockitoBean TranslateService`: success returns `{translation}`, exception gives 502, blank text and over-1000 characters give 400 -- locks the endpoint rows.
- [x] `frontend/src/pages/Reader.tsx` -- for a selection over 1000 characters show the box with "Đoạn chọn quá dài, hãy chọn ngắn hơn" and send no request -- criterion 5.

**Acceptance Criteria:**
- Given the free provider answers with its quota or length warning, then the box shows "Không dịch được." and the warning is not shown as a translation.
- Given a selection over 1000 characters, then the box says it is too long and no request is made.
- Given a normal selection, then the box shows the Vietnamese translation next to it.
- Given `cd backend && mvn test` and `cd frontend && pnpm build`, then both succeed.

## Implementation Notes

## Plan Change Log

## Review Triage Log

Pass 1 (quick): 1 low patched, 2 rejected.

| Verdict | Route | Finding and evidence |
|---|---|---|
| low | patch | Free-path test checked only the URL prefix, so a wrong target language would pass. Now asserts `langpair=Autodetect%7Cvi`. |
| low | rejected | No test for a warning text on the keyed (Google) path. The warning is MyMemory-specific; the blank-text case on that path is covered. |
| false | rejected | No anonymous 401 test in the endpoint test. Covered in story 1.1 (`/api/translate` is asserted 401 there). |

## Design Notes

`RestClient.Builder` is already a Spring bean; a unit test binds it with `MockRestServiceServer.bindTo(builder).build()` and then constructs the service by hand, so no Spring context or network is needed.

```java
if (!"200".equals(r.path("responseStatus").asText("200")) || text.isBlank() || text.startsWith("MYMEMORY WARNING"))
    throw new IllegalStateException("translation provider refused the request");
```

## Verification

**Commands:**
- `cd backend && mvn test` -- expected: BUILD SUCCESS, all tests pass (including earlier suites)
- `cd frontend && pnpm build` -- expected: `tsc -b` and vite build succeed
- `cd frontend && pnpm lint` -- expected: no new warnings from this change in `Reader.tsx`

**Manual checks (the owner):**
- Select a word and a sentence in an open book: a box next to the selection shows the Vietnamese text, first "Đang dịch…".
- Click elsewhere to clear the selection, or turn the page: the box disappears.
- Select more than 1000 characters (for example a whole page): the box says the selection is too long.
- Stop the network or the backend and select text: the box shows "Không dịch được.".
