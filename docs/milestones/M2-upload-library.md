# M2: Upload + library (Level 2 plan)

**Goal:** The `documents` table and private `pdfs` bucket with RLS, a Room cache, and a `DocumentRepository`. The user picks a PDF, it is validated (≤ 20 MB, ≤ 300 pages) and uploaded by a WorkManager worker. The Library screen shows the list, empty and loading states. This is the **worked MVI example** for the project.
**Demo:** upload a PDF → it appears at once with an "Uploading" badge and a progress bar → after the upload it shows "Processing" → uninstall/reinstall (or another device), sign in, and it is listed again.
**Out of this milestone:** text extraction, chunking, embeddings, Realtime progress, Retry, the "Processing / Needs attention" layout (all M3); Detail screen and delete (M4).

## Decisions made with the user (2026-11-24)
- R1 committed first as its own commit (`e1f0cc6`).
- Migrations are written to `supabase/migrations/` **and** applied to "Recall Ai" with the Supabase tool. I ask right before applying.
- **No notification** while uploading: a plain background worker with a network constraint and retries. Progress shows only in the Library list.
- Library rows are **not clickable** in M2 (no chevron). M3/M4 wire them to Detail.

## Known M2 limitation
After a successful upload the worker sets the status to `extracting`, so the document shows **"Processing" until M3** builds the pipeline. The local copy of the PDF is kept in app storage for the M3 extraction step.

## Steps

### 1. Supabase (`supabase/migrations/20261124000000_documents.sql`)
- `public.documents` as in PLAN §5: `id uuid pk` (client-generated), `user_id uuid not null default auth.uid() references auth.users on delete cascade`, `title`, `file_name`, `storage_path`, `size_bytes bigint`, `page_count int`, `status text` with a check constraint over the 6 statuses (`uploading`, `extracting`, `embedding`, `summarizing`, `ready`, `failed`), `progress smallint 0–100`, `error text`, `summary jsonb`, `created_at`, `updated_at` (+ `updated_at` trigger).
- Index `(user_id, created_at desc)`.
- RLS on, with 4 policies (select/insert/update/delete) using `user_id = (select auth.uid())`.
- Storage bucket `pdfs`: private, `file_size_limit` 20 MB, `allowed_mime_types = {application/pdf}`. `storage.objects` policies for select/insert/update/delete where `bucket_id = 'pdfs'` and the first folder equals `auth.uid()::text`.
- Apply (after your OK), then run the security advisors and fix anything they flag.
- Realtime publication is left for M3.

### 2. Build
- `libs.versions.toml`: Room (runtime, ktx, compiler via KSP), WorkManager (`work-runtime-ktx`), `androidx.hilt:hilt-work` + `androidx.hilt:hilt-compiler`, supabase `storage-kt`. Pin versions that build on compileSdk 36 / AGP 9.0.1.
- **Core library desugaring** in the convention plugins, so `java.time` works on minSdk 24 (for timestamps and "Yesterday"/"Mon" labels).
- New module `:feature:library` (`recallai.android.feature`), added to `settings.gradle.kts` and `:app`.
- Manifest (`:app`): remove the default WorkManager initializer. `RecallApplication` implements `Configuration.Provider` with an injected `HiltWorkerFactory`.

### 3. Model + domain
- `core:model/Document.kt`: `Document(id, title, fileName, sizeBytes, pageCount, status, progress, createdAt)` and `enum DocumentStatus { UPLOADING, EXTRACTING, EMBEDDING, SUMMARIZING, READY, FAILED }` (shared with Detail later).
- `core:domain/repository/DocumentRepository`:
  - `observeDocuments(): Flow<List<Document>>` (Room, newest first)
  - `refresh(): EmptyResult<DataError.Network>`
  - `stagePdf(uri: String, maxBytes: Long): Result<StagedPdf, PdfImportError>`: copies the picked file into app storage (stops early past `maxBytes`) and reads file name, size and page count.
  - `startUpload(staged: StagedPdf): EmptyResult<DataError.Local>`: inserts the Room row (`uploading`) and enqueues the worker.
  - `discardStaged(staged: StagedPdf)`, `clearLocalData()`
