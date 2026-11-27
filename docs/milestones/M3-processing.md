# M3: Processing (Level 2 plan)

**Goal:** after upload, the app extracts text per page with PdfBox-Android in a worker. The `ingest` Edge Function chunks the text, embeds it with Gemini (768-d) and stores it in pgvector. Status and progress reach the app through Realtime, with polling as a fallback. Failures show a clear message and a Retry button.
**Demo:** upload a PDF. The Library and the new Detail screen show *Extracting → Embedding* with progress, then **Ready**. The `chunks` table in Supabase has rows with embeddings. A scanned PDF (no text layer) shows **Failed** with "Scanned PDFs aren't supported yet" and a Retry button.
**Out of this milestone:** summaries and the summarizing stage, the Detail Summary/Details tabs, delete (all M4), search (M5), chat (M6).

## Decisions made with the user (2026-11-26)
1. `GEMINI_API_KEY` is already set as an Edge Function secret by the user. The function reads it with `Deno.env.get`, and it never appears in the app or in git.
2. **New `:feature:detail` now**, with only the Processing, Failed and Ready-placeholder states. Library rows become tappable. M4 adds the tabs and delete to the same screen.
3. M3's pipeline is **extracting → embedding → ready**. M4 adds `summarizing` before `ready`. Documents processed in M3 have no summary (M4 can backfill them).
4. The worker sends **batches of about 20 pages** per `ingest` call. Each call is idempotent, and a retry resumes after the last finished batch.
5. **Retry restarts from extraction.** It uses the local PDF copy, or downloads it from Storage if the copy is gone. "Replace file" is hidden. "Remove document" stays hidden until M4 builds delete.
6. Migrations and functions are written to `supabase/` and then applied/deployed with the Supabase tool. **I ask right before each apply and deploy.**

## Steps

### 1. Supabase migration (`supabase/migrations/20261126000000_chunks.sql`)
- `create extension if not exists vector with schema extensions;`
- `public.chunks`: `id uuid pk default gen_random_uuid()`, `document_id uuid not null references documents(id) on delete cascade`, `user_id uuid not null default auth.uid() references auth.users on delete cascade`, `page int not null`, `chunk_index int not null`, `content text not null`, `token_count int not null`, `embedding extensions.vector(768) not null`, `created_at`. Unique `(document_id, page, chunk_index)`, so a re-sent batch replaces its rows instead of duplicating them.
- HNSW index on `embedding` with `vector_cosine_ops`, plus an index on `(document_id)`.
- RLS on, with 4 owner-only policies (`user_id = (select auth.uid())`), the same as `documents`.
- `documents.processed_pages int not null default 0`: the resume point for ingest. The server is the source of truth, so a retry on another device resumes correctly.
- Realtime: `alter publication supabase_realtime add table public.documents;` (RLS limits each user to their own rows).
- Apply (after your OK), then run the security advisors and fix anything that is ours.

### 2. Edge Function `ingest` (`supabase/functions/ingest/`, TypeScript, `verify_jwt` on)
- `_shared/config.ts`: the single place for model ids and limits: `EMBEDDING_MODEL = "gemini-embedding-001"`, `EMBEDDING_DIMS = 768`, `CHUNK_TOKENS ≈ 800`, `OVERLAP_TOKENS ≈ 100`, `EMBED_BATCH = 100`.
- `_shared/chunker.ts` (pure, testable): splits one page's text into chunks of about 800 tokens (estimated as chars / 4) with about 100 tokens of overlap, breaking on paragraph, then sentence, then word boundaries. **A chunk never crosses a page.** Blank pages produce no chunks.
- `_shared/gemini.ts`: `batchEmbedContents` with `taskType: RETRIEVAL_DOCUMENT` and `outputDimensionality: 768`. It retries 429 and 5xx with backoff, up to 3 times.
- Request: `POST /ingest { document_id, pages: [{page, text}], first_page, last_page, total_pages }`.
- Flow: a Supabase client is created **with the caller's JWT** (so RLS applies and no service-role key is used) → check that the document exists and belongs to the caller → status `embedding` → chunk → embed → upsert chunks → `processed_pages = last_page`, `progress = last_page * 100 / total_pages` → if `last_page == total_pages`: status `ready`, progress 100.
- Errors: it returns a JSON `{ error: code }` with a matching HTTP status. Gemini failures are `embed_failed` (retryable 5xx/429 → 503), and a bad request is 400. The function does **not** mark the document failed on a retryable error. The worker decides once it runs out of retries.
- Deploy (after your OK) with the Supabase tool.

### 3. Build
- `libs.versions.toml`: `com.tom-roush:pdfbox-android` (latest 2.0.x that builds on SDK 36), supabase `realtime-kt` and `functions-kt` from the BOM.
- New module `:feature:detail` (`recallai.android.feature`), added to `settings.gradle.kts` and `:app`.
- `SupabaseModule`: `install(Realtime)`, `install(Functions)`.
- `PDFBoxResourceLoader.init(context)` once (from an `@Inject` initializer called in `RecallApplication.onCreate`).

