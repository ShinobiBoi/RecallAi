# M4: Summary (Level 2 plan)

**Goal:** add `summarizing` as the last pipeline step. A new `summarize` Edge Function writes an AI summary with key points and page numbers. The Detail screen of a Ready document gets **Summary** and **Details** tabs, and the user can delete a document everywhere (server row, chunks, Storage file, cache, local files).
**Demo:** upload a PDF and watch *Extracting → Embedding → Summarizing → Ready*. Open it: the Summary tab shows the AI summary with numbered markers and the key points with page chips. Details shows file name, pages, size, date added, passages indexed and status. Delete removes it from the Library, from `documents`, `chunks` and Storage. The two M3 documents get a summary through "Generate summary".
**Out of this milestone:** the Ask tab and "Ask about this document" (M6), "Open original" and tapping a page chip to open the viewer (M6), search (M5), suggested tags, Collection/Tags rows, Flashcards/Quizzes tabs (out of scope).

## Decisions made with the user (2026-11-27)
1. **The Ask tab is hidden until M6.** M4 shows only Summary and Details.
2. **A summary failure doesn't fail the document.** It stays Ready (search and chat still work). The Summary tab shows "Summary couldn't be generated" with **Try again**.
3. **Backfill by button.** A Ready document with no summary shows **Generate summary** on its Summary tab. Try again after a failure uses the same path.
4. **Delete lives on Detail only:** "Delete document" on the Details tab and "Remove document" on the Failed screen (hidden since M3), both behind a confirm dialog.
5. Same rule as M3: the migration and the function are written to `supabase/` first, and **I ask right before each apply and deploy.**

## Steps

### 1. Supabase migration (`supabase/migrations/20261127100000_summary.sql`)
- `documents.summary_error text`: set (to `summary_failed`) only when the summary step gave up on a Ready document. Cleared when a summary is written or requested again.
- `documents.chunk_count int not null default 0`, for "Passages indexed". Backfilled from `chunks` for the existing rows (`update documents d set chunk_count = (select count(*) from chunks c where c.document_id = d.id)`).
- `summary jsonb` already exists (M2): shape `{ "text": "...[1]...", "key_points": [{ "text": "...", "page": 12 }] }`.
- No new table, so no new grants. RLS is unchanged.
- Apply (after your OK), then run the security advisors.

### 2. Edge Functions
- **`ingest` change:** after each batch it sets `chunk_count` (a `count` head query for the document). The last batch now sets `status = summarizing` instead of `ready`. A call on a `summarizing` or `ready` document returns 200 with the current status (idempotent).
- **`_shared/config.ts`:** `SUMMARY_MODEL` (a current Flash-class Gemini model; the id is checked against the Gemini docs before deploy), `SUMMARY_INPUT_TOKENS ≈ 120_000`, `KEY_POINTS_MIN = 3`, `KEY_POINTS_MAX = 6`.
- **`_shared/gemini.ts`:** add `generateJson(prompt, schema)` using `generateContent` with `responseMimeType: application/json` and a `responseSchema`. Same retry/backoff on 429 and 5xx as embeddings.
- **`_shared/summary.ts`** (pure, testable):
  - `selectChunks(chunks, budgetTokens)`: all chunks in page order when they fit; otherwise an evenly spaced sample across the whole document, so the end of a long PDF isn't dropped.
  - `buildSummaryPrompt(pages)`: sources labelled `[page N]`. Instructions: use only this text, write 3–5 sentences, give 3–6 key points each with the single page that supports it, mark the summary sentence that a key point supports with `[n]`.
  - `validateSummary(raw, pageCount)`: drops key points whose page is outside `1..page_count` or wasn't in the input, renumbers them, and strips `[n]` markers that no longer point at a key point. No text or no key points left ⇒ invalid.
