# M6: Chat + citations + viewer

> Level 2 plan for M6 (PLAN §7). Written 2026-11-27. Approve before coding.

**Goal:** ask questions answered only from your own documents, with the answer streaming in, numbered citations, and a "no answer" state. Tapping a citation opens the PDF at the cited page with the passage highlighted. Search results open the viewer too.

**Demo:** ask a question, watch the answer stream in, tap citation [1] to open the PDF at that page with the passage highlighted, go back, and find the chat history still there (also after restarting the app).

## Decisions

From you (2026-11-27):
1. **One thread per scope.** "Everything" has one ongoing thread, and each document has its own. **New chat** (with a confirm dialog) deletes that thread's messages on the server and starts it fresh. There's no past-chats list.
2. **No general-knowledge answers.** The no-answer card offers "Search everything instead" (only when scoped to one document) and "Add a document" (goes to Library). Recall never answers from outside your files.
3. **The Viewer draws the highlight on the page.** If the passage can't be located (unusual PDF text layout), the page still opens and the bottom card shows the quote; there's just no highlight.
4. **Suggestions come from your documents**, with no AI call. They're built from your newest Ready documents' titles and summary key points, e.g. "Summarize Learning_Science.pdf" or "What does Learning_Science.pdf say about spacing?". Detail's Ask tab uses that document's key points.

My own calls (say if you disagree):
- **Detail's Ask tab** shows the design's "Ask this document" intro, "Try asking" suggestions and the input box. Sending opens a **document chat screen** (the same chat UI, locked to that document, with a back arrow). This keeps the rule that one feature never embeds another's UI. When the document already has a thread, the tab shows "Continue conversation" too.
- **The Ask tab's scope sheet** lists "Everything" plus your Ready documents ("This document" from the design becomes picking one). "Collection" is out of scope and hidden.
- **Follow-up questions:** retrieval uses the new question. The prompt also gets the last 3 exchanges, so "and why?" makes sense. Retrieval doesn't rewrite the question with an AI call (that would cost quota).
- Hidden from the design (out of scope): Save to note, Make flashcards, Share, follow-up suggestion chips, and Detail's Flashcards/Quizzes tabs. The Viewer's "More" menu is hidden too. Zoom is pinch-to-zoom plus a button that resets the zoom.
- **Answer model:** `gemini-3.8-flash`, falling back to `gemini-3.6-flash` on 429/503 *before the first token*, like summaries. After tokens have started, an error ends the answer as failed with **Try again**.
- **Retrieval:** top-k **6**. A separate `CHAT_THRESHOLD`, starting at **0.65** because M5's logs showed scores of 0.68–0.80 for a real query and 0.55 filtered nothing. Below it means no answer. Scores are logged (never the question) so the value can be tuned in the demo. `SEARCH_THRESHOLD` gets the same review.
- **Key-point page chips** on the Summary tab become tappable and open the Viewer at that page. This is cheap and uses the same route.

## Steps

### 0. Spike first (half a day at most): streaming from the app
- **Ktor `prepareRequest {...}.execute { bodyAsChannel().readUTF8Line() }`** to `${SUPABASE_URL}/functions/v1/chat`, with the user's access token (`auth.currentAccessTokenOrNull()`, refreshed if needed) and the `apikey` header, using the existing OkHttp engine. It uses a 120 s socket timeout, with no request timeout.
- It's proven with a throwaway `chat` function that streams 5 fake tokens. If supabase-kt's own client can stream (`functions` + `prepareStatement`), use that instead. The result is noted in PLAN either way (§8 risk).

### 1. Backend
- **Migration `20261129000000_chat.sql`:**
  - `chat_sessions` (`id`, `user_id`, `document_id` null = Everything, references documents **on delete cascade**, `created_at`, `updated_at`), with a unique index on `(user_id, coalesce(document_id, '00000000-…'))` for one thread per scope.
  - `chat_messages` (`id`, `session_id` cascade, `user_id`, `role` user/assistant, `content`, `citations jsonb` default `[]`, `status` answered/no_answer/failed, `created_at`), indexed on `(session_id, created_at)`.
  - RLS on both, 4 policies each with `user_id = auth.uid()`, explicit `grant`s to `authenticated`, and `revoke truncate`.
  - Advisors checked afterwards.
- **`_shared/answer.ts`** (pure, with Deno tests written but not run here):
  - `buildAnswerPrompt(question, sources, history)`: the strict grounded prompt. It answers only from the numbered sources, cites `[n]` after each claim, and says so plainly if the sources don't answer.
  - `finalizeAnswer(text, sources)`: keeps only markers that point at a real source and renumbers them 1..m in order of first use. It builds `citations [{n, document_id, title, page, chunk_id, snippet}]` from the retrieved rows, never from model text.
  - `pickQuote(chunk, answerSentences)`: picks the 1–2 sentences of the chunk that share the most words with the answer sentences citing it. This becomes `snippet`, and it's what the Viewer highlights.
