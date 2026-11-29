# Recall AI: project plan (Level 1)

> This is the big plan. Each milestone gets a detailed plan in `docs/milestones/M<n>-<name>.md`, written only when that milestone starts.
> UI reference: `design/README.md`. Working rules: `CLAUDE.md`.

## 1. Overview and MVP scope

Recall AI is an Android app where a user uploads PDFs and gets a summary of each one. They can ask questions answered only from their own documents (RAG), with page citations that open the PDF at the cited page, and they can search all their documents by meaning.

**In scope (MVP)**
- Email + password auth (Supabase)
- PDF upload (≤ 20 MB, ≤ 300 pages), library with status
- Processing pipeline: text extraction → chunking → embeddings → summary
- Document summary with key points and page references
- RAG chat (one document or everything) with streamed answers and numbered citations
- PDF viewer that opens at the cited page
- Semantic search across all documents
- Collections: named lists of your documents; Ask and Search can be scoped to one collection (added 2026-11-28, M7)
- Light + dark theme from the design tokens

**Out of scope:** images/OCR, scanned PDFs without a text layer, DOCX/TXT, notes, flashcards, quizzes, tags, Google sign-in, sharing, offline chat/search. (First-run onboarding was added on 2026-11-22 at the user's request and is part of M1.) Changed 2026-11-28 by the user: chat may *write* a quiz, summary or explanation as an ordinary reply from your documents. Quiz and flashcard *features* (their own screens, scoring, decks) stay out of scope. Changed 2026-11-28 by the user: **collections are in scope** (M7) so a user can group e.g. one subject's lecture PDFs and ask or search only inside them; tags stay out.

## 2. Key decisions

| Decision | Why |
|---|---|
| Kotlin + Jetpack Compose + Material 3 | Modern native Android UI. M3 is restyled to match the design. |
| **Multi-module, small pattern** (`:app`, `:core:model/domain/data/designsystem/testing`, one `:feature:*` each) with `build-logic` convention plugins | Changed 2026-11-22 (R1) from a single module, at the user's request, to follow the updated android-module-structure skill. Layer rules are now enforced by the build: features can't see `core:data` or each other. |
| MVI with **State / Action / Event** (android-presentation-mvi skill); ViewModels call **use cases only** | One-way data flow that is easy to test. Matches the installed skills. |
| **Hilt** for DI (KSP) | Changed 2026-11-22 (R1) from Koin: the updated skills (di-hilt, presentation-mvi) are written for Hilt, and Hilt collects each module's bindings with no central registration. |
| Coroutines + Flow | Standard async and reactive streams from Room to the UI. |
| **supabase-kt** (Auth, Postgrest, Storage, Functions, Realtime), only inside `:core:data` | Official Kotlin client: session refresh and Realtime for free. Kept on 2026-11-22 (user's choice) although the updated data-layer skill uses Retrofit; `safeSupabaseCall` stands in for `safeCall`. Retrofit/raw HTTP only if M6 SSE needs it. |
| Supabase is the source of truth and **Room is a read cache** | The UI stays instant and reactive without the cost of a full offline-first design. |
| On-device text extraction with **PdfBox-Android** | Gives exact per-page text for citations, and avoids Edge Function CPU limits. |
| **WorkManager** runs the upload and extraction | Survives app kill or restart, retries, and works with network constraints. |
| Gemini is called **only from Edge Functions** (TypeScript) | API keys never ship in the APK. |
| Gemini embeddings at **768 dimensions** | Matches `vector(768)` and keeps storage and search cheap. |
| Model ids live in one Edge config constant | Lets us swap models without touching the app. |
| pgvector cosine search through an SQL RPC (`match_chunks`) | One indexed query, with RLS applied by user. |
| **SSE streaming** for chat answers | Matches the design's streaming state and gives a fast first token. |
| Custom M3 theme from `design/tokens.css`, dynamic color off | The design has a strong brand palette. |
| Bundled Inter + Source Serif 4 fonts | Matches the design and avoids loading fonts at runtime. |
| Type-safe Compose Navigation (android-navigation skill) | Routes are checked at compile time. Each feature has its own graph. |
| `Result<D, E>` + `DataError`, `UiText` for messages | Typed errors from data to UI, following the android-error-handling skill. |
| `PdfRenderer` (platform) for the viewer | No extra dependency, and opening a page is easy. |
| Tests use JUnit5 + AssertK + Turbine + fakes | Matches the unit-testing skill. Fakes are less brittle than mocks. |
| Limits of 20 MB / 300 pages | Fits the Supabase free tier and keeps Gemini cost and time per document bounded. |

## 3. Module structure (small multi-module pattern, `com.besha.recallai.*`)

```
build-logic/          convention plugins: recallai.android.application / .library / .compose / .feature,
                      recallai.jvm.library, recallai.hilt
app/                  RecallApplication (@HiltAndroidApp), MainActivity, MainViewModel (root state), splash,
                      SignedOutNavHost + MainScaffold (wire the feature graphs and cross-feature lambdas)
core/model/   (JVM)   shared domain models: User, AuthState, SignUpOutcome (later Document, ChatMessage, ...)
core/domain/  (JVM)   util/ Result, Error, DataError, AuthError, Dispatcher qualifier
                      repository/ interfaces (AuthRepository, OnboardingRepository; later DocumentRepository, ...)
                      usecase/ use cases shared by 2+ features
core/data/            everything internal: supabase/ (client + BuildConfig keys), network/ (safeSupabaseCall),
                      <type>/ data sources + repository impls + mappers, di/ (DataModule @Binds, DataStore,
                      dispatchers). Room, PdfBox and the WorkManager worker go here in M2/M3.
core/designsystem/    theme/ (RecallTheme, RecallIcons), components/ (shared composables), util/ (UiText,
                      ObserveAsEvents, DataError.toUiText), shared strings
core/testing/ (JVM)   fakes + MainDispatcherExtension (testImplementation only)
feature/<name>/       presentation/ (screens, ViewModels, routes, <name>Graph), domain/usecase/ (feature-only use
                      cases), data/ + di/ only if the feature owns data nobody else uses.
                      Today: auth, onboarding, profile. Next: library (M2), detail (M4), search (M5), ask + viewer (M6).
supabase/             (repo root) migrations/ and functions/ (ingest, summarize, search, chat)
```

Dependency direction is `feature → core:domain ← core:data`. Features never depend on `core:data` or on each other.
Beginner walkthrough of how the modules connect: `docs/guides/multi-module.md`.

## 4. MVI convention (summary)

- **`XState`** is an immutable data class holding everything the screen renders. It is exposed as `StateFlow<XState>`.
- **`XAction`** is a sealed interface of user intents (clicks, text changes) sent to `XViewModel.onAction(action)`.
- **`XEvent`** is a sealed interface of one-off effects (navigate, show a snackbar). It is sent through a `Channel` and collected with `ObserveAsEvents`.
- **`XRoot`** gets the ViewModel through `hiltViewModel()`, collects state and events, and passes navigation callbacks. **`XScreen`** is stateless (`state`, `onAction`, plus direct click callbacks for plain navigation) and previewable.
- **`XViewModel`** is an `internal @HiltViewModel` that injects use cases only. `XEvent` exists only when the ViewModel alone knows about the effect.
- The worked example comes in **M2** (Library).

## 5. Data model (overview, no SQL yet)

Every table has `user_id uuid` and the RLS policy `user_id = auth.uid()` for select, insert, update and delete.

| Table | Key columns |
|---|---|
| `documents` | id, user_id, title, file_name, storage_path, size_bytes, page_count, status (`uploading`, `extracting`, `embedding`, `summarizing`, `ready`, `failed`), progress (0–100), error, summary jsonb `{text, key_points:[{text, page}]}`, created_at, updated_at |
| `chunks` | id, document_id (cascade), user_id, page, chunk_index, content, token_count, embedding `vector(768)` + HNSW index |
| `chat_sessions` | id, user_id, document_id (nullable; null means "Everything"), collection_id (nullable, M7; at most one of the two), title, created_at |
| `collections` (M7) | id, user_id, name (1–40, unique per user ignoring case), created_at, updated_at |
| `collection_documents` (M7) | collection_id (cascade), document_id (cascade), user_id, added_at; pk (collection_id, document_id) |
| `chat_messages` | id, session_id (cascade), user_id, role (`user`/`assistant`), content, citations jsonb `[{n, document_id, page, chunk_id, snippet}]`, created_at |

Storage bucket `pdfs`, private, with the path `{user_id}/{document_id}.pdf`. Storage RLS limits each user to their own folder.

**Room ↔ Supabase sync strategy**
- Room mirrors `documents`, `chat_sessions` and `chat_messages`. It does **not** store `chunks`, because search and chat run on the server.
- Reads: the UI observes Room `Flow`s. Repositories `refresh()` from Supabase (on app start, pull-to-refresh, and after writes) and upsert into Room. Server rows win.
- Writes go to Supabase first, then Room is updated. The exception is a new upload, which is inserted locally right away with status `uploading` so it appears instantly. The worker then creates the server row.
- Processing progress comes from a Supabase Realtime subscription on the user's `documents` rows while any document is not yet `ready` or `failed`. Polling is the fallback.
- Delete: delete on the server (row, chunks by cascade, storage file), then locally.
- Sign-out clears Room and the PDF cache.

## 6. Architecture: processing pipeline and RAG

```
UPLOAD / PROCESS
App: pick PDF ─► validate (≤20 MB, ≤300 pages) ─► Room row (uploading) ─► enqueue ProcessDocumentWorker
Worker:  insert documents row ─► upload to Storage ─► status=extracting
         PdfBox per-page text (no text ⇒ failed "scanned PDFs not supported")
         ─► POST /functions/ingest {document_id, pages:[{page, text}]}
Edge ingest:  status=embedding ─► chunk (~800 tokens, ~100 overlap, never across pages)
              ─► Gemini embeddings in batches (768-d) ─► insert chunks, update progress
              ─► status=summarizing ─► summarize ─► status=ready   (any error ⇒ failed + error)
Edge summarize: sample/condense chunks ─► Gemini ─► summary {text, key_points with page}

SEARCH
App ─► /functions/search {query, collection_id?} ─► embed query ─► rpc match_chunks(k, threshold)
    ─► passages [{document, page, snippet, score}]

CHAT (RAG)
App ─► /functions/chat {session_id, question, document_id? | collection_id?}  (SSE)
Edge: save user msg ─► embed question ─► match_chunks top-k ─► below threshold ⇒ "no answer" event
      ─► prompt: answer ONLY from numbered sources, cite [n] ─► stream tokens (event: token)
      ─► final event: citations [{n, document_id, page, chunk_id, snippet}] ─► save assistant msg
App: append tokens to the bubble, render [n] as chips ─► tap chip ─► Viewer(document_id, page)

VIEWER
Download PDF from Storage to cache (once) ─► PdfRenderer opens the cited page ─► citation sheet
```

## 7. Milestones

- [x] **M1: Skeleton + auth**
  - Status: done on 2026-11-22. The user ran the demo on a device and it passed (splash, onboarding, sign up, session restore, sign out).
  - Detailed plan: `docs/milestones/M1-skeleton-auth.md`. Supabase project "Recall Ai" (ref `jrocboddrfnioypiqhve`).
  - Goal: set up dependencies (Koin, supabase-kt, Navigation, serialization; Room and WorkManager come in M2) and the theme from the design tokens with fonts and dark mode. Build the app shell with a 4-tab bottom nav (Library, Search, Ask, Profile) and email/password sign up, sign in and sign out with session restore.
  - Demo: sign up, kill the app and reopen it still signed in, sign out from Profile and land on Sign in.
  - Depends on: a Supabase project and its URL/anon key in `local.properties`.
  - Screens: Splash, SignIn, SignUp, Nav, Settings (sign-out only).

- [x] **M2: Upload + library**
  - Status: done on 2026-11-25, marked ready by the user (plan: `docs/milestones/M2-upload-library.md`). Migration applied. Technical walkthrough: `docs/guides/M2-technical-walkthrough.pdf`.
  - Goal: add the `documents` table, the storage bucket with RLS, Room cache and the repository. Pick a PDF, validate it, and upload it through WorkManager. Build the Library list, empty and loading states. Includes the **worked MVI example**.
  - Demo: upload a PDF, see it appear right away with "Uploading", then see it listed after reinstalling or on another device.
  - Depends on: M1.
  - Screens: Main (Library), LibraryEmpty, LibraryLoading, AddContent (PDF only).

- [x] **M3: Processing**
  - Status: done on 2026-11-27, marked done by the user after the device demo (plan: `docs/milestones/M3-processing.md`). Two 21-page PDFs reached Ready with 27 and 20 chunks covering pages 1–21, 768-d embeddings of length 1.000. Migrations "chunks" and "api_grants" applied, `ingest` v1 deployed. The scanned-PDF case wasn't demoed. Technical walkthrough: `docs/guides/M3-technical-walkthrough.pdf`.
  - Goal: extract text per page with PdfBox in the worker. Build the `ingest` Edge Function (chunk, embed, store in pgvector), status and progress through Realtime, a failure state and retry.
  - Demo: upload a PDF, watch the stages advance in the Library and Detail screens, reach Ready, and see the chunks with embeddings in Supabase. A scanned PDF shows Failed with a clear message.
  - Depends on: M2 and a Gemini API key set as a function secret.
  - Screens: LibraryProcessing, DetailProcessing, DetailFailed.

- [x] **M4: Summary**
  - Status: done on 2026-11-27, marked done by the user after the device test (plan: `docs/milestones/M4-summary.md`). Migration "summary" applied, `ingest` v2 and `summarize` v2 deployed. Summaries on the device: `e7dc6e74`, `e5a0ad38`, `d0aa4d08`, `2a495cf9` (4 to 5 key points each).
  - Goal: build the `summarize` function (summary + key points with pages) as the final pipeline step. Build the Detail screen with Summary and Details tabs and delete.
  - Demo: open a Ready document and see the AI summary and key points with page chips. Details shows file info, and delete removes the document everywhere.
  - Depends on: M3.
  - Screens: DetailSummary, DetailInfo.

- [x] **M5: Semantic search**
  - Status: done on 2026-11-27, marked done by the user after the device test ("it works great"). Plan: `docs/milestones/M5-search.md`. Migration "search" applied, `search` v1 deployed. Threshold still 0.55 (see the notes).
  - Goal: build the `match_chunks` RPC, the `search` function, and the Search screen with recent queries and results grouped by document with match %.
  - Demo: search a paraphrase that appears in no document word-for-word and get the right passages ranked with page and score. Tapping a result opens the document.
  - Depends on: M3. Viewer deep-link is added in M6.
  - Screens: Search, SearchResults.

- [x] **M6: Chat + citations + viewer**
  - Status: done on 2026-11-28, marked done by the user after the device test ("tested and works fine"). Plan: `docs/milestones/M6-chat-viewer.md`. Migration "chat" applied, `chat` v2 deployed.
  - Goal: add `chat_sessions` and `chat_messages`, the `chat` SSE function, and the Ask tab with a scope selector (this document or everything). Build streaming bubbles, citation chips, the no-answer state, and the PDF viewer at the cited page. Connect the search results to the viewer.
  - Demo: ask a question, watch the answer stream in, tap citation [1] to open the PDF at that page, go back, and find the chat history still there.
  - Depends on: M3 (M4/M5 not required).
  - Screens: AskEmpty, AskStreaming, AskAnswer, AskNoAnswer, AskScope, DetailAsk, Viewer.

- [ ] **M7: Collections (scoped Ask and Search)**
  - Added 2026-11-28 at the user's request (scope change: collections were out of the MVP). Plan: `docs/milestones/M7-collections.md`, **approved by the user on 2026-11-28** (open questions A and B take the plan's defaults). **Code complete on 2026-11-28; migration "collections" applied, `search` v2 and `chat` v3 deployed (with the user's OK); no device demo yet.**
  - Goal: `collections` + `collection_documents` tables with RLS, `match_chunks` v3 with a collection filter, `search` v2 and `chat` v3 taking `collection_id`, Room v6 cache, `:feature:collections` (list + detail), the Library Collections row, the Detail "Collection" row, and a Collection option in the Ask and Search scope sheets.
  - Demo: create "Subject A" with two lecture PDFs, ask and search scoped to it, and see results and citations only from those two.
  - Depends on: M6.
  - Screens: Collections (from the canvas, Tags hidden), a collection detail screen built from existing parts, AskScope (Collection option), Main (Collections row), DetailInfo (Collection row).

## 8. Risks and open questions

| Risk / question | Mitigation |
|---|---|
| Edge Function time limits during ingest of large PDFs | Batch embeddings, write progress per batch, and let ingest resume from the last chunk. Limits are 20 MB / 300 pages. |
| Gemini rate limits and cost | Batch embed calls, back off on 429, cap the page count, and use a Flash-class model for summaries and answers. |
| Scanned PDFs with no text layer | Detect empty text and fail with "Scanned PDFs aren't supported yet" (OCR is out of scope). |
| PdfBox-Android APK size and memory use on big files | Extract page by page in the worker and stream into the request. Revisit if APK growth is too large. |
| SSE through supabase-kt | supabase-kt Functions may not stream, so fall back to a raw Ktor call with the user JWT. Spike this early in M6. |
| Hallucinated or uncited answers | Use a strict grounded prompt and a similarity threshold that triggers the "no answer" state. Citations are built from the retrieved chunk ids, not from model text. |
| AGP 9.0.1 with Kotlin 2.0.21 / an old Compose BOM | Align versions (built-in Kotlin, a current BOM, KSP for Room) at the start of M1. |
| Secrets | Only the Supabase URL and anon key live in the app (`local.properties` → BuildConfig). The Gemini key exists only in function secrets. |
| Open: Supabase project and Gemini key ready? | Needed before M1 and M3. |
| Open: chunk size, top-k and threshold values | Start at about 800 tokens, k=6, cosine ≥ 0.55. Tune in M5 and M6 against real documents. |
| Open: password reset | Not in MVP. The "Forgot password" link stays hidden. |

## Notes for next session
- 2026-11-28 (M7 server): **migration "collections" applied, `search` v2 and `chat` v3 deployed** (with the user's OK; both ACTIVE, `verify_jwt` on, deployed as `<name>/index.ts` + `_shared/*`). `set_config('hnsw.iterative_scan', ...)` works for `authenticated` (checked first). Checks in a rolled-back transaction as the real user: duplicate name in another case refused; a collection-filtered `match_chunks` with another document's chunk as the query returned 20 rows, all from the member document (unfiltered also 20); a second thread for the same collection and a thread with both scopes refused; another user sees 0 collections, can't link a document into the first user's collection (RLS) and gets 0 rows from its filter; anon is denied the RPC and the tables. The `updated_at` bump can't show inside one transaction (`now()` is fixed), so check it in the demo. Smoke test: no token → gateway 401, anon key → the function's own 401 for both. Advisors: only the 2 old warnings. **Next:** install the new build and run the M7 demo (`docs/milestones/M7-collections.md`); nothing committed yet.
- 2026-11-28 (M7 code): **M7 collections code complete; Supabase not applied/deployed yet, no device demo** (plan, release order and "Deviations": `docs/milestones/M7-collections.md`).
  - Server (written, not applied): migration `20261130000000_collections.sql` (`collections` with a case-insensitive unique name per user, `collection_documents` join table whose insert/update policies also check the user owns both the collection and the document, a trigger that bumps `collections.updated_at`, explicit grants, `chat_sessions.collection_id` + one-scope check + rebuilt unique index, `match_chunks` v3 with `filter_collection_id` and `hnsw.iterative_scan = relaxed_order`). `search` v2 (`collection_id`), `chat` v3 (`collection_id`: 404 unknown, 409 `empty_collection`, prompt names the collection and its documents), `_shared/answer.ts` (`collectionName`).
  - App: Room v6 (`collections`, `collection_documents`, no FKs: reads join `documents`), `CollectionRepository` (+ fake), `ChatScope.Collection` (cache key `collection:<id>`), `ChatRemoteDataSource.fetchSession` now filters `collection_id` too (Everything and collection threads both have a null `document_id`), new `:feature:collections` (list + detail + Add documents sheet), Library Collections row, Detail Collection row + sheet, Ask scope sheet sections, Search scope chip/sheet, sign-out clears collections. 331 unit tests pass, `assembleDebug` passes.
  - **Next:** with the user's OK, apply the migration, then deploy `search` + `chat` (with `_shared/*`), run the checks in the milestone (cross-user link refused, filtered `match_chunks`, advisors), then the device demo. Verify `set_config('hnsw.iterative_scan', ...)` is allowed for this role (the `ef_search` function-level SET wasn't); if not, drop that line.
  - Gotcha: Git Bash heredocs with triple quotes or apostrophes broke again here; editing through a Python script file in the scratchpad worked.
- 2026-11-28 (latest): **Scope change: collections added as M7** (user's request: group documents, e.g. two lecture PDFs of one subject, then Ask/Search only inside that collection). PLAN §1, §5, §6, §7 and the CLAUDE.md out-of-scope list updated; tags stay out. Plan written and **approved** as written: `docs/milestones/M7-collections.md` (A: full UI with Library row, Collections screen and collection detail; B: Search scope not remembered). `design/screens/Collections.html` copied from the canvas. No code yet. M6 was then ticked (user tested it on a device) and M7 coding started. Gotcha to remember: filtered HNSW scans can return too few rows for a small collection; M7 turns on `hnsw.iterative_scan` in `match_chunks` v3.
- 2026-11-28 (later): **chat made conversational, `chat` v2 deployed** (with the user's OK) after the first device test: a quiz request got "No answer found" (the prompt allowed only questions, and a task with no topic matched nothing above 0.65). Now: tasks (quiz, summary, explanation), small talk, clarifying questions; retrieval floor 0.45, top 8, previous question matched too, 8 spread passages in a document chat; plain text; copy button on answers (needs a new app build). Details: "Change after the first device test" in `docs/milestones/M6-chat-viewer.md`. Smoke test: anon key → the function's own 401. Not run on a real conversation yet; nothing committed.
- 2026-11-28: **M6 code complete, migration "chat" applied and `chat` v1 deployed** (with the user's OK); device demo not run yet (plan + "Deviations": `docs/milestones/M6-chat-viewer.md`).
  - Server: `chat_sessions` / `chat_messages` with RLS (4 policies each) and grants for `authenticated` only (anon: permission denied). `match_chunks` is now the 4-argument version (`filter_document_id default null`); the 3-argument one was dropped, `search` v1 keeps working through the default. A document-filtered call returned 6 rows, all from that document. `chat` is ACTIVE, `verify_jwt` on, deployed as `chat/index.ts` + `_shared/{config,gemini,answer}.ts`. Smoke test: no token → gateway 401, anon key → the function's own 401. Advisors: only the old warnings.
  - App: Room v5 (`chat_messages`), Ktor SSE client (`ChatStreamDataSource`), `:feature:ask` (Ask tab + document chat), `:feature:viewer` (PdfRenderer, pinch zoom, highlight from PdfBox glyph positions), Detail Ask tab, key-point chips and search results open the viewer. 297 unit tests pass, `assembleDebug` passes.
  - Not verified: real streaming through the gateway (if the answer appears all at once, it is buffered; still works), the highlight on real PDFs, `CHAT_THRESHOLD` 0.65 (the `chat` logs print retrieval scores only), the Deno tests in `_shared/answer_test.ts`.
  - Gotcha: a Gradle file lock on Windows ("being used by another process" on a classes.jar) went away after `./gradlew --stop`.
- 2026-11-27 (late night): **M5 done and committed together with M4** (the user asked). The only search in the logs returned 20 results scoring 0.675 to 0.803, so 0.55 filters nothing and the 20-result cap does the work. The nonsense-query check wasn't run. **Tune the threshold in M6**: the chat "no answer" state depends on it. **Next:** M6 (Chat + citations + viewer), plan in `docs/milestones/M6-chat-viewer.md`.
- 2026-11-27 (night): **M5 code complete, migration applied and `search` deployed** (with the user's OK); device demo not run yet (plan: `docs/milestones/M5-search.md`).
  - Done: migration "search" (`match_chunks`, security invoker, `user_id = auth.uid()` filter, execute only for `authenticated`/`service_role`). `search` v1 ACTIVE, `verify_jwt` on, deployed as `search/index.ts` + `_shared/config.ts` + `_shared/gemini.ts`. Android: `SearchHit`, `SearchRepository` (+ fake), Room v4 `recent_searches` (auto-migration, last 10, case-insensitive, cleared at sign-out), new `:feature:search` (recents view + results grouped by document, word-form highlight, similarity bars, raw cosine %), wired in `:app` (tap → Detail). 258 unit tests pass, `assembleDebug` passes.
  - Checks: `match_chunks` is not security definer; anon gets "permission denied"; `search` with only the anon key → its own 401. A chunk used as the query finds itself at 1.000 and its neighbours in the same PDF at 0.91–0.94. Advisors: only the old warnings (`rls_auto_enable()`, leaked-password protection).
  - Gotcha: `set hnsw.ef_search` can't be a function-level SET here ("permission denied to set parameter"), so `match_chunks` is plpgsql and calls `set_config('hnsw.ef_search', '100', true)`; that makes it `volatile`. The Git Bash heredoc on this machine collapses a doubled backslash (`\\s` becomes `\s`) in Kotlin regexes: write those with the Edit tool.
  - Not verified: a real query from the app; the 0.55 threshold. The `search` logs print only result scores (never the query), so read them after the demo and tune `SEARCH_THRESHOLD` (needs a redeploy).
- 2026-11-27 (end of day): **M4 done** (the user asked to tick it). `summarize` logs since v2: every summary so far came from the fallback `gemini-3.6-flash`, because `gemini-3.8-flash` answered 429 (quota) each time. If the fallback's quota also runs out, summaries wait and retry until the quota resets; enabling billing on the Gemini key removes the limit. Nothing committed yet for M4 (`.idea/` stays out). Known gap kept: the worker giving up offline can leave the server row `summarizing`. **Next:** M5 (Semantic search), plan in `docs/milestones/M5-search.md`.
- 2026-11-27 (device test): **the summary step works end to end, but Gemini was overloaded and over quota.** A new upload (`e7dc6e74…`) reached Ready with a 585-character summary and 4 key points (pages 2, 7, 8, 19 of 21). "Generate summary" on `3872dc69…` failed: `summarize` logs show `gemini-3.8-flash` answering 503 "high demand" and then 429 "exceeded your current quota" (the log line was cut at 300 characters, so per-minute vs per-day is unknown). Two fixes; **`summarize` v2 deployed** with the user's OK (ACTIVE, `verify_jwt` on, smoke test 401 from the function itself; `ingest` stays v2 because it doesn't use `generateJson`). The app fix needs a new build on the device: (1) `_shared/gemini.ts` no longer retries 429/503 inside the function (that burned quota); it tries `SUMMARY_FALLBACK_MODEL = "gemini-3.6-flash"` and otherwise returns 503 so the worker backs off. Error details are logged up to 1,200 characters. (2) App: the first attempt failed after exactly 10 s as NO_INTERNET because OkHttp's 10 s read timeout still applied; `SummarizeRemoteDataSource` now also sets `socketTimeoutMillis` = 90 s. supabase-kt wraps a read timeout in `HttpRequestException`, which we map to NO_INTERNET (misleading, but still retryable).
- 2026-11-27 (later still): **M4 migration applied and functions deployed** (with the user's OK). Migration "summary" applied; `chunk_count` backfilled to 20 and 27, matching `count(*)` from `chunks`. Security advisors show only the old warnings (`rls_auto_enable()`, leaked-password protection). `ingest` is v2 and `summarize` v1, both ACTIVE with `verify_jwt` on, deployed as `<name>/index.ts` + `_shared/*`. Smoke test on `summarize`: no auth → gateway 401; anon key only → the function's own `unauthorized` 401 (it boots and imports resolve). The Gemini `generateContent` call is still untested with a real user. Both existing documents are Ready with no summary, so "Generate summary" is the first thing to try. **Next:** the user installs the new build and runs the M4 demo; if a summary fails, check the `summarize` logs first (model id, `responseJsonSchema` shape, MAX_TOKENS).
- 2026-11-27 (later): **M4 code complete; migration not applied and functions not deployed yet, no device demo yet** (plan: `docs/milestones/M4-summary.md`, decisions 1–5 and "Deviations" there).
  - Done: migration `20261127100000_summary.sql` (`documents.summary_error`, `documents.chunk_count` + backfill). `ingest` v2 (sets `chunk_count`, last batch → `summarizing`). New `summarize` function + `_shared/summary.ts` (chunk sampling, prompt, validation) + `generateJson` in `_shared/gemini.ts`. Model `gemini-3.8-flash` (stable, 1M input; checked in the Gemini docs on 2026-11-27), structured output through `generateContent` with `responseMimeType` + `responseJsonSchema`, thought parts skipped. Android: `DocumentSummary`/`KeyPoint`/`summarySegments()` in `core:model`, Room v3 auto-migration (`summaryJson`, `summaryError`, `chunkCount`), worker step 3 (summarize; giving up ⇒ Ready + `summary_failed`), `generateSummary` + `deleteDocument` in the repository, Detail Summary/Details tabs, delete dialog, "Remove document" on Failed. `RelativeTime` moved to `core:model`, `GetRelativeTimeUseCase` to `core:domain`, `relativeTimeText` + time strings to `core:designsystem`. New shared `NumberBubble`, `RecallButtonStyle.Danger`, `RecallIcons.Trash`, `fileSizeText`. `assembleDebug` passes, 231 unit tests pass (up from 206).
  - Not verified: `_shared/summary_test.ts` (no Deno here), a live Gemini `generateContent` call, the 90 s functions timeout on a real long PDF.
  - Gotchas: the app and `ingest` v2 must ship together. An older app build would store `summarizing` and never call `summarize`. If the worker gives up on a summary while offline, the server can keep `summarizing` with no worker behind it (rare; a later "Generate summary" can't start because the button only shows on Ready). Shell heredocs still eat `\'` in Android strings; use the Edit tool for those.
- 2026-11-27: **M3 done and committed** (the user confirmed uploads work end to end after the grants fix). Server check: both documents `ready`, `processed_pages` = `page_count` = 21, chunks cover pages 1–21, `vector_dims` 768, average norm 1.000. Not demoed: a scanned PDF (expect Failed / `no_text`) and airplane-mode resume. Still unrun: the Deno chunker tests. Left out of the commit: `.idea/` changes (IDE files). **Next:** M4 (Summary). When the user asks, write `docs/milestones/M4-summary.md`. Remember explicit `grant` lines for any new table or RPC.
- 2026-11-27: **Upload "Failed at 0 %" diagnosed: missing table grants, not app code.** Supabase API logs showed **403 on every `/rest/v1/documents` call** (list, insert, update) from the device. `information_schema.role_table_grants`: `authenticated` has only REFERENCES/TRIGGER/TRUNCATE on `documents` and `chunks`. This project's default ACL for tables created by `postgres` doesn't give the Data API roles row privileges, so PostgREST refuses before RLS. This is also why the server had 0 documents after M2. Fix written: `supabase/migrations/20261127000000_api_grants.sql` (grant select/insert/update/delete to `authenticated` + `service_role`, revoke TRUNCATE from anon/authenticated). **Applied 2026-11-27 with the user's OK** (migration "api_grants"): `authenticated` now has SELECT/INSERT/UPDATE/DELETE on both tables, anon has no row access and no TRUNCATE, a test query as `authenticated` succeeds, storage.objects already had normal grants, and the security advisors show only the 2 old warnings. Gotcha for every future table (M6 chat tables) and RPC (M5 `match_chunks`): add explicit `grant` lines in the same migration.
  - Added debug-only Logcat logging (`core:data/log/DataLog.kt`, filter "Recall"): `RecallNet` (every failed Supabase call with the server's reason), `RecallUpload`, `RecallProcess` (each step, batch, retry and failure), `RecallSync` (Realtime/polling), `RecallRetry`. Silent in release; no-op in JVM tests.
- 2026-11-26 (later): **M3 migration applied and `ingest` deployed** (with the user's OK). Migration "chunks" is in the list. `chunks` has RLS on with 4 policies, pgvector is 0.8.2, `documents` is in `supabase_realtime`. The separate `chunks_document_idx` was dropped before applying because the unique key already leads with `document_id`. Security advisors show only the 2 pre-existing warnings (`rls_auto_enable()`, leaked-password protection), which the user hasn't decided on yet. Performance shows only "unused index" info on the new, empty tables. `ingest` is v1, ACTIVE, `verify_jwt` on, deployed as `ingest/index.ts` + `_shared/*`. Smoke test: no auth → gateway 401, publishable key only → the function's own 401 (it boots and imports resolve). The Gemini call hasn't been tested with a real user yet. Note: the server had **0 documents** at this point, so the M2 test uploads never reached the server (or were removed); on refresh the cache drops rows the server doesn't have, except local-only uploads (those can be retried). Added `docs/guides/M3-technical-walkthrough.html` + `.pdf` (overview, workflows A–H, code steps 3.1–3.26; built by printing the HTML with Edge headless). **Next:** the user runs the M3 demo on a device; if embedding fails, check `ingest` logs first (Gemini request shape, key).
- 2026-11-26: **M3 code complete; Supabase not applied/deployed yet, no device demo yet** (plan: `docs/milestones/M3-processing.md`, decisions 1–6 there).
  - Done: migration `20261126000000_chunks.sql` (pgvector `chunks` + HNSW + owner RLS, `documents.processed_pages`, `documents` in the Realtime publication). Edge Function `ingest` + `_shared/{config,chunker,gemini}.ts` (`gemini-embedding-001`, 768-d, normalized by us because this model doesn't normalize below 3072). Android: `ProcessDocumentWorker` chained after the upload worker (unique chain per document, `DocumentWorkScheduler`), PdfBox-Android 2.0.27.0 extraction with a text cache in `filesDir/text`, batches of 20 pages, resume from `processed_pages`, Realtime sync with polling fallback (`syncProcessingUpdates`, collected via `whileCollected` only while Library/Detail observe state), Retry (re-upload if the file never reached Storage, else re-process). New `:feature:detail` (Processing / Failed / Ready placeholder; bottom bar hidden on non-tab screens). Library sections Processing / Needs attention / Recent with stage lines and Retry. Room v2 auto-migration (`processedPages`). `assembleDebug` passes, 206 unit tests pass (up from 149). Debug APK is 26.9 MB (size before PdfBox wasn't measured).
  - Not verified: the TypeScript chunker tests (`supabase/functions/_shared/chunker_test.ts`) because Deno isn't installed here; the Gemini batch request shape (top-level `taskType`/`outputDimensionality`) against a live call; `verify_jwt` with this project's JWT keys.
  - Gotchas: M2 uploads queued under the old `document-upload` tag don't chain processing; Retry fixes them (and the M2 rows stuck at "Processing"). The ingest function returns 503 for any Gemini error, so a bad key costs 5 worker attempts before `embed_failed`. Bash heredocs with apostrophes broke on this machine; Android strings need `'`.
  - **Next:** apply the migration and deploy `ingest` (after the user's OK), run the M3 demo on a device, then tick M3.
- 2026-11-25: **M2 done** (the user marked it ready and asked to commit). No on-device demo result was reported in this session, so if anything misbehaves on a device, check the upload worker first. Added `docs/guides/M2-technical-walkthrough.html` + `.pdf` (code files in creation order, then the runtime workflows). **Next:** M3. Write `docs/milestones/M3-processing.md` once the M3 open questions are answered (Gemini key as a function secret, PdfBox-Android version, the worker shape, Realtime vs polling, the DetailProcessing/DetailFailed screens without a Detail screen yet, and retry UX).
- 2026-11-24: **M2 code complete; on-device demo not yet run** (tick M2 after it passes).
  - Decisions with the user: R1 committed first (`e1f0cc6`). Migrations are applied through the Supabase tool after asking. No upload notification. Library rows aren't clickable until Detail exists.
  - Supabase: migration `20261124000000_documents.sql` applied ("documents" in the migration list). `documents` table + owner-only RLS, `set_updated_at` trigger, private `pdfs` bucket (20 MB, `application/pdf`) with owner-folder policies. Security advisors show nothing for our objects. Two pre-existing warnings are **not ours**: `public.rls_auto_enable()` (SECURITY DEFINER, callable by anon/authenticated) and leaked-password protection being off. Ask the user before touching either.
  - Done: `:feature:library` (the worked MVI example), `core:data` Room cache (`recall.db`, schema exported to `core/data/schemas`), `DocumentRepository`, `PdfFileStore` (copies into `filesDir/pdfs/{id}.pdf`, checks the `%PDF-` header, page count via `PdfRenderer`), `UploadDocumentWorker` (`@HiltWorker`, network constraint, 5 attempts, exponential backoff), `RecallApplication` uses `HiltWorkerFactory`, sign-out clears Room + files + queued uploads, core library desugaring for `java.time`. Shared `DocumentStatusBadge`, `RecallProgressBar`, `SkeletonBlock`, `initialGrapheme()`, Plus/Upload icons. `assembleDebug` passes, 149 unit tests pass (up from 88).
  - Versions: Room 2.8.5, WorkManager 2.11.2 (2.12 not tried), androidx.hilt work/compiler 1.3.0, desugar_jdk_libs 2.1.5, supabase `storage-kt` from BOM 3.2.0.
  - Refresh rule (`planRefresh`): server rows win; rows missing on the server are deleted unless `isLocalOnly` (the worker hasn't created the server row yet); while the server still says `uploading`, the local status/progress/error is kept because only the uploading device moves it on.
  - Gotchas: after upload the status is `extracting`, so documents show "Processing" until M3. The local PDF copy is kept for M3 extraction. An upload interrupted by uninstall leaves a server row stuck at `uploading` (M3's retry/failed handling should cover it). `observeDocuments` filters by the signed-in user id. The ViewModel updates its flags **before** `_events.send(...)` because the Channel is unbuffered; `ProfileViewModel` still does it the other way round (harmless today, worth aligning). `uploadAsFlow` is an extension function: import `io.github.jan.supabase.storage.uploadAsFlow`.
  - Deviation from the M2 plan: there's no `DocumentRepositoryImplTest`. The refresh rule is a pure function with its own test (`RefreshPlanTest`), plus mapper tests. The PDF picker is launched from `LibraryRoot` on click (no `LaunchPdfPicker` event), per the CLAUDE.md event rule. Time-based logic sits in two use cases (`GetRelativeTimeUseCase`, `GetTimeOfDayUseCase`) that take an injected `java.time.Clock`, so the ViewModel still injects use cases only.
  - **Next:** the user runs the M2 demo on a device (and the M1 demo, which hasn't been rerun since R1). Then, when the user asks, write `docs/milestones/M3-processing.md`.
- 2026-11-22: **R1 refactor done** (plan: `docs/milestones/R1-multi-module.md`). Multi-module + Hilt, same app behaviour as M1.
  - Done: git repo initialised with a baseline commit of M1 (`9196f61`). `build-logic` convention plugins; modules `:app`, `:core:model`, `:core:domain`, `:core:data`, `:core:designsystem`, `:core:testing`, `:feature:auth`, `:feature:onboarding`, `:feature:profile`. Koin removed, Hilt everywhere. ViewModels use use cases. `AuthError` (rejected vs network) and `DataError.Local` added. Sign-up name/email/terms survive process death. Click navigation goes straight to callbacks. `RecallIcons` covers every icon, so material-icons-extended is gone. `assembleDebug` passes, and 88 unit tests pass (up from 50).
  - Bugs fixed on the way: the Profile avatar initial cut emoji in half (now the first grapheme). Emails with a pasted zero-width space or other invisible characters passed validation. Password length counted UTF-16 units, so emoji counted double.
  - Versions: Hilt 2.59.2 (first with AGP 9 support), KSP 2.3.4, androidx.hilt 1.3.0 (1.4 needs newer lifecycle/SDK).
  - Gotchas: the Gradle root project is now `RecallAi` (type-safe project accessors reject the space). Feature modules reach shared strings via `import com.besha.recallai.core.designsystem.R as DesignSystemR` (non-transitive R). Use cases are one class per file.
  - Not done: the M1 demo on a device hasn't been rerun since the refactor (the user should run it). The refactor itself isn't committed yet. The onboarding illustrations still have three hard-coded `sp` overrides from M1.
  - **Next:** when the user asks, write `docs/milestones/M2-upload-library.md`. Put Library in a new `:feature:library`, `documents` data in `core:data/document/`, Room in `core:data`, and the worker as a `@HiltWorker` with `HiltWorkerFactory` in `RecallApplication`.
- 2026-11-22: Big plan written. Design copied to `design/`. No app code yet. Next step: when the user asks, write `docs/milestones/M1-skeleton-auth.md`.
- 2026-11-22: **M1 done.** The user ran the demo on a device and it passed. Onboarding page 3 stays as search (user's decision). Still open: bundling the Inter + Source Serif 4 fonts needs the user's OK. **Next:** when the user asks, write `docs/milestones/M2-upload-library.md` (Room, `documents` table + RLS + storage bucket, upload worker, Library screens, the worked MVI example, and a `DispatcherProvider`).
- 2026-11-22: **Splash + onboarding added to M1.**
  - The splash is now a Compose screen that matches `design/screens/Splash.html`. The system splash is plain indigo with a transparent icon, so the hand-off doesn't jump. `MainViewModel.rootState` holds the splash for at least 1.2 s and until the session and the onboarding flag are known.
  - Onboarding (3 pages, HorizontalPager) shows on first launch while signed out. It is stored in DataStore (`app_preferences` / `onboarding_completed`). Copy and visuals are adapted to the MVP: PDFs only, and page 3 is semantic search instead of flashcards.
  - `RecallRoot` crossfades by surface only, so finishing onboarding doesn't rebuild the signed-out NavHost.
  - New shared components: `DocThumb`, `StatusBadge`, `CitationChip`, `PageIndicator`, and `RecallIcons` (the design's own stroke icons). They're reusable in M2–M6.
  - 50 unit tests pass.
- 2026-11-22: **M1 code complete; on-device demo not yet run** (tick M1 once the sign up → restart → sign out demo passes).
  - Done: Koin, supabase-kt auth with session restore, `RecallTheme` from the tokens (light and dark, no dynamic color), system splash held until the session loads, signed-out `AuthNavHost` / signed-in `MainScaffold` with 4 tabs (Library, Search and Ask are placeholders), Sign in, Sign up (strength bar, terms, "Check your inbox" dialog), Profile with confirmed sign-out. `assembleDebug` passes, and 43 unit tests pass (validator + 3 ViewModels).
  - Versions: Kotlin 2.2.10 (built into AGP 9.0.1), Compose BOM 2025.09.00, core-ktx 1.17.0, lifecycle 2.9.4, activity 1.11.0, navigation 2.9.4, Koin 4.1.1, supabase-kt 3.2.0 + Ktor OkHttp 3.2.3. The template's core 1.19 / lifecycle 2.11 need compileSdk 37 + AGP 9.1, so don't bump them without also bumping AGP and installing SDK 37.
  - Deviations from the M1 plan: JUnit5 runs through `useJUnitPlatform()` with no mannodermaus plugin (fine for JVM unit tests). No `DispatcherProvider` yet because nothing uses a non-main dispatcher (add it in M2 with Room/WorkManager). The app class is named `RecallApplication`. The splash uses the system SplashScreen API with a vector logo.
  - Pending: Inter + Source Serif 4 font files need the user's OK to download (see the TODO in `ui/theme/Type.kt`). The "Confirm email" setting in Supabase is still the user's choice; the app handles both.
  - Gotcha: `local.properties` must contain `SUPABASE_URL` and `SUPABASE_PUBLISHABLE_KEY` or the build fails with a clear message.
- 2026-11-22: M1 plan written and awaiting approval. The Supabase project "Recall Ai" is empty and healthy. The app will use its publishable key from `local.properties`. Open item: the user decides on the "Confirm email" setting (off recommended for dev). Font downloads need the user's OK.
