# M5: Semantic search

> Level 2 plan for M5 (PLAN §7). Written 2026-11-27. Approve before coding.

**Goal:** a Search tab that finds passages by meaning across all of the user's documents. It shows recent searches, then results grouped by document with page, snippet and match %. Tapping a result opens the document's Detail screen (opening the Viewer at the page comes in M6).

**Demo:** search for a paraphrase that appears in no document word for word, and get the right passages ranked, each with its page and score. Tapping one opens that document.

## Decisions (user, 2026-11-27)

1. **Meaning only.** The "By meaning / Exact words" toggle is hidden. "Browse by tag" (out of scope) and the type chips (README) are hidden too.
2. **Match % = raw cosine similarity × 100**, rounded. Good hits will often read 65–80%, not the design's 94%.
3. **Recent searches stay on this device**: a Room table holding the last 10 queries, cleared at sign-out. No server table.
4. **Snippet + highlight from query words**: show the ~240-character window of the chunk that contains the most query words, and highlight those words. A pure paraphrase hit may show no highlight; it starts at the beginning of the chunk instead.

Own calls (say if you disagree):
- Search runs when the user **submits** (IME search key or tapping a recent search), not on every keystroke. This saves Gemini embedding quota and avoids results flickering.
- Up to **20 passages**, similarity **≥ 0.55** (the PLAN starting value). The threshold is tuned during the demo against your real PDFs, and the number is noted in PLAN.
- Results include chunks from any document that has them. In practice that means Ready documents, plus ones still summarizing.

## Steps

### 1. Backend
- **Migration `20261128000000_search.sql`:** `public.match_chunks(query_embedding vector(768), match_count int, match_threshold float)` returns `chunk_id, document_id, title, page, content, similarity`.
  - `language sql`, `stable`, **security invoker** (RLS applies), `set search_path = ''`, plus an explicit `where c.user_id = auth.uid()`.
  - Joins `documents` for the title. Sorts by `embedding <=> query` (HNSW cosine), takes the top `match_count`, then keeps rows with similarity ≥ threshold.
  - `set hnsw.ef_search = 100` on the function, because RLS filtering after the index scan can otherwise drop rows.
  - `revoke execute ... from public, anon; grant execute ... to authenticated`. This is the grants lesson from M3.
- **Edge Function `search`** (caller JWT, no service role): `POST { query }`.
  - The query is trimmed, 1 to 500 characters. 400 `bad_request` · 401.
  - Embeds the query with `embedTexts([query], "RETRIEVAL_QUERY")` (normalized, 768-d), calls `rpc("match_chunks")`, and returns `200 { results: [...] }`.
  - Gemini 429/5xx returns 503 `search_failed`.
  - Constants `SEARCH_MATCH_COUNT = 20` and `SEARCH_THRESHOLD = 0.55` go in `_shared/config.ts`.
- Apply and deploy only with your OK, then smoke-test as before.

### 2. `core:model` / `core:domain`
- `SearchHit(chunkId, documentId, documentTitle, page, content, similarity: Float)`.
- `SearchRepository` (core:domain), which only `feature:search` uses (plus sign-out):
  - `suspend fun search(query): Result<List<SearchHit>, DataError.Network>`
  - `fun observeRecentSearches(): Flow<List<String>>`
  - `suspend fun addRecentSearch(query)` (case-insensitive dedupe, newest first, keeps 10)
  - `suspend fun removeRecentSearch(query)`, `suspend fun clearRecentSearches()`, `suspend fun clearLocalData()`
- `FakeSearchRepository` in `core:testing`.

### 3. `core:data`
- `search/SearchRemoteDataSource` (`functions.invoke("search")` with a 30 s timeout, using the same request + socket timeout pattern as summarize), `SearchDto`s, mapper, `SearchRepositoryImpl`, and a `@Binds` entry in `di`.
- Room **v4**: `RecentSearchEntity(query PK, normalized, searchedAt)` + `RecentSearchDao`, using `AutoMigration(3, 4)`.
- Sign-out: `SignOutUseCase` (feature:profile) also calls `searchRepository.clearLocalData()`, and its test is updated.