- **`gemini.ts`:** `streamText(models, prompt)` over `streamGenerateContent?alt=sse`. It skips thought parts, and the fallback applies only before the first token.
- **Edge Function `chat`** (caller JWT, no service role):
  - Request: `POST { document_id?, question }`. The question is 1–1000 characters, and `document_id` must be a Ready document of yours.
  - The function finds or creates the session and saves the user message. It embeds the question (`RETRIEVAL_QUERY`) and calls `match_chunks`, which gets an optional `filter_document_id` parameter (a new migration).
  - It responds with **SSE**: `event: start {session_id, user_message_id}` → `event: token {text}`… → `event: done {message_id, content, citations}`. A no-match sends `event: no_answer {message_id}` and stores a `no_answer` message. A failure sends `event: error {retryable}` and stores a `failed` message, so the history stays honest.
- **`match_chunks` v2** (same migration): an added `filter_document_id uuid default null` parameter, with the same grants.
- Apply and deploy only with your OK, as before.

### 2. `core:model` / `core:domain`
- `ChatScope` (`Everything` | `Document(id)`), `ChatMessage(id, role, content, citations, status, createdAt)`, `Citation(n, documentId, documentTitle, page, chunkId, snippet)`.
- `ChatStreamEvent`: `Started`, `Token(text)`, `Answered(message)`, `NoAnswer(message)`, `Failed(retryable)`.
- `ChatRepository`:
  - `observeThread(scope): Flow<List<ChatMessage>>`
  - `refreshThread(scope)`
  - `ask(scope, question): Flow<ChatStreamEvent>`
  - `startNewChat(scope)`
  - `clearLocalData()`
- `DocumentRepository` additions:
  - `getPdfFile(id): Result<String /*path*/, DataError>`: local copy, otherwise download from Storage into the cache.
  - `findPassage(id, page, passage): List<PageRect>`: normalized 0..1 rects; empty when not found.
- `PageRect` goes in `core:model`.
- `ObserveChatThreadUseCase` goes in `core:domain/usecase`, because Ask and Detail both use it.
- Fakes in `core:testing`.

### 3. `core:data`
- **`chat/ChatStreamDataSource`**: the Ktor SSE client from the spike. It parses `event:`/`data:` lines into DTOs and maps HTTP errors and timeouts to `DataError.Network`.
- **`chat/ChatRemoteDataSource`**: Postgrest reads of sessions/messages and the delete for New chat.
- **Room v5** (`AutoMigration(4, 5)`): `ChatSessionEntity`, `ChatMessageEntity` (citations stored as JSON), `ChatDao`.
- **`ChatRepositoryImpl`:**
  - The question shows immediately as a local pending message.
  - Tokens are emitted to the caller and never written to Room per token.
  - On `done` / `no_answer` / `error`, both server messages are upserted and the pending one is removed.
  - `refreshThread` pulls the session's messages (server wins).
- **`PdfPassageLocator`** (PdfBox, on IO):
  - Strips the page with text positions and normalizes both sides (whitespace, hyphen line breaks, ligatures, case).
  - Finds the passage. If there's no exact match, it falls back to the longest run of the passage's words.
  - Merges glyph boxes per line and returns them normalized to the page's crop box.
  - Pages rotated by 90°/270° are handled; if anything fails, it returns no highlight.
- **Storage download** goes to `cacheDir/pdfs/{id}.pdf` when the local copy is missing (another device, reinstall).
- Sign-out also clears the chat tables and the PDF cache.

### 4. `:feature:ask` (new)
- **`AskRoute(question: String? = null)`**, the top-level tab replacing the placeholder, and **`DocumentChatRoute(documentId, question: String? = null)`**, which is pushed with a back arrow.
- **`askGraph(onOpenCitation, onAddDocument)`**: citations open the Viewer, and "Add a document" goes to Library. Both are wired in `:app`.
- **The chat screen (shared by both routes):**
  - **Header:** "Ask" plus the scope chip, or the document title with a back arrow in a document chat.
  - **Empty state** (AskEmpty / DetailAsk copy): heading and suggestions.
  - **Messages:**
    - User bubble.
    - Assistant bubble with the "Recall" label, the answer text with inline number bubbles, and Sources as citation chips "[n] file · p.12".
    - While streaming: "Reading N passages" with animated dots, a caret at the end of the text, and skeleton source chips.
    - The no-answer card.
    - A failed answer with Try again.
  - **Bottom:** the compose pill with the send button, disabled while an answer streams.
  - **Top bar menu:** "New chat" with a confirm dialog.
