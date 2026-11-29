# M7: Collections (scoped Ask and Search)

> Level 2 plan for M7 (PLAN §7). Written 2026-11-28. **Approved by the user on 2026-11-28.** M6 was ticked the same day and coding started.
> Scope change by the user on 2026-11-28: collections were out of MVP scope; they are now in (only collections, not tags).

**Goal:** a user groups their documents into named **collections** (e.g. "Subject A" = two lecture PDFs), adds and removes documents, and can then **Ask** and **Search** only inside one collection.

**Demo:** create "Subject A", add two lecture PDFs to it, ask a question in Ask with the scope set to "Subject A" and see citations only from those two PDFs; search a phrase with the scope set to "Subject A" and see results only from them. Remove one PDF from the collection, ask again, and see it no longer cited. Delete the collection: the documents stay in the Library.

**Depends on:** M6 (the Ask tab, `chat` function and `match_chunks` v2). M6 is code-complete but its device demo hasn't run yet. **M7 coding starts after M6 is ticked** (one milestone at a time).

## Decisions

My calls (say if you disagree):
1. **Many-to-many.** A document can be in several collections (a PDF can belong to "Subject A" and "Exam prep"). Removing it from a collection never deletes the document. Deleting a document removes it from every collection (cascade).
2. **Collections only, no tags.** The design's Collections screen has a Collections / Tags switch and a "Your tags" section; both stay hidden. Tags stay out of scope.
3. **A collection holds any of your documents, but only Ready ones are searched.** A processing document can be added; it is simply not matched until it has chunks (that is automatic, since it has no chunks yet).
4. **Names:** 1–40 characters after trimming, unique per user ignoring case. Validation in a use case (`CollectionNameError`: `EMPTY`, `TOO_LONG`, `DUPLICATE`); the server's unique index is the final guard (a `23505` maps to `DUPLICATE`).
5. **One Ask thread per collection**, like "Everything" and each document (M6 decision 1). New chat clears it. Deleting the collection deletes its thread (cascade).
6. **Search gets a scope too.** Search has no scope today. A scope chip above the results ("All documents" ▾ / "Subject A" ▾) opens the same kind of sheet as Ask. Recent searches stay global (not per scope).
7. **An empty collection, or one with no Ready document, can't be asked or searched.** The scope sheet shows it disabled with "No ready documents yet". The server also answers `409 empty_collection` if called anyway.
8. **Where collections appear in the UI** (the design has these pieces; they were hidden for the MVP):
   - **Library** gets back the design's **"Collections" row** (horizontal tonal cards, "See all"), shown only when you have at least one collection. When you have none, a single "New collection" card is shown in that row so the feature can be found.
   - **Collections screen** (`design/screens/Collections.html`, without the Tags switch and tags section): list of collection cards (name, "N documents · updated today"), "New" button, "More" menu per card (Rename, Delete), dashed "New collection" row.
   - **Collection detail screen** (no artboard in the design, so it's built from existing parts: top bar with name + More menu, two buttons **Ask** and **Search**, then the document rows reused from the Library, each with a remove action, and an **Add documents** button that opens a multi-select sheet of your documents).
   - **Detail → Details tab** gets the design's **"Collection" row** (shows "Subject A" or "2 collections" or "None"); tapping it opens a multi-select sheet to put the document in or out of collections, with "New collection" at the bottom.
   - **Ask scope sheet** (`AskScope.html`) gets the design's **Collection** option back: "Everything", then a "Collections" section, then "Documents" (today's list).
   - Creating and renaming use a small dialog with one text field.
9. **"Ask" / "Search" on a collection** switch to the Ask or Search tab with that collection pre-selected (cross-feature lambda in `:app`; the scope is passed as a route argument).

Open questions (answered 2026-11-28: the user approved the plan as written, so both take the defaults below):
- **A.** Is "Library row + Collections screen + collection detail" the UI you want, or would you rather keep collections only inside the Ask/Search scope sheets (smaller: no new screens, just "New collection" and pick documents from the sheet)?
- **B.** Should search scope be remembered between app launches? My default: no, Search always starts at "All documents" unless opened from a collection.

## Steps