### 4. `:feature:search` (new module, `recallai.android.feature` plugin)
- `domain/usecase`: `SearchDocumentsUseCase` (search, then save the query to recents on success), `ObserveRecentSearchesUseCase`, `RemoveRecentSearchUseCase`, `ClearRecentSearchesUseCase`.
- `domain/SnippetBuilder` (pure Kotlin): it splits the query into words (lowercase, letters/digits, length ≥ 3, minus a short English stop-word list). It finds the 240-character window with the most hits, snaps it to word edges, adds "…" at the cut ends, and returns the snippet plus highlight ranges. Matching ignores case and also matches word prefixes ("remember" matches "remembering").
- `presentation/`: `SearchState`, `SearchAction`, `SearchViewModel`, `SearchRoot`, `SearchScreen`, `SearchRoute`, and `NavGraphBuilder.searchGraph(onDocumentClick)`.
  - One screen with two modes, matching the two design files:
    - **Recents** (`Search.html`): the field is empty or not yet submitted. It shows the "Recent searches" label, Clear, and rows with a clock icon, the query and an ✕ button. With no recents, it shows a one-line hint.
    - **Results** (`SearchResults.html`): back arrow + field. The caption reads "N passages in M documents · ranked by meaning". Groups are ordered by their best hit: a small `DocThumb`, the title and "K matches", then cards with the serif snippet (highlight from `ExtendedColors.highlight`), a `CitationChip` "p.N", 5 similarity bars and "NN% match".
    - Other states: loading (skeleton cards), no results ("No passages match. Try other words."), and error (message + Try again).
  - State: `query`, `submittedQuery`, `recents`, `results: SearchResultsUi` (Idle / Loading / Content(groups) / Empty / Error(UiText)).
  - Actions: `OnQueryChange`, `OnSubmit`, `OnRecentClick`, `OnRemoveRecent`, `OnClearRecents`, `OnBackClick`, `OnClearQuery`, `OnRetry`. Tapping a result calls `onDocumentClick(documentId)` directly.
  - `submittedQuery` is saved in `SavedStateHandle`. After process death, the search runs again.
  - Similarity bars: filled = `clamp(round((sim − 0.45) / 0.1), 1, 5)`, so 0.94 → 5, 0.86 → 4 and 0.72 → 3, as in the design.
- Strings go in `feature/search/res/values/strings.xml`.
- `:app` replaces the Search placeholder with `searchGraph(onDocumentClick = { navigate(DetailRoute(it)) })`, and the old placeholder strings are removed.

### 5. Tests (JUnit5 + AssertK + Turbine, fakes)
- `SnippetBuilderTest`:
  - unicode, emoji and RTL text
  - a query of only stop words
  - a match at the start, end or middle
  - a chunk shorter than the window
  - overlapping and repeated words
  - highlight ranges that stay inside the snippet
- Grouping/mapper test: group order, hit order inside a group, rounding of the % and the bars at the edges (0.55, 0.999).
- `SearchViewModelTest`:
  - blank submit does nothing
  - loading → content, empty, and error → retry
  - recents update and clear
  - a recent click runs that query
  - process death re-runs the search
  - a second submit while one is loading replaces it (the last query wins)
- Recents DAO logic through the fake: dedupe ignores case, keeps the newest 10.
- `SignOutUseCase` test: recents are cleared.

### 6. Docs
- PLAN: tick M5 after your demo, record the threshold actually chosen, and add notes.

## Verification
1. `./gradlew testDebugUnitTest assembleDebug` passes.
2. After your OK, apply the migration and check it:
   - `match_chunks` exists, `prosecdef = false`.
   - `authenticated` can execute it; `anon` and `public` cannot.
   - The advisors show nothing new.
3. After your OK, deploy `search`. A call with the anon key only gets the function's own 401.
4. On the device:
   - Search a paraphrase from one of your PDFs and get the right page in the top 3.
   - Search nonsense ("zebra carburetor") and see no results.
   - Recents: they appear, ✕ and Clear work, and they're gone after sign-out.
   - Tapping a result opens Detail.
   - Airplane mode shows the error, and Try again works.
5. Note the similarity of good and bad hits, and adjust `SEARCH_THRESHOLD` if 0.55 lets in noise or drops real hits (one redeploy, with your OK).

## Risks
- **Threshold fit.** Gemini similarity ranges depend on the content. The demo step 5 tunes it, and the value lives only in `config.ts`.
- **Embedding quota.** Each search is one embed call. Searching only on submit keeps this low, and a 429 shows the normal error.
- **HNSW + RLS** can return fewer than 20 rows with many users. `ef_search = 100` plus the explicit `user_id` filter cover the MVP scale.
- **Snippet language.** The stop-word list is English only. Other languages still work, but highlight more common words.
