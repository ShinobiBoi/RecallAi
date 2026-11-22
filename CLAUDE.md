# CLAUDE.md: Recall AI

Recall AI is an Android app. Users upload PDFs, get summaries, ask questions answered from their own documents (RAG) with page citations, and search their documents by meaning.

## Session workflow (always)
1. **Start of every session:** read `docs/PLAN.md`, including its "Notes for next session", before anything else.
2. **Work on one milestone at a time.** Don't start work from a later milestone.
3. **Plan small before coding.** When the user asks for a milestone, write `docs/milestones/M<n>-<name>.md` (steps, files, verification). Show it and get approval before writing code. Write a milestone plan only when the user asks for it.
4. **After finishing a milestone (or a session):** tick its checkboxes in `docs/PLAN.md` and add dated notes under "Notes for next session". Cover what was done, what is left, gotchas, and decisions made.
5. If a decision in `docs/PLAN.md` has to change, update the plan in the same change and say why.

## Stack
- **Android:** Kotlin, Jetpack Compose, Material 3, single Gradle module `app` (`com.besha.recallai`).
- **Architecture:** Clean Architecture packages `ui / domain / data` (+ `core`). MVI with **State / Action / Event**.
- **DI:** **Koin** (`koinViewModel()`, one module per layer under `core/di`). No Hilt.
- **Async:** Coroutines + Flow. **Local:** Room, used as a read cache. **Background:** WorkManager.
- **Backend:** Supabase (Auth email+password, Storage, Postgres + pgvector, RLS, Edge Functions in TypeScript) through **supabase-kt**. Migrations and functions live in `supabase/`.
- **AI:** Gemini (embeddings 768-d, summaries, answers), called **only** from Edge Functions.
- **PDF:** PdfBox-Android for text extraction (on device, in the worker). Platform `PdfRenderer` for the viewer.
- **Tests:** JUnit5 + AssertK + Turbine, with fakes instead of mocks.

## Architecture rules
- Dependency direction is `ui → domain ← data`. `domain` is pure Kotlin with no Android or library-specific types. `ui` never imports `data`.
- Supabase is the source of truth and Room is the cache. The UI observes Room Flows, and repositories refresh from Supabase and upsert into Room.
- Every screen has `XState` (immutable), `XAction` (sealed), `XEvent` (one-off, through a Channel + `ObserveAsEvents`), `XViewModel.onAction()`, `XRoot` (wiring) and `XScreen` (stateless, previewable).
- Errors are typed with `Result<D, DataError>` and become `UiText` in the ViewModel. Never show raw exception messages.
- Secrets: the app holds only the Supabase URL and anon key (`local.properties` → BuildConfig). Never put the Gemini key or a service-role key in the app or in git.
- Every table has `user_id` and the RLS policy `user_id = auth.uid()`.
- Keep user-facing strings in `strings.xml`. Inject dispatchers instead of hard-coding them.
- MVP scope is fixed in `docs/PLAN.md` §1. Don't build out-of-scope features (OCR, notes, flashcards, quizzes, collections, tags, Google sign-in).

## UI / design
- **For all UI work, read `design/README.md` first,** then the matching file in `design/screens/` (with `design/tokens.css`). The canonical canvas is linked in the README.
- Colours, type and shapes come from the theme (`ui/theme`, mapped from the design tokens). **No hard-coded hex values or font sizes in screens.** Support light and dark themes, with dynamic color off.
- Use Material 3 components restyled to match the design. Hide the out-of-scope elements listed in the README (4-tab nav: Library, Search, Ask, Profile).

## Skills to use
These are installed as plugin skills. Use them when their topic comes up:
- `android-presentation-mvi`: ViewModels, State/Action/Event, Root/Screen, UiText, SavedStateHandle
- `android-compose-components`: any non-screen composable, previews, theme usage
- `android-navigation`: type-safe routes and feature nav graphs (inside the single module)
- `android-data-layer`: repositories, data sources, DTOs, mappers, Room entities, Ktor
- `android-error-handling`: Result, DataError, onSuccess/onFailure
- `android-di-koin`: Koin modules and ViewModel injection
- `android-unit-testing`: tests (JUnit5, AssertK, Turbine, fakes)
- **Not applicable:** `android-module-structure` (multi-module). This project deliberately stays a **single module**.