### 4. Model + domain
- `Document` gets `error: DocumentError?` and `processedPages: Int`.
- `core:model/DocumentError` enum: `NO_TEXT` (scanned), `PDF_LOCKED`, `EXTRACT_FAILED`, `EMBED_FAILED`, `UPLOAD_FAILED`, `FILE_MISSING`, `UNKNOWN`. It maps from the server's lower-case code, and unknown codes become `UNKNOWN`.
- `DocumentRepository` additions:
  - `observeDocument(id): Flow<Document?>`
  - `syncProcessingUpdates()`: suspends until cancelled. While any document is in progress, it listens to Realtime changes on `documents` and upserts them into Room. If Realtime fails, it polls `refresh()` every 5 s.
  - `retryProcessing(id): EmptyResult<DataError>`
- Shared use cases in `core:domain/usecase` (used by library **and** detail): `SyncProcessingUpdatesUseCase`, `RetryProcessingUseCase`. `feature:detail/domain/usecase/ObserveDocumentUseCase`.

### 5. Data (`core:data`, all `internal`)
- `document/process/PdfTextExtractor` (on `@Dispatcher(IO)`): opens the local PDF with PdfBox and returns text page by page (`PDFTextStripper` with start/end page) as a sequence, so the whole file's text is never held at once. `InvalidPasswordException` → `PDF_LOCKED`, other `IOException`s → `EXTRACT_FAILED`.
- `document/process/ExtractedTextStore`: writes the extracted pages to `filesDir/text/{id}.json` so the embedding phase and its retries don't re-extract. It is deleted on `ready`, on sign-out and on retry.
- `document/process/ProcessDocumentWorker` (`@HiltWorker`, network constraint, exponential backoff, 5 attempts). It runs **after** the upload worker as a unique chain (`upload → process`) per document id:
  1. **Extract** (status `extracting`): make sure the PDF is local (download from Storage if missing; if the file is gone there too → `FILE_MISSING`). Extract every page and write progress to Room and to the server about every 10 %. If every page is blank → `NO_TEXT`.
  2. **Embed** (status `embedding`): read `processed_pages` from the server, then send the remaining pages in batches of 20 to `ingest` via `functions-kt` (user JWT). After each batch, update Room from the response.
  3. On `ready`: delete the text cache. The local PDF is kept, because the M6 viewer uses it.
  - Retryable network/5xx errors → `Result.retry()`. After the last attempt, or on a non-retryable error → `failed` + error code, locally and on the server (best effort).
- `UploadScheduler` becomes `DocumentWorkScheduler`: `enqueueUploadAndProcess(id)` and `enqueueProcess(id)` (for retry), plus `cancelAll()`.
- `retryProcessing(id)`: if the server row never got past `uploading` → re-enqueue the upload chain. Otherwise → set server + Room to `extracting`, progress 0, `processed_pages` 0, error null, delete its chunks, clear the text cache and enqueue the process worker. This also rescues the M2 rows stuck at `uploading` or `extracting`.
- `DocumentDto` / entity / mappers: add `processed_pages`. Room schema **version 2** with an auto-migration (one new column).
- Sign-out also clears the text cache and the process work.

### 6. Library (`:feature:library`), design `LibraryProcessing.html`
- Header subtitle "N documents in progress" while any document is processing.
- Sections: **Processing** (in-progress documents), **Needs attention** (failed, with a small "Retry" tonal button), then the rest as today. With no processing or failed documents, the list looks like M2.
- Row subtitle per stage: "Uploading · 40%", "Extracting text · page 9 of 41", "Embedding · 62%", "Failed · <short reason>".
- Rows are tappable → `onOpenDocument(id)` (lambda wired in `:app` to Detail).
- `LibraryViewModel` collects `SyncProcessingUpdatesUseCase` while the screen is active. New action `OnRetryClick(id)`. A retry error shows a snackbar through a `LibraryEvent`.
- The image row and the type chips from the design stay hidden (PDF only).

### 7. Detail (`:feature:detail`, new), design `DetailProcessing.html` / `DetailFailed.html`
- Route `DetailRoute(documentId: String)`, `NavGraphBuilder.detailGraph(onBack)`, wired in `:app`.
- `DetailState / DetailAction / DetailViewModel / DetailRoot / DetailScreen`. The id comes from `SavedStateHandle`.
- Top bar with back and the title. **No tabs in M3** (M4 adds Summary / Ask / Details).
- **Processing:** a progress ring with %, a "Processing" badge, "Reading your document", and the line "You can leave; processing continues in the background." (no ETA, no "we'll tell you", because there is no notification). Two stage rows: *Extracting text* (page x of y / Done) and *Embedding passages* (x% / Now / Waiting). The third row, Summarizing, arrives in M4. A "Keep browsing library" button goes back.
- **Failed:** a "Failed" badge, a title and message per `DocumentError` (e.g. NO_TEXT → "Scanned PDFs aren't supported yet"), stage rows showing where it stopped and "Skipped" for the rest, an "Error: <CODE>" caption (the design's "Attempt 2 of 3" is dropped because attempts aren't tracked) and a **Retry** button. "Replace file" and "Remove document" are hidden.
- **Ready:** a "Ready" badge and a "Summary will appear here" placeholder (replaced in M4).
- **Not found** (deleted or signed out): go back.
- Collects `SyncProcessingUpdatesUseCase` while visible.

