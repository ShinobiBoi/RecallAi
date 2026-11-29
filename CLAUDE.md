# CLAUDE.md: Recall AI

Recall AI is an Android app. Users upload PDFs, get summaries, ask questions answered from their own documents (RAG) with page citations, and search their documents by meaning.

## Session workflow (always)
1. **Start of every session:** read `docs/PLAN.md`, including its "Notes for next session", before anything else.
2. **Work on one milestone at a time.** Don't start work from a later milestone.
3. **Plan small before coding.** When the user asks for a milestone, write `docs/milestones/M<n>-<name>.md` (steps, files, verification). Show it and get approval before writing code. Write a milestone plan only when the user asks for it.
4. **After finishing a milestone (or a session):** tick its checkboxes in `docs/PLAN.md` and add dated notes under "Notes for next session". Cover what was done, what is left, gotchas, and decisions made.
5. If a decision in `docs/PLAN.md` has to change, update the plan in the same change and say why.

## Stack
- **Android:** Kotlin, Jetpack Compose, Material 3. **Multi-module, small pattern** (android-module-structure skill): `:app`, `:core:model`, `:core:domain`, `:core:data`, `:core:designsystem`, `:core:testing`, one `:feature:<name>` per feature. Packages `com.besha.recallai.<module path>`. Module setup lives in `build-logic` convention plugins (`recallai.*`).
- **Architecture:** UI split by feature, data split by layer. MVI with **State / Action / Event**. ViewModel → use case → repository interface (`core:domain`) ← implementation (`core:data`).
- **Multi-module guide:** `docs/guides/multi-module.md` explains how the modules connect (build-logic, Hilt, navigation).
- **DI:** **Hilt** (`@HiltViewModel` + `hiltViewModel()`, `@Binds`/`@Provides` modules in `core:data/di`). No Koin.
- **Async:** Coroutines + Flow. **Local:** Room, used as a read cache. **Background:** WorkManager.
- **Backend:** Supabase (Auth email+password, Storage, Postgres + pgvector, RLS, Edge Functions in TypeScript) through **supabase-kt**, used only inside `:core:data` (a deliberate deviation from the data-layer skill's Retrofit; `safeSupabaseCall` plays the role of `safeCall`). Migrations and functions live in `supabase/`.
- **AI:** Gemini (embeddings 768-d, summaries, answers), called **only** from Edge Functions.
- **PDF:** PdfBox-Android for text extraction (on device, in the worker). Platform `PdfRenderer` for the viewer.
- **Tests:** JUnit5 + AssertK + Turbine, with fakes instead of mocks.

## Architecture rules
- Dependency direction is `feature → core:domain ← core:data`, all using `core:model`. `core:model` and `core:domain` are pure Kotlin (`javax.inject` only). A `:feature:*` module never depends on `:core:data` or on another feature; cross-feature navigation is a lambda wired in `:app`.
- ViewModels inject **use cases only**, never repositories. Use cases used by 2+ features go in `core:domain/usecase`, else in the feature's `domain/usecase`.
- In `core:data` and features everything is `internal` except a feature's routes and `NavGraphBuilder.<feature>Graph()`.
- Supabase is the source of truth and Room is the cache. The UI observes Room Flows, and repositories refresh from Supabase and upsert into Room.
- Every screen has `XState` (immutable), `XAction` (sealed), `XViewModel.onAction()`, `XRoot` (wiring) and `XScreen` (stateless, previewable). `XEvent` (Channel + `ObserveAsEvents`) only for one-off effects the ViewModel alone knows about; plain click navigation calls the callback directly.
- Errors are typed with `Result<D, E : Error>` (`DataError`, `AuthError`, validation enums) and become `UiText` in the ViewModel. Never show raw exception messages.
- Secrets: the app holds only the Supabase URL and anon key (`local.properties` → BuildConfig). Never put the Gemini key or a service-role key in the app or in git.
- Every table has `user_id` and the RLS policy `user_id = auth.uid()`.
- Keep user-facing strings in the owning module's `strings.xml` (shared ones in `core:designsystem`). Inject a `@Dispatcher(IO)` dispatcher only where blocking work switches threads; ViewModels never touch dispatchers.
- MVP scope is fixed in `docs/PLAN.md` §1. Don't build out-of-scope features (OCR, notes, flashcards, quizzes, tags, Google sign-in). Collections were moved into scope on 2026-11-28 by the user (M7).

## UI / design
- **For all UI work, read `design/README.md` first,** then the matching file in `design/screens/` (with `design/tokens.css`). The canonical canvas is linked in the README.
- Colours, type and shapes come from the theme (`core:designsystem/theme`, mapped from the design tokens). Icons come from `RecallIcons` (the design's own glyphs); no material-icons-extended. **No hard-coded hex values or font sizes in screens.** Support light and dark themes, with dynamic color off.
- Use Material 3 components restyled to match the design. Hide the out-of-scope elements listed in the README (4-tab nav: Library, Search, Ask, Profile). Collections UI is shown from M7 on; tags stay hidden.

## Skills to use
These are installed as plugin skills. Use them when their topic comes up:
- `android-presentation-mvi`: ViewModels, State/Action/Event, Root/Screen, UiText, SavedStateHandle
- `android-compose-components`: any non-screen composable, previews, theme usage
- `android-module-structure`: where modules, packages, use cases, repositories and shared code live
- `android-navigation`: type-safe routes, one nav graph per feature module, wiring in `:app`
- `android-data-layer`: repositories, data sources, DTOs, mappers, Room entities (with supabase-kt in place of Retrofit)
- `android-error-handling`: Result, DataError, onSuccess/onFailure
- `android-di-hilt`: Hilt modules, ViewModel injection, qualifiers, `@HiltWorker`
- `android-unit-testing`: tests (JUnit5, AssertK, Turbine, fakes)