- `core:domain/util/PdfImportError`: `NOT_A_PDF`, `UNREADABLE` (corrupt or password-protected), `NO_PAGES`, `TOO_LARGE`, `TOO_MANY_PAGES`, `DISK_FULL`.
- `core:domain/util/PdfLimits`: `MAX_BYTES = 20 MB`, `MAX_PAGES = 300`.
- `feature:library/domain/usecase/`: `ObserveDocumentsUseCase`, `RefreshDocumentsUseCase`, `UploadPdfUseCase` (stage → check limits → start upload, or discard the staged copy on any failure).
- Sign-out: `SignOutUseCase` (profile) also calls `DocumentRepository.clearLocalData()` (Room rows, staged files, pending upload work), as PLAN §5 requires.

### 4. Data (`core:data`, all `internal`)
- `database/`: `RecallDatabase`, `DocumentEntity` (timestamps as epoch millis, status as text), `DocumentDao` (observe ordered by `createdAt desc`, upsert, `replaceFromServer` transaction), Hilt `DatabaseModule`.
- `document/`:
  - `DocumentDto` (`@Serializable`, snake_case) + mappers DTO ↔ entity ↔ model. An unknown status string maps to `FAILED`, not a crash.
  - `DocumentRemoteDataSource`: Postgrest select/insert/update on `documents`, Storage upload to `pdfs/{user_id}/{id}.pdf` (`uploadAsFlow` for progress, `upsert = true` so a retried upload doesn't conflict).
  - `PdfFileStore`: copy from the content URI into `filesDir/pdfs/{id}.pdf`, read the display name, page count with the platform `PdfRenderer` (on `@Dispatcher(IO)`), and delete.
  - `DocumentRepositoryImpl`. Refresh rule: server rows win; local rows missing on the server are removed **unless** they are still `uploading` locally (not on the server yet).
- `document/upload/UploadDocumentWorker` (`@HiltWorker`, `CoroutineWorker`, unique work per document id, `NetworkType.CONNECTED`, exponential backoff):
  1. Insert the server row (`uploading`), idempotent on retry.
  2. Upload the file, writing progress to Room (throttled, about every 5 %).
  3. Update the server row to `extracting`, then refresh that row into Room.
  - Network errors → `Result.retry()` (up to 5 attempts). After that, or on a non-retryable error → status `failed` locally (and on the server when reachable).
- Bind `DocumentRepository` in `DataModule`.

### 5. Design system
- `StatusBadge` variants via a small helper for Uploading / Processing (amber), Ready (green), Failed (red).
- `RecallProgressBar` (`.bar`: 6 dp, rounded, amber on `surfaceContainerHighest`).
- `SkeletonBlock` (`.sk` shimmer) for the loading state.
- New `RecallIcons` glyphs if needed (upload). Shared strings for statuses go in `core:designsystem` (Detail reuses them).

### 6. Library feature (`feature:library/presentation/`, MVI)
- `LibraryState`: `greeting` (morning/afternoon/evening + first name, or no name), `avatarInitial`, `documents: List<DocumentUi>`, `isLoading` (first load with no rows), `isRefreshing`, `isAddSheetOpen`, `isImporting`.
- `DocumentUi`: id, title, `meta` (`UiText`, e.g. "48 pages · Just now"), badge kind, `progress` (null for Ready/Failed).
- `LibraryAction`: `Refresh`, `AddClick`, `DismissAddSheet`, `UploadPdfClick`, `PdfPicked(uri: String)`, `PickCancelled`.
- `LibraryEvent`: `LaunchPdfPicker`, `ShowMessage(UiText)` (refresh errors, import errors).
- `LibraryRoot`: `hiltViewModel()`, `ObserveAsEvents`, `OpenDocument("application/pdf")` launcher, snackbar host. `onSearchClick` and `onProfileClick` callbacks wired in `:app` to switch tabs.
- `LibraryScreen` (stateless, previews for list / empty / loading / importing, light + dark):
  - Header: greeting caption, "Library" title, avatar initial.
  - Search bar pill → Search tab. **Hidden:** type chips, Collections row, tags.
  - "Recent · Newest first" with document rows (`DocThumb`, title, meta, badge, progress bar), `PullToRefreshBox`.
  - Empty state (`LibraryEmpty.html`): illustration, "Your library is empty", copy adapted to PDFs only, "Add your first document". **Hidden:** "Explore with a sample".
  - Loading state (`LibraryLoading.html`): skeleton rows.
  - "Add" extended FAB.
- `AddPdfSheet` (`AddContent.html`): `ModalBottomSheet` with **only** "Upload PDF", caption "PDF · up to 20 MB, 300 pages", and Cancel.
- `RelativeTimeFormatter` (pure, injected `Clock`): Just now / N min ago / Today / Yesterday / weekday / date.
- `LibraryRoute` + `NavGraphBuilder.libraryGraph(onSearchClick, onProfileClick)`. `MainScaffold` uses it instead of the placeholder.

### 7. Tests (JUnit5 + AssertK + Turbine, fakes)
- `UploadPdfUseCaseTest`: exactly 20 MB passes and +1 byte fails, 300 pages passes and 301 fails, 0 pages fails, every failure discards the staged copy, the staging error passes through unchanged.
- `LibraryViewModelTest`: loading → list, loading → empty, refresh error → message event with rows kept, pick → `isImporting` and a double pick while importing is ignored, each `PdfImportError` → its `UiText`, greeting by time of day (fixed clock) and with no name or an emoji name.
- `RelativeTimeFormatterTest`: midnight and DST boundaries, future timestamps (clock skew) → "Just now".
- `DocumentMappersTest`: unknown status → `FAILED`, null page count, progress outside 0–100 clamped.
- `DocumentRepositoryImplTest` (fake local + remote data sources): refresh keeps local `uploading` rows, removes rows deleted on the server, server wins on conflicts.
- `FakeDocumentRepository` in `core:testing`. Update `SignOutUseCase` / Profile tests for `clearLocalData()`.

## Files (representative)
`supabase/migrations/20261124000000_documents.sql`, `gradle/libs.versions.toml`, `build-logic/…` (desugaring), `settings.gradle.kts`, `app/{build.gradle.kts, AndroidManifest.xml, RecallApplication.kt, navigation/MainScaffold.kt}`,
`core/model/…/Document.kt`, `core/domain/…/{repository/DocumentRepository, util/PdfImportError, util/PdfLimits}.kt`,
`core/data/…/{database/*, document/*, document/upload/UploadDocumentWorker, di/DataModule}.kt`,
`core/designsystem/…/components/{DocumentBits, RecallProgressBar, SkeletonBlock}.kt`,
`feature/library/…` (contract, ViewModel, Root/Screen, sheet, formatter, nav graph, use cases, strings), tests in each module.

## Verification
1. `./gradlew assembleDebug` and `./gradlew testDebugUnitTest test` pass.
2. Supabase: the migration is listed, the security advisors show no RLS warnings for `documents` or the bucket.
3. On a device: Add → Upload PDF → pick a PDF → the row appears at once with "Uploading" and moving progress → then "Processing". Supabase has the row and `pdfs/{user_id}/{id}.pdf`.
4. A PDF over 20 MB or over 300 pages shows a clear message and nothing is uploaded. A password-protected PDF shows "Couldn't open this PDF".
5. Airplane mode, then upload: the row stays "Uploading" and finishes after the network returns, including after killing the app.
6. Reinstall → sign in → the list comes back. Sign out → sign in with another account → empty library (RLS + local clear).
7. Empty and loading states and dark mode match `design/screens/*.html`. No hard-coded hex values or font sizes.

## Done → update `docs/PLAN.md`
Tick M2 and add notes: versions chosen, the refresh/merge rule, the "Processing until M3" limitation, and any design deviations.