### 1. Backend (migration `20261130000000_collections.sql`; apply and deploy only with your OK)
- **`collections`**: `id uuid pk default gen_random_uuid()`, `user_id uuid not null default auth.uid() references auth.users on delete cascade`, `name text not null check (char_length(btrim(name)) between 1 and 40)`, `created_at`, `updated_at` (+ the existing `set_updated_at` trigger). Unique index on `(user_id, lower(btrim(name)))`.
- **`collection_documents`** (join table): `collection_id uuid references collections on delete cascade`, `document_id uuid references documents on delete cascade`, `user_id uuid not null default auth.uid() references auth.users on delete cascade`, `added_at timestamptz default now()`, primary key `(collection_id, document_id)`, index on `(document_id)` and `(user_id)`.
- **RLS** on both, 4 policies each with `user_id = (select auth.uid())`. The join table's insert/update `with check` also requires that **both** the collection and the document belong to the caller (`exists (select 1 from collections c where c.id = collection_id and c.user_id = auth.uid())` and the same for `documents`), because foreign-key checks ignore RLS and would otherwise accept someone else's id.
- A trigger on `collection_documents` insert/delete bumps `collections.updated_at` ("updated today").
- **Explicit `grant`s** to `authenticated` and `service_role`, `revoke truncate` from anon/authenticated (lesson from `api_grants`).
- **`chat_sessions.collection_id`** `uuid null references collections on delete cascade`, a check that `document_id` and `collection_id` aren't both set, and the scope unique index rebuilt as `(user_id, coalesce(document_id, zero), coalesce(collection_id, zero))`.
- **`match_chunks` v3**: adds `filter_collection_id uuid default null` (drop the 4-argument version first, as in M6, so named calls are never ambiguous). Filter: `c.document_id in (select document_id from collection_documents where collection_id = filter_collection_id)`. Same `security invoker`, same grants.
  - **Filtered HNSW gotcha:** with a `where` filter, the HNSW scan finds `ef_search` neighbours first and filters after, so a small collection in a big library can come back with too few rows. pgvector 0.8 (we have 0.8.2) fixes this with iterative scans: add `set_config('hnsw.iterative_scan', 'relaxed_order', true)` next to the existing `ef_search` line. This also helps the M6 document filter. Verify it's allowed for this role (the `ef_search` function-level SET wasn't).
