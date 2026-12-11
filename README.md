<div align="center">

# Recall AI

**Upload your PDFs, then ask them questions.**

An Android app that summarizes your documents, answers questions **only from your own files** with page citations, and searches everything you've uploaded by meaning instead of keywords.

![Android](https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Supabase](https://img.shields.io/badge/Supabase-Postgres%20%2B%20pgvector-3ECF8E?logo=supabase&logoColor=white)
![Gemini](https://img.shields.io/badge/Google-Gemini-8E75B2?logo=googlegemini&logoColor=white)

</div>

---

## Features

- **PDF library.** Upload PDFs (up to 20 MB and 300 pages each) and watch them move through processing with live progress.
- **Summaries.** Each document gets a short summary and key points, each linked to its page.
- **Ask (RAG chat).** Ask about one document, a collection, or everything you've uploaded. Answers stream in token by token and cite their sources as numbered chips `[1]`, `[2]`.
- **Citations that open the page.** Tap a citation to open the PDF viewer at the exact cited page.
- **Semantic search.** Find passages by meaning across all your documents, or within one collection.
- **Collections.** Group related documents (for example, all the lectures for one course), then scope Ask and Search to just that group.
- **Light and dark themes** from a custom Material 3 design system, with bundled Inter and Source Serif 4 fonts.
- **Accounts** with email and password. Every row is protected by row-level security, so each user sees only their own data.

## How it works

```
 Android app                                   Supabase
 ───────────                                   ────────
 Pick PDF ─► WorkManager worker
             ├─ upload to Storage  ──────────► pdfs/{user_id}/{doc}.pdf
             ├─ PdfBox: text per page
             └─ POST /ingest  ───────────────► Edge Function: chunk ─► Gemini embeddings (768-d)
                                                ─► pgvector (HNSW) ─► summarize ─► status = ready
 Room cache ◄── Realtime progress ◄─────────── documents table

 Search ──── POST /search ──────────────────► embed query ─► match_chunks (cosine, RLS)
 Ask ─────── POST /chat (SSE stream) ───────► retrieve top-k ─► Gemini answer with [n] citations
 Tap [n] ──► PdfRenderer opens the cited page
```

- **Supabase is the source of truth, and Room is a read cache.** The UI observes Room flows and repositories refresh from the server, so screens stay instant and reactive.
- **Text extraction runs on the device** with PdfBox, so every chunk keeps its exact page number for citations.
- **Gemini is called only from Edge Functions.** No AI key ever ships in the APK; the app holds only the Supabase URL and its publishable key.

## Tech stack

| Layer | Tools |
|---|---|
| UI | Kotlin, Jetpack Compose, Material 3, type-safe Navigation |
| Architecture | MVI (State / Action / Event), use cases, repository pattern, multi-module |
| DI and async | Hilt, Kotlin Coroutines and Flow |
| Local | Room (read cache), DataStore, WorkManager |
| PDF | PdfBox-Android (text extraction), `PdfRenderer` (viewer) |
| Backend | Supabase: Auth, Postgres + pgvector, Storage, Realtime, Edge Functions (TypeScript / Deno) |
| AI | Gemini embeddings (`gemini-embedding-001`, 768-d) and Gemini Flash for summaries and answers |
| Testing | JUnit 5, AssertK, Turbine, hand-written fakes |

## Architecture

The app uses a small multi-module layout. Gradle setup is shared through `build-logic` convention plugins.

```
app/                   Application, MainActivity, nav hosts; wires the feature graphs together
core/
  model/               pure Kotlin domain models
  domain/              repository interfaces, shared use cases, Result and typed errors
  data/                supabase-kt, Room, WorkManager, repository implementations
  designsystem/        theme, icons, shared composables
  testing/             fakes for unit tests
feature/
  auth  onboarding  library  detail  search  ask  viewer  collections  profile
```

- Dependencies point one way: `feature → core:domain ← core:data`. A feature never depends on `core:data` or on another feature, and the build enforces this.
- Each screen follows MVI: an immutable `State`, a sealed `Action`, one-off `Event`s, and a `Root` / `Screen` split so screens are stateless and previewable.
- Errors are typed (`Result<D, E : Error>`) all the way to the UI and shown as localized text, never as raw exception messages.

More detail: [docs/guides/multi-module.md](docs/guides/multi-module.md) and [docs/PLAN.md](docs/PLAN.md).

## Getting started

### Requirements

- Android Studio (recent stable) with JDK 17
- A device or emulator running Android 7.0 (API 24) or newer
- A Supabase project with the `vector` extension enabled, and a Gemini API key

### 1. Configure the app

Create `local.properties` in the project root (it is git-ignored):

```properties
sdk.dir=/path/to/Android/sdk
SUPABASE_URL=https://<your-project>.supabase.co
SUPABASE_PUBLISHABLE_KEY=<your-publishable-or-anon-key>
```

### 2. Set up the backend

The backend has database migrations (tables, RLS policies, the `match_chunks` RPC) and four Edge Functions: `ingest`, `summarize`, `search` and `chat`. With the Supabase CLI:

```bash
supabase link --project-ref <your-project-ref>
supabase db push
supabase secrets set GEMINI_API_KEY=<your-gemini-key>
supabase functions deploy ingest summarize search chat
```

The Gemini key lives only in Supabase function secrets.

### 3. Build and run

```bash
./gradlew assembleDebug        # build the debug APK
./gradlew testDebugUnitTest    # run the unit tests
```

Or open the project in Android Studio and run the `app` configuration.

## Project docs

| Doc | What's inside |
|---|---|
| [docs/PLAN.md](docs/PLAN.md) | Scope, key decisions, data model, pipeline and milestones |
| [docs/milestones/](docs/milestones) | Step-by-step plan for each milestone (M1–M7) |
| [design/README.md](design/README.md) | Design system, tokens and screen references |

## Roadmap

- [x] M1: Skeleton, auth and onboarding
- [x] M2: Upload and library
- [x] M3: Processing pipeline (extraction, chunking, embeddings)
- [x] M4: Summaries
- [x] M5: Semantic search
- [x] M6: Chat with citations and PDF viewer
- [ ] M7: Collections (scoped Ask and Search)

## Author

Built by **Beshoy Mamdouh** ([@ShinobiBoi](https://github.com/ShinobiBoi)).