- **New `summarize`** (`verify_jwt` on, caller's JWT, no service-role key): `POST /summarize { document_id }`.
  - Document missing ⇒ 404. `ready` with a summary ⇒ 200 with it (idempotent). Anything other than `summarizing` ⇒ 409 `not_summarizing`.
  - Reads the document's chunks (`page, chunk_index, content`), selects, prompts, validates (one retry if the output is invalid).
  - Success ⇒ `summary = {...}`, `summary_error = null`, `status = ready`, `progress = 100` ⇒ 200 `{ status, summary }`.
  - Gemini or database failure ⇒ 503 `summary_failed` (the document is left in `summarizing`; the worker decides, as in M3).
- Deploy `ingest` v2 and `summarize` v1 (after your OK).

### 3. Model + domain
- `core:model`: `DocumentSummary(text: String, keyPoints: List<KeyPoint>)`, `KeyPoint(text: String, page: Int)`. `Document` gets `summary: DocumentSummary?`, `summaryFailed: Boolean`, `chunkCount: Int`.
- `DocumentRepository` additions:
  - `generateSummary(id): EmptyResult<DataError>`: server and Room go to `summarizing` (`summary_error = null`), then the process worker is enqueued.
  - `deleteDocument(id): EmptyResult<DataError>`.
- `GetRelativeTimeUseCase` moves from `feature:library` to `core:domain/usecase` (Detail shows "Added today" too).
- `feature:detail/domain/usecase`: `GenerateSummaryUseCase`, `DeleteDocumentUseCase`.

### 4. Data (`core:data`, all `internal`)
- `DocumentDto`: `summary` (a `SummaryDto` with `@SerialName("key_points")`), `summary_error`, `chunk_count`. `DocumentEntity`: `summaryJson: String?`, `summaryError: String?`, `chunkCount: Int`. **Room schema version 3** with an auto-migration (three new columns). The mappers decode the summary JSON; a malformed one maps to null (and is logged), never a crash.
- `mergeServerChange` also copies `summary`, `summary_error` and `chunk_count`, so Realtime brings the summary in live.
- `ProcessDocumentWorker` gets step 3, **Summarize**: after the last ingest batch returns `summarizing`, it calls `summarize`. If the worker starts on a document that is already `summarizing` (resume, or Generate summary), it skips extract and embed and goes straight to this step.
  - Retryable failure ⇒ `Result.retry()`. Out of attempts or non-retryable ⇒ **not** `failed`: server and Room get `status = ready`, `summary_error = summary_failed` (best effort on the server).
  - The functions call gets a longer timeout (about 90 s) because generation over a long document can take tens of seconds. supabase-kt's default request timeout is much shorter.
- `SummarizeRemoteDataSource` (beside `IngestRemoteDataSource`), through `safeSupabaseCall`.
- `deleteDocument(id)`:
  1. Cancel the document's unique work chain.
  2. If the row exists on the server: remove `pdfs/{user_id}/{id}.pdf` from Storage (a missing file counts as done), then delete the `documents` row (chunks go by cascade). Storage comes first so a failure never leaves an orphaned file behind a deleted row.
  3. Then locally: the Room row, the local PDF copy and the text cache.
  - A local-only upload (never reached the server) is cleaned up locally only. Offline or a server error ⇒ `DataError.Network`, nothing is removed, and Detail shows a snackbar.
- `DocumentWorkScheduler.enqueueProcess(id)` is reused for Generate summary.

### 5. Detail (`:feature:detail`), design `DetailSummary.html` / `DetailInfo.html`
- Ready state: a tab row (`PrimaryTabRow` restyled as `.tabs`) with **Summary** and **Details**. The selected tab lives in `DetailState` and in `SavedStateHandle`.
- **Header card** (both tabs): PDF thumb, file name, "48 pages · 6.2 MB · Added today", Ready badge.
- **Summary tab:**
  - "AI summary" label, the text in Source Serif (`.sf`) with `[n]` rendered as the small numbered bubble (`.num`, via an `AnnotatedString` with inline content).
  - "Key points": numbered rows with a page chip (`p.12`). **In M4 the chip isn't clickable** (the viewer is M6).
  - States: *Summarizing* (a short skeleton plus "Writing the summary…"), *Missing* (Generate summary button), *Failed* ("Summary couldn't be generated" + Try again), *Ready*.
  - Hidden: suggested tags, "Ask about this document".
- **Details tab:** key-value rows File, Pages, Size, Added (full date, "20 Nov 2026"), Passages indexed (`chunkCount`, grouped digits), Status (badge). Then a **Delete document** error-tonal button. Hidden: Collection, Tags, "Open original".
- **Delete:** a confirm dialog ("Delete “title”? The PDF, its summary and its search index are removed. This can't be undone.") ⇒ `DeleteDocumentUseCase` ⇒ on success the existing `DocumentGone` path leaves the screen; on failure a snackbar. The button shows a spinner and is disabled while deleting.
- **Processing:** the stage list gets the third row, *Summarizing* (Now / Waiting / Done).
- **Failed:** shows "Remove document" (same confirm dialog).
- New actions: `OnTabSelect(tab)`, `OnGenerateSummaryClick`, `OnDeleteClick`, `OnDeleteConfirm`, `OnDeleteDismiss`.

### 6. Library (`:feature:library`)
- The Summarizing stage line: "Summarizing…" in the Processing section. Nothing else changes.

### 7. Design system + strings
- Shared `KeyValueRow`, `NumberBubble` and a `formatFileSize` helper in `core:designsystem` if they don't exist yet (Library already shows sizes, so reuse whatever it uses).
- Strings in each module's `strings.xml`. Light and dark previews for every Summary state, the Details tab and the delete dialog.

### 8. Tests (JUnit5 + AssertK + Turbine + fakes)
- Kotlin: summary DTO ⇄ entity ⇄ model mappers (malformed JSON ⇒ null), Room `mergeServerChange` with summary fields, the summary-text marker parser (`[n]` ⇒ bubble spans, a stray `[9]` stays as text), `DetailViewModel` (tabs, the four summary states, Generate summary, delete success ⇒ gone, delete failure ⇒ snackbar, double tap on confirm sends one delete), `GetRelativeTimeUseCase` (moved test). Fakes in `:core:testing` gain the new repository methods.
- TypeScript: `summary_test.ts` for `selectChunks` and `validateSummary`, run with `deno test` if Deno gets installed (otherwise checked by the demo, as in M3).

## Files (main ones)
- `supabase/migrations/20261127100000_summary.sql`, `supabase/functions/summarize/index.ts`, `supabase/functions/ingest/index.ts`, `supabase/functions/_shared/{config,gemini,summary}.ts`
- `core/model/.../Document.kt`, `DocumentSummary.kt`
- `core/domain/.../repository/DocumentRepository.kt`, `usecase/GetRelativeTimeUseCase.kt` (moved)
- `core/data/.../document/{DocumentDto,DocumentMappers,RefreshPlan,DocumentRepositoryImpl}.kt`, `database/{DocumentEntity,RecallDatabase}.kt` (v3), `document/process/{ProcessDocumentWorker,SummarizeRemoteDataSource}.kt`
- `core/designsystem/.../components/{KeyValueRow,NumberBubble}.kt`
- `feature/detail/...` (tabs, summary, details, delete), `feature/library/...` (stage line, use-case import)

## Verification
1. `assembleDebug` passes, and all unit tests pass (the count goes up from 206).
2. The migration is applied, the existing documents have the right `chunk_count` (27 and 20), and the advisors show nothing new of ours.
3. `ingest` v2 and `summarize` v1 are deployed, and their logs show successful calls during the demo.
4. On a device: upload a text PDF ⇒ Extracting ⇒ Embedding ⇒ **Summarizing** ⇒ Ready, live in Library and Detail. The Summary tab shows the text with markers and 3–6 key points, and every page is within the PDF.
5. Open an M3 document ⇒ Generate summary ⇒ Summarizing ⇒ a summary appears without leaving the screen.
6. Details shows the right file name, pages, size, date and "Passages indexed" equal to `select count(*) from chunks where document_id = …`.
7. Delete ⇒ back to the Library, with the row gone. In Supabase the `documents` row, its `chunks` and the Storage file are all gone. After reinstalling, it doesn't come back.
8. Delete with airplane mode on ⇒ snackbar, nothing removed. Delete while a document is still processing ⇒ the worker stops, and nothing reappears.

## Risks / open points
- **Long documents vs. time limits:** a 300-page PDF could be about 300k tokens. The ~120k-token sample keeps the request and the Edge Function wall time bounded. If generation still times out, lower the budget in `config.ts`.
- **Page accuracy:** the model can name a wrong page. Validation only catches pages outside the input; a plausible but wrong page passes. The demo check is reading two or three key points against the PDF.
- **Free-tier Gemini limits:** one generate call per document is cheap, but the worker's 5 attempts are shared across embed and summarize. If summaries often fail after a slow embed, give the summary step its own retry count.
- The Gemini model id and the `responseSchema` request shape are checked against the current Gemini API docs before deploy.

## Deviations from this plan (2026-11-27, during coding)
- **Model and request shape:** `SUMMARY_MODEL = "gemini-3.8-flash"`. The current `generateContent` reference uses `responseJsonSchema` (not `responseSchema`), so the request uses that. Thinking stays at the model's default level; thought parts are skipped when reading the answer.
- **Summarizing shows the tabs, not the processing ring.** The document is already indexed by then, so Detail switches to Summary/Details with "Writing the summary…" on the Summary tab. This covers both a new upload and "Generate summary" with one state. The processing screen's third stage row (Summarizing) therefore only ever shows Waiting or Skipped.
- **Error codes from `summarize`:** a non-retryable Gemini error (blocked prompt, bad key) answers 400 `summary_rejected`, so the worker gives up right away instead of using all 5 attempts.
- **Delete order:** for a document already on the server, Storage file → row → cancel work → local. For a local-only upload, cancel work first, then best-effort server cleanup, then local.
- **No "Added today" wording:** the header reads "48 pages · 6.2 MB · 3 hours ago" (shared relative-time strings). The Details tab shows the full date.
- **Moved shared pieces:** `RelativeTime` → `core:model`, `GetRelativeTimeUseCase` → `core:domain/usecase`, `relativeTimeText` + time strings → `core:designsystem`. The time-of-day test is now its own file in `:feature:library`.
- Key points are numbered (matching the `[n]` markers) and have a non-clickable `p.N` chip. `KeyValueRow` stays internal to `:feature:detail` (one feature).
