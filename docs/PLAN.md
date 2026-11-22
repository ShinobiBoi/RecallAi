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
- Light + dark theme from the design tokens

**Out of scope:** images/OCR, scanned PDFs without a text layer, DOCX/TXT, notes, flashcards, quizzes, collections, tags, Google sign-in, sharing, offline chat/search. (First-run onboarding was added on 2026-11-22 at the user's request and is part of M1.)

## 2. Key decisions

| Decision | Why |
|---|---|
| Kotlin + Jetpack Compose + Material 3 | Modern native Android UI. M3 is restyled to match the design. |
| Single Gradle module, `ui / domain / data` packages | Keeps the MVP simple. Layer rules are enforced by convention and review, not by modules. |
| MVI with **State / Action / Event** (android-presentation-mvi skill) | One-way data flow that is easy to test. Matches the installed skill. |
| **Koin** for DI | Matches the installed skill. Less boilerplate than Hilt, and no annotation processing. |
| Coroutines + Flow | Standard async and reactive streams from Room to the UI. |
| **supabase-kt** (Auth, Postgrest, Storage, Functions, Realtime) | Official Kotlin client. Built on Ktor, which the data-layer skill also uses. |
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

## 3. Package structure (single module `app`, `com.besha.recallai`)

```
core/            Result, DataError, UiText, DispatcherProvider, Koin modules (di/)
domain/          pure Kotlin, no Android imports
  model/         Document, DocumentStatus, Summary, Chunk/Passage, ChatSession, ChatMessage, Citation, User
  repository/    AuthRepository, DocumentRepository, SearchRepository, ChatRepository (interfaces)
  usecase/       only where real logic exists (e.g. ValidatePdf)
data/
  local/         Room db, entities, DAOs
  remote/        supabase client, DTOs, edge-function APIs (incl. SSE)
  pdf/           PdfTextExtractor (PdfBox), PdfFileCache
  worker/        ProcessDocumentWorker
  mapper/        DTO ↔ entity ↔ domain
  repository/    implementations
ui/
  theme/         Color, Type, Shape, ExtendedColors, RecallTheme
  components/    shared composables (DocCard, StatusBadge, CitationChip, ...)
  navigation/    routes, NavHost, bottom bar
  feature/       auth, library, detail, chat, viewer, search, profile
                 each: XState, XAction, XEvent, XViewModel, XRoot, XScreen
supabase/        (repo root) migrations/ and functions/ (ingest, summarize, search, chat)
```

Dependency direction is `ui → domain ← data`. `ui` never imports `data`.

## 4. MVI convention (summary)

- **`XState`** is an immutable data class holding everything the screen renders. It is exposed as `StateFlow<XState>`.
- **`XAction`** is a sealed interface of user intents (clicks, text changes) sent to `XViewModel.onAction(action)`.
- **`XEvent`** is a sealed interface of one-off effects (navigate, show a snackbar). It is sent through a `Channel` and collected with `ObserveAsEvents`.
- **`XRoot`** gets the ViewModel through `koinViewModel()`, collects state and events, and passes navigation callbacks. **`XScreen`** is stateless (`state`, `onAction`) and previewable.
- The worked example comes in **M2** (Library).

## 5. Data model (overview, no SQL yet)

Every table has `user_id uuid` and the RLS policy `user_id = auth.uid()` for select, insert, update and delete.

| Table | Key columns |
|---|---|
| `documents` | id, user_id, title, file_name, storage_path, size_bytes, page_count, status (`uploading`, `extracting`, `embedding`, `summarizing`, `ready`, `failed`), progress (0–100), error, summary jsonb `{text, key_points:[{text, page}]}`, created_at, updated_at |
| `chunks` | id, document_id (cascade), user_id, page, chunk_index, content, token_count, embedding `vector(768)` + HNSW index |
| `chat_sessions` | id, user_id, document_id (nullable; null means "Everything"), title, created_at |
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
App ─► /functions/search {query, document_id?} ─► embed query ─► rpc match_chunks(k, threshold)
    ─► passages [{document, page, snippet, score}]

CHAT (RAG)
App ─► /functions/chat {session_id, question, document_id?}  (SSE)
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

- [ ] **M2: Upload + library**
  - Goal: add the `documents` table, the storage bucket with RLS, Room cache and the repository. Pick a PDF, validate it, and upload it through WorkManager. Build the Library list, empty and loading states. Includes the **worked MVI example**.
  - Demo: upload a PDF, see it appear right away with "Uploading", then see it listed after reinstalling or on another device.
  - Depends on: M1.
  - Screens: Main (Library), LibraryEmpty, LibraryLoading, AddContent (PDF only).

- [ ] **M3: Processing**
  - Goal: extract text per page with PdfBox in the worker. Build the `ingest` Edge Function (chunk, embed, store in pgvector), status and progress through Realtime, a failure state and retry.
  - Demo: upload a PDF, watch the stages advance in the Library and Detail screens, reach Ready, and see the chunks with embeddings in Supabase. A scanned PDF shows Failed with a clear message.
  - Depends on: M2 and a Gemini API key set as a function secret.
  - Screens: LibraryProcessing, DetailProcessing, DetailFailed.

- [ ] **M4: Summary**
  - Goal: build the `summarize` function (summary + key points with pages) as the final pipeline step. Build the Detail screen with Summary and Details tabs and delete.
  - Demo: open a Ready document and see the AI summary and key points with page chips. Details shows file info, and delete removes the document everywhere.
  - Depends on: M3.
  - Screens: DetailSummary, DetailInfo.

- [ ] **M5: Semantic search**
  - Goal: build the `match_chunks` RPC, the `search` function, and the Search screen with recent queries and results grouped by document with match %.
  - Demo: search a paraphrase that appears in no document word-for-word and get the right passages ranked with page and score. Tapping a result opens the document.
  - Depends on: M3. Viewer deep-link is added in M6.
  - Screens: Search, SearchResults.

- [ ] **M6: Chat + citations + viewer**
  - Goal: add `chat_sessions` and `chat_messages`, the `chat` SSE function, and the Ask tab with a scope selector (this document or everything). Build streaming bubbles, citation chips, the no-answer state, and the PDF viewer at the cited page. Connect the search results to the viewer.
  - Demo: ask a question, watch the answer stream in, tap citation [1] to open the PDF at that page, go back, and find the chat history still there.
  - Depends on: M3 (M4/M5 not required).
  - Screens: AskEmpty, AskStreaming, AskAnswer, AskNoAnswer, AskScope, DetailAsk, Viewer.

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