- **The scope sheet (AskScope):** a ModalBottomSheet with radio options and Apply. The scope is saved in SavedStateHandle.
- **`AskViewModel`** (`State`/`Action`/`Event`):
  - The streaming text lives in state and is appended per token.
  - A second send while streaming is ignored.
  - Leaving the screen cancels the collector, but the server still finishes and saves the answer; the next refresh shows it.
  - The question survives process death; a half-streamed answer doesn't (the refresh picks up the saved one).
- **Use cases:** `AskQuestionUseCase`, `StartNewChatUseCase`, `RefreshChatUseCase`, `GetSuggestionsUseCase` (pure: built from documents and summaries), `ObserveReadyDocumentsUseCase` (for the scope sheet).
- Inline citation markers reuse M4's `summarySegments()` approach, generalized in `core:model` to `citationSegments(text, validNumbers)`.

### 5. `:feature:viewer` (new)
- **`ViewerRoute(documentId, page, quote: String? = null, question: String? = null, citationNumbers: List<Int> = [])`** and **`viewerGraph(onBack)`**.
- **`ViewerViewModel`:**
  - Gets the file path through `GetPdfFileUseCase` (a spinner while downloading).
  - Opens the page count, current page and highlight rects.
  - Saves the page in SavedStateHandle.
- **Rendering:**
  - Platform `PdfRenderer`, one page at a time, fit to width, on a `Dispatchers.IO` renderer owned by the screen. The bitmap is sized to the screen; pinch zoom up to 4×, with a re-render at the zoomed scale.
  - The highlight is drawn as rounded rects in `ExtendedColors.highlight` at about 60% alpha over the bitmap.
  - Prev/next page buttons ("12 / 48").
- **Bottom card** ("Cited in your answer"): the citation numbers, then "file · p.12" and "For "question"", the quote in serif, and "Back to answer". On another page than the cited one, the card says so.
- **Errors:** the document was deleted, or the download failed (Try again).

### 6. Wiring and other screens
- **`:app`:**
  - The Ask tab uses `askGraph`. `viewerGraph` is pushed.
  - The Search result tap opens the **Viewer** at the page with the search snippet as the quote. This replaces "opens Detail"; a "Details" icon in the viewer's top bar opens Detail.
  - Detail key-point chips open the Viewer, and Detail's Ask tab opens the document chat.
- **`:feature:detail`:** a third tab, Summary / **Ask** / Details. The Ask tab shows the intro, suggestions from the key points, the compose box, and "Continue conversation" when a thread exists.

### 7. Tests (JUnit5 + AssertK + Turbine, fakes)
- **`AskViewModel`:**
  - tokens append in order
  - a second send while streaming is ignored
  - no-answer and failed states, Try again
  - a scope change loads the other thread
  - New chat confirm/dismiss
  - process death keeps the scope and the input
  - a blank question does nothing
- **SSE parser:**
  - an event split across reads
  - multi-line `data:`
  - unknown events ignored
  - a stream that ends without `done` counts as failed
  - CRLF line endings
- **Repository merge:** the pending message is replaced, and a server refresh wins.
- **`citationSegments`:** out-of-range markers, adjacent markers `[1][2]`, unicode text.
- **Suggestions:** no documents, no summary yet, titles with emoji/RTL, and the count limit.
- **Passage matching** (pure part: normalization + matching on text with fake positions): hyphenated line breaks, ligatures, extra spaces, no match, a passage that appears twice (the first is used), a rotated page.
- **`ViewerViewModel`:** page bounds, the download failure + retry, and the cited page vs. another page.

### 8. Docs
- After your demo: tick M6, record the chosen thresholds and the SSE spike result, and add the notes.
- After M6, the MVP scope in PLAN §1 is complete.

## Verification
1. `./gradlew testDebugUnitTest assembleDebug` passes.
2. After your OK:
   - Migration applied: RLS policies and grants checked, and anon is refused.
   - `chat` deployed. A smoke test with the anon key gets the function's own 401.
   - `match_chunks` v2 checked with a document filter.
3. **On the device:**
   1. In the Everything scope, ask a question from one of your PDFs. Tokens stream in, the sources appear, and tapping [1] opens the Viewer at that page with the passage highlighted.
   2. Ask a question your documents can't answer (e.g. "capital gains tax rate") and get the no-answer card.
   3. Ask a follow-up ("why?") that only makes sense with the history.
   4. Kill the app, reopen it: the history is still there. New chat clears it.
   5. From Detail, open the Ask tab and send: the document chat is scoped to that file. A no-answer there offers "Search everything instead".
   6. Search a result and tap it: the Viewer opens with the snippet highlighted. A key-point chip opens the Viewer too.
   7. In airplane mode, send a question: you get the failed state, and Try again works once you're back online.