- **`search` v2**: body `{ query, collection_id? }` (UUID-checked), passed as `filter_collection_id`. Response unchanged.
- **`chat` v3**: body `{ question, document_id? , collection_id? }` (at most one). For a collection: check it exists (RLS makes someone else's look missing → 404), load its Ready document titles (409 `empty_collection` if none), find/create the collection's session, retrieve with `filter_collection_id`, and give the prompt the collection's name and its document titles instead of the whole library's. No spread passages (that stays a single-document feature).
- Checks after applying: advisors; as user A, inserting `(A's collection, B's document)` is refused; a collection-filtered `match_chunks` returns only member documents; anon gets permission denied; both functions answer their own 401 to the anon key.

### 2. `core:model` / `core:domain`
- `Collection(id, name, documentIds: Set<String>, updatedAtMillis)` and `CollectionSummary` is not needed (counts come from `documentIds`).
- `ChatScope.Collection(collectionId)` (+ `collectionIdOrNull`). Every `when (scope)` gets the new branch.
- `SearchScope` (`Everything` | `Collection(id)`); `SearchRepository.search(query, scope)`.
- `CollectionRepository` (interface in `core:domain/repository`):
  - `observeCollections(): Flow<List<Collection>>`, `observeCollection(id): Flow<Collection?>`
  - `refresh(): EmptyResult<DataError.Network>`
  - `create(name): Result<Collection, CollectionError>`, `rename(id, name)`, `delete(id)`
  - `addDocuments(collectionId, documentIds)`, `removeDocument(collectionId, documentId)`
  - `setDocumentCollections(documentId, collectionIds)` (for the Detail sheet: diff + insert/delete)
  - `clearLocalData()` (sign-out)
- `CollectionError` = `DataError` or `CollectionNameError`.
- Use cases in `core:domain/usecase` (used by 2+ features): `ObserveCollectionsUseCase`, `CreateCollectionUseCase` (validates the name), `ValidateCollectionNameUseCase`. Feature-only ones stay in their feature.
- `FakeCollectionRepository` in `core:testing`; `FakeSearchRepository` / `FakeChatRepository` updated for the new scope.

### 3. `core:data`
- `collection/CollectionRemoteDataSource` (Postgrest via `safeSupabaseCall`), DTOs, mappers, `CollectionRepositoryImpl` (server first, then Room; server rows win on refresh, as for documents).
- **Room v6** (`AutoMigration(5, 6)`): `CollectionEntity(id, userId, name, createdAtMillis, updatedAtMillis)`, `CollectionDocumentEntity(collectionId, documentId, addedAtMillis)` with foreign keys **cascading** from both `collections` and `documents`, so a document deleted locally leaves every collection too. `CollectionDao` with a `@Relation`/join query that returns collections with their document ids.
- Chat cache: no schema change. `ChatScope.Collection` maps to `scopeKey = "collection:<id>"`; deleting a collection also deletes that scope's cached messages.
- `ChatStreamDataSource` / `SearchRemoteDataSource` send `collection_id`; `409 empty_collection` maps to a new `DataError.Network.EMPTY_SCOPE` (or a dedicated error) → UiText "This collection has no ready documents yet."
- Refresh triggers: app start / Library pull-to-refresh refresh collections together with documents. Sign-out clears both tables.
- Hilt `@Binds` in `DataModule`.

### 4. UI
- **New module `:feature:collections`** (`recallai.android.feature`): `CollectionsScreen` (list) and `CollectionDetailScreen`, each with State/Action/(Event)/ViewModel/Root/Screen, plus `CollectionNameDialog`, `PickDocumentsSheet`, `CollectionsNavGraph`. Strings in its own `strings.xml`.
- **`:feature:library`**: Collections row (`CollectionCard` tonal card, "See all") → `onOpenCollections` / `onOpenCollection(id)` lambdas wired in `:app`.
- **`:feature:detail`**: Details tab "Collection" row + `DocumentCollectionsSheet` (multi-select + "New collection").
- **`:feature:ask`**: scope sheet sections (Everything / Collections / Documents), the top bar shows the collection name, suggestions for a collection use its documents' key points (extend `GetQuestionSuggestionsUseCase`), no-answer card offers "Search everything instead" for a collection too. `AskRoute` gets an optional `collectionId` argument.
- **`:feature:search`**: `SearchState.scope` + a scope chip and sheet; `SearchRoute` gets an optional `collectionId`; empty results inside a collection offer "Search all documents".
- **`core:designsystem`**: `RecallIcons.Folder` (the design's `i-folder` glyph) and `RecallIcons.More` if missing; the shared scope-option row if Ask and Search both use it.
- `design/README.md`: un-hide the Collections pieces listed in decision 8 and note the hidden Tags parts.

### 5. Tests (JUnit5 + AssertK + Turbine + fakes)
- `ValidateCollectionNameUseCase` (trim, 40 limit by graphemes not UTF-16 units, emoji, zero-width characters, case-insensitive duplicate).
- `CollectionRepositoryImpl` refresh plan (pure function, like `RefreshPlanTest`) and mappers.
- ViewModels: Collections (create, rename, delete, duplicate error), CollectionDetail (add/remove, empty state, Ask/Search callbacks), Ask (collection scope, disabled empty collection, thread switch), Search (scope switch re-runs the submitted query), Detail (collection sheet diff).
- Deno tests for the request validation in `search` / `chat` (written, run only if Deno is available).

## Files (new unless marked)
- `supabase/migrations/20261130000000_collections.sql`
- `supabase/functions/search/index.ts` (changed), `supabase/functions/chat/index.ts` (changed)
- `core/model/.../Collection.kt`, `SearchScope.kt`; `Chat.kt` (changed)
- `core/domain/.../repository/CollectionRepository.kt`, `CollectionError.kt`, `usecase/{ObserveCollections,CreateCollection,ValidateCollectionName}UseCase.kt`; `SearchRepository.kt`, `GetQuestionSuggestionsUseCase.kt` (changed)
- `core/data/.../collection/*`, `database/{CollectionEntity,CollectionDocumentEntity,CollectionDao}.kt`, `RecallDatabase.kt` (v6), `di/DataModule.kt`, chat/search data sources (changed)
- `core/testing/.../FakeCollectionRepository.kt`
- `feature/collections/**` (new module, `settings.gradle.kts` + `app/build.gradle.kts`)
- `feature/library`, `feature/detail`, `feature/ask`, `feature/search` (changed), `app/.../MainScaffold.kt` (wiring)
- `design/screens/Collections.html` (copied from the canvas), `design/README.md`

## Verification
- `./gradlew assembleDebug` and all unit tests pass.
- Server checks from step 1 (cross-user insert refused, filtered match returns only members, advisors clean apart from the 2 old warnings).
- Device demo above, plus: rename a collection and see the Ask top bar update; delete a document that is in a collection and see the collection's count drop; sign out and in and see collections restored from the server.

## Status (2026-11-28)
Code complete: `assembleDebug` passes and 331 unit tests pass (up from 297). **Migration "collections" applied and `search` v2 / `chat` v3 deployed on 2026-11-28** with your OK; the server checks from step 1 passed (see PLAN notes). No device demo yet.

### Order of release
1. Apply migration `20261130000000_collections.sql` (tables, RLS, `chat_sessions.collection_id`, `match_chunks` v3).
2. Deploy `search` (v2) and `chat` (v3) together with `_shared/answer.ts`. The old `search` v1 still works after step 1 (it calls `match_chunks` with named arguments and the new ones default to null), and so does `chat` v2, so step 1 can go first safely.
3. Install the new app build.

### Deviations from the plan
- **No `SearchScope` type.** `SearchRepository.search(query, collectionId: String? = null)` is enough for two cases; Ask keeps `ChatScope` with the new `Collection` branch.
- **No Room foreign keys** on `collection_documents`. A refresh can bring links to documents not cached yet, and the documents cache upserts (no cascade). Reads join `collection_documents` with `documents` instead, so a deleted document disappears from its collections at once; the next refresh cleans the links.
- **Search's scope sheet disables empty collections by document count**, not Ready count (Search has no document statuses). Ask's sheet uses the Ready count, as planned.
- **The Library's "New collection" card** (shown when you have none) opens the Collections screen with the name dialog open (`CollectionsRoute(createNew = true)`); creating a collection there opens it so documents can be added.
- **Detail's Collection row** is its own small card above the info card, with a multi-select sheet ("New collection" inside it ticks the new one; nothing is saved for the document until Done).
- The search scope survives process death only (SavedStateHandle), as decision B says; it is not remembered between launches.
- **Not written:** Deno tests for the new request validation in `search` / `chat` (no Deno here, as before).
- Shared pieces added to `core:designsystem`: `CollectionNameDialog`, `CollectionError.toUiText()`, `EmptyPlaceholder(action = ...)`, `RecallIcons.Folder` / `More` / `Edit`.