### 8. Design system + strings
- Shared `StageRow` (number/check/spinner icon, title, detail, trailing state) and `ProgressRing` in `core:designsystem/components`, because Detail uses them now and Library/M4 will too. Add the check and alert glyphs to `RecallIcons` if they're missing.
- `DocumentError.toUiText()` (title + message) in `core:designsystem/util`, shared by both features.
- Strings in each module's `strings.xml`, light and dark previews for every state.

### 9. Tests (JUnit5 + AssertK + Turbine + fakes)
- Kotlin: the page-batching function (`planBatches(totalPages, processedPages, size)`), `DocumentError` mapping (unknown code → UNKNOWN), DTO/entity mappers with `processed_pages`, `RetryProcessingUseCase`, `LibraryViewModel` sections/retry, `DetailViewModel` (processing → ready, failed → retry, not found). Fakes in `:core:testing` are updated for the new repository methods.
- TypeScript: `chunker.ts` unit tests with `deno test`, if Deno is installed locally (otherwise they're checked by reading and by the end-to-end demo).

## Files (main ones)
- `supabase/migrations/20261126000000_chunks.sql`, `supabase/functions/ingest/index.ts`, `supabase/functions/_shared/{config,chunker,gemini}.ts`
- `core/model/.../Document.kt`, `DocumentError.kt`
- `core/domain/.../repository/DocumentRepository.kt`, `usecase/{SyncProcessingUpdates,RetryProcessing}UseCase.kt`
- `core/data/.../document/process/{PdfTextExtractor,ExtractedTextStore,ProcessDocumentWorker,IngestRemoteDataSource}.kt`, `DocumentWorkScheduler.kt`, `RecallDatabase.kt` (v2), `SupabaseModule.kt`
- `core/designsystem/.../components/{StageRow,ProgressRing}.kt`, `util/DocumentErrorText.kt`
- `feature/library/...` (sections, retry, row click), `feature/detail/...` (new), `app/...` (wiring)

## Verification
1. `assembleDebug` passes, and all unit tests pass (the count goes up from 149).
2. Migration applied. `list_tables` shows `chunks` with RLS on. The security advisors show nothing new of ours.
3. `ingest` deployed. Its logs show successful calls during the demo.
4. On a device: upload a ~20-page text PDF → the Library shows Uploading → Extracting (page x of y) → Embedding (%) → Ready without a manual refresh. Detail shows the same live.
5. In Supabase: `select count(*), min(page), max(page) from chunks where document_id = …` matches the PDF, and `vector_dims(embedding) = 768`.
6. Upload a scanned PDF → Failed with the scanned-PDF message. Retry → it fails again with the same message (expected).
7. Turn on airplane mode during embedding → the document stays in Embedding. Turn it off → it resumes from the last batch (no duplicate chunks; the unique key holds) and reaches Ready.
8. The M2 documents stuck at "Processing" → Retry from Detail → they reach Ready.

## Risks / open points
- **Gemini free-tier rate limits** on large PDFs: batches are spaced by the worker's backoff. If 429s are frequent, lower the batch size.
- **PdfBox-Android adds a few MB to the APK.** I'll report the APK size before/after.
- The `gemini-embedding-001` model id is checked against the current Gemini API docs before deploy, and lives only in `_shared/config.ts`.

## Deviations from this plan (2026-11-26, during coding)
- `PDFBoxResourceLoader.init` is called inside `PdfTextExtractor` (idempotent) instead of from `RecallApplication`, so `:app` doesn't need to see `core:data` internals.
- `UploadScheduler` became `DocumentWorkScheduler` (`core:data/document/`), as planned, with one unique chain per document (`document-work-{id}`).
- Live sync is a `whileCollected { syncProcessingUpdates() }` on each screen's state flow (`core:domain/util/FlowExt.kt`), so it stops with `WhileSubscribed(5_000)`. With Realtime working there is also a 15 s safety poll; without Realtime it polls every 5 s.
- Realtime updates merge only status/progress/error/pages/title into the cached row (`mergeServerChange`); inserts and deletes trigger a full refresh.
- Library "Recent" now lists only Ready documents; in-progress and failed ones are in their own sections.
- The "Error: CODE" caption shows the enum name (e.g. `NO_TEXT`).
- The TypeScript chunker tests are written but not run (no Deno on this machine).