4. Read the `chat` logs (scores only) and tune `CHAT_THRESHOLD` / `SEARCH_THRESHOLD` (redeploy with your OK).

## Risks
- **SSE through supabase-kt / OkHttp buffering.** The spike comes first. If OkHttp or a gateway buffers the stream, the fallback is no streaming (one `done` event, with the "Reading passages" state shown longer), noted in PLAN.
- **Highlight accuracy.** PDF text order and positions vary (columns, ligatures, rotated pages). The matching is tolerant, and it falls back to "no highlight + quote card". It's tested on your two demo PDFs.
- **Edge Function wall-clock limit** for long answers: the output tokens are capped (about 1,500), and an answer is typically 5–20 s.
- **Gemini quota.** Each question is one embed call plus one generate call. The fallback model covers 429/503 before streaming starts.
- **Size.** This is the largest milestone (2 new modules, 1 function, 2 migrations). Built in the order above, the backend and the chat work before the viewer.

## Deviations from this plan (2026-11-28, during coding)
- **No throwaway SSE spike function.** The app's Ktor client handles a buffered stream correctly too (all events arrive at once), so streaming is checked in the device demo instead. If the answer appears all at once, the gateway or OkHttp buffers it, and that gets noted in PLAN §8.
- **Room keeps only `chat_messages`** with a `scopeKey` ("everything" or a document id). Threads are replaced as a whole on refresh, so a local session table added nothing. A question shows as a local `pending` row while its answer streams.
- **`PdfRepository`** is a separate interface (`getPdfFile`, `findPassage`, `clearCache`) instead of additions to `DocumentRepository`.
- **Passage matching** reduces both sides to lowercase letters and digits (NFKC). Spaces, punctuation, hyphenated line breaks and ligatures then don't matter. When the quote isn't on the page verbatim, it highlights the longest start or end of it that is.
- **The viewer card shows one citation** (its number, file · page, the question, the quote). The design's row of other citation chips isn't built; going back to the answer and tapping another chip does that. A "Details" icon in the top bar opens the document's Detail screen.
- **Shared UI moved to `core:designsystem`:** `MarkedText` (summary and answers), `ChatInputBar` and `SuggestionRow` (Ask screens and Detail's Ask tab). `SummarySegment` became `MarkedSegment`, with `markedSegments(text, count)` in `core:model`.
- **`:app` consumes the system-bar insets** around the NavHost, so screens with their own Scaffold or `imePadding` don't add them twice.
- **The answer model** reuses `SUMMARY_MODEL` / `SUMMARY_FALLBACK_MODEL`. The answer cap is `ANSWER_MAX_OUTPUT_TOKENS = 4096`, which includes thinking tokens.

## Change after the first device test (2026-11-28, the user asked)
The first test showed chat refusing tasks: "give me a 5-question quiz with answers" got "No answer found". There were two causes. The prompt only allowed answering questions (otherwise NO_ANSWER), and retrieval needs a topic: a task with no topic matched no passage above 0.65, so the model was never asked. The user wants Recall to act like a chat assistant, and wants a copy button on answers.
- **Prompt:** Recall is an assistant working with the user's documents.
  - It can do tasks on the passages (quiz with answers, summary, explanation, comparison, simpler rewrite).
  - It replies briefly to small talk without citations.
  - It asks a short clarifying question when a request is too vague, using the list of the user's document titles.
  - Facts still come only from the sources, cited [n]. NO_ANSWER remains only for a factual question the sources don't cover.
  - Output is plain text: numbered lists and line breaks, no Markdown symbols.
- **Retrieval:**
  - The question and the previous user message are embedded together (one batched call). Both are matched, and the best score per chunk is kept, so "a quiz about that" follows the thread.
  - The cutoff becomes a floor, `CHAT_MIN_SIMILARITY` 0.45, which only drops junk; top-k is 8.
  - In a document chat, about 8 passages spread evenly across the document are added, so broad tasks (quiz, summary) see the whole file.
  - The model is always called, even with no passages (small talk, clarifying questions).
- **Output cap:** `ANSWER_MAX_OUTPUT_TOKENS` goes up to 8192 for long quizzes.
- **App:** a copy button on every answer card. It copies the answer text plus a "Sources" list ("[1] file, p.12"), and its icon turns into a check mark for 2 s.
- **Scope:** see the PLAN §1 change. A quiz written as a chat reply is allowed; quiz features stay out of scope.
