# Multi-module in Recall AI: review and step-by-step guide

## Context
Written 2026-11-24 after the R1 refactor. Everything below comes from reading the real files (`settings.gradle.kts`, `build-logic/`, every module's `build.gradle.kts`, and the Sign in path end to end).

---

## Part 1 — Rating: **8.5 / 10** (very good for an app this size)

### What's done well
| # | Practice | Where | Why it matters |
|---|---|---|---|
| 1 | **Convention plugins** (`recallai.*`) | `build-logic/convention/src/main/kotlin/*.kt` | A feature's whole build file is 3 lines (`feature/auth/build.gradle.kts`). SDK levels, Compose, Hilt and test setup live in one place, so you can't set them up wrong in a new module. |
| 2 | **Gradle enforces the layer rules** | `AndroidFeatureConventionPlugin.kt` adds only `core:domain` + `core:designsystem` | A feature *can't* import `AuthRepositoryImpl` or Supabase. If it tries, it won't compile. A single module can only ask you to follow these rules; here the build makes you. |
| 3 | **Pure Kotlin (JVM) `core:model` / `core:domain`** | `recallai.jvm.library` | No Android classes can leak into business logic. These modules build faster and test as plain JUnit. |
| 4 | **`internal` everywhere in `core:data`** | `AuthRepositoryImpl`, `DataModule`, `SupabaseModule` | Even `:app`, which does depend on `core:data`, can't touch the implementations. Only Hilt wires them. |
| 5 | **Interface in domain, implementation in data** (dependency inversion) | `AuthRepository` ← `AuthRepositoryImpl` + `@Binds` | Features depend on a contract, not on Supabase. Tests swap in `FakeAuthRepository` from `core:testing`. |
| 6 | **Features never import each other** | `SignedOutNavHost.kt` wires onboarding → auth with lambdas | You can delete or rewrite one feature without breaking another. |
| 7 | **Version catalog + type-safe project accessors** | `libs.versions.toml`, `projects.core.data` | Versions are declared once, and a typo in a module name is a compile error. |
| 8 | **Automatic namespace** | `defaultNamespace()` in `ProjectExtensions.kt` | `:feature:auth` → `com.besha.recallai.feature.auth`, so there's no copy-paste mistake. |
| 9 | **Shared fakes** in `core:testing` | `FakeAuthRepository`, `MainDispatcherExtension` | Every feature's tests reuse the same fakes. |

### Why not 10 — small things (none urgent)
1. **`core:designsystem` depends on `core:domain`.** The only reason is `DataError.toUiText()` (`core/designsystem/.../util/DataErrorToUiText.kt`). A design system is usually "pure UI". This is fine today, but it means a change to `core:domain` rebuilds the design system too. *Keep-simple advice: leave it.* Split out a `core:ui` module (UiText, ObserveAsEvents, error→text) only if `designsystem` starts collecting non-visual code. That's what Now in Android does, but it costs one more module.
2. **Placeholder tab routes live in `:app`** (`LibraryRoute`, `SearchRoute`, `AskRoute` in `app/.../navigation/Routes.kt`). That's correct for now. Each one should move into its own `:feature:*` as it's built (M2 Library, M5 Search, M6 Ask).
3. **The "no feature → core:data" rule depends on the convention plugin alone.** Nothing stops someone from adding `implementation(projects.core.data)` by hand in a feature's build file. *Optional, cheap guard:* a few lines in `AndroidFeatureConventionPlugin` that fail the build if a feature declares `:core:data` or another `:feature:*`. Skip it if you're the only developer.
4. **Unused instrumentation setup:** `app` sets `testInstrumentationRunner` but has no androidTest dependencies. This is a harmless template leftover.

### Things that look tempting but I **don't** recommend (to stay simple)
- Splitting `core:data` into `core:network` / `core:database` / `core:datastore`. Only worth it when `core:data` gets big or build time hurts. One data module is right for 6 milestones.
- `api`/`impl` splits per feature, dynamic feature modules, or a separate module per use case. These are big-team tools.
- Moving feature-only use cases to `core:domain` "just in case". The current rule (shared by 2+ features → `core:domain/usecase`, otherwise the feature's own `domain/usecase`) is the right one.

**Verdict:** the structure follows the "small multi-module" pattern (also used by Now in Android, scaled down) correctly. Keep it as is, and apply items 1–3 only when they actually start to matter.

---

## Part 2 — How it works, step by step

### Step 1 — What a "module" is
A module is a folder with its own `build.gradle.kts`. It compiles separately and produces its own library (`.aar` for Android, `.jar` for pure Kotlin). Code in module A can only use module B if A's build file declares a dependency on B. **That declaration is the whole trick:** what a module *doesn't* depend on, it can't see.

### Step 2 — Gradle finds the modules: `settings.gradle.kts`
```kotlin
pluginManagement { includeBuild("build-logic") }   // 1. load our own plugins first
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS") // 2. enables projects.core.data syntax
include(":app")
include(":core:model", ":core:domain", ":core:data", ":core:designsystem", ":core:testing")
include(":feature:auth", ":feature:onboarding", ":feature:profile")
```
`:core:data` means the folder `core/data/`. If a module isn't listed here, it doesn't exist as far as Gradle is concerned.

### Step 3 — Shared setup: `build-logic` (convention plugins)
Without it, every module's build file would repeat `compileSdk 36`, `minSdk 24`, Java 17, Compose, Hilt, JUnit5… `build-logic` is a small Gradle project that compiles into **our own plugins**:

| Plugin id | Class | What it applies |
|---|---|---|
| `recallai.jvm.library` | `JvmLibraryConventionPlugin` | Kotlin JVM, Java 17, JUnit5 test setup |
| `recallai.android.library` | `AndroidLibraryConventionPlugin` | Android library, SDK levels, auto namespace, tests |
| `recallai.android.application` | `AndroidApplicationConventionPlugin` | Same, for the app |
| `recallai.android.compose` | `AndroidComposeConventionPlugin` | Compose compiler + BOM + Material 3 |
| `recallai.hilt` | `HiltConventionPlugin` | KSP + Hilt plugin + hilt-android + compiler |
| `recallai.android.feature` | `AndroidFeatureConventionPlugin` | **library + compose + hilt + serialization + `core:domain` + `core:designsystem` + navigation + `core:testing` for tests** |

So `feature/auth/build.gradle.kts` is just:
```kotlin
plugins { alias(libs.plugins.recallai.android.feature) }
```
…and it gets all of that. A new feature is "make a folder, add 3 lines, add `include` in settings".

### Step 4 — The modules and their jobs
```
                         ┌──────────┐
                         │   :app   │  Application, MainActivity, root nav, wires everything
                         └────┬─────┘
          ┌───────────────────┼────────────────────┬───────────────┐
          ▼                   ▼                    ▼               ▼
  :feature:auth   :feature:onboarding   :feature:profile      :core:data   (app sees it ONLY so Hilt
  (screens, VMs,   (each = UI + its own   ...                  (Supabase,    finds its @Modules)
   feature use     use cases)                                   DataStore,
   cases, routes)                                               repo impls)
          │  │                                                      │
          │  └──────────► :core:designsystem (theme, icons,         │
          │               components, UiText)                       │
          ▼                       │                                 ▼
     :core:domain  ◄──────────────┴─────────────────────────────────┘
     (Result, errors, repository INTERFACES, shared use cases)
          │  (api)
          ▼
     :core:model   (User, AuthState, SignUpOutcome — plain data classes)

     :core:testing (fakes) — testImplementation only, never in the real app
```
**The golden rule:** arrows only point *down*/*inward*. `core:domain` knows nothing about Supabase, Compose or features. `core:data` *implements* what domain defines. Features *use* what domain defines.

### Step 5 — `implementation` vs `api`
- `implementation(X)`: I can use X, but whoever depends on me **can't** see X. That's the default, and it keeps things hidden.
- `api(X)`: I use X, **and** I pass it on to whoever depends on me.

Here, `core:domain` declares `api(projects.core.model)` and `api(coroutines)`. Repository interfaces return `User` and `Flow`, so anyone who uses domain needs those types too. Everything else is `implementation`. For example, `core:data` uses Supabase as `implementation`, so no other module can ever import Supabase.

### Step 6 — Visibility: `internal`
Gradle decides *which modules* can see each other. Kotlin's `internal` decides *which classes* inside a module are visible. In `core:data`, every class is `internal`. `:app` depends on `core:data`, yet `AuthRepositoryImpl` is invisible to it. The only way out of `core:data` is through Hilt bindings to the domain interfaces.

### Step 7 — How a class in one module reaches another: Hilt
This is the part that confuses most people: *the feature never names `AuthRepositoryImpl`, so how does it get one?*
1. `core:domain` defines `interface AuthRepository`.
2. `core:data` has `internal class AuthRepositoryImpl @Inject constructor(remote: AuthRemoteDataSource) : AuthRepository`.
3. `core:data/di/DataModule.kt`: `@Binds @Singleton abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository`. This tells Hilt: "when someone asks for `AuthRepository`, give them `AuthRepositoryImpl`."
4. `core:data/supabase/SupabaseModule.kt`: `@Provides SupabaseClient`, so Hilt can build `AuthRemoteDataSource`.
5. `feature:auth` has `class SignInUseCase @Inject constructor(authRepository: AuthRepository)`. It only knows the interface.
6. `:app` depends on `core:data` (see the comment in `app/build.gradle.kts`), and `RecallApplication` has `@HiltAndroidApp`. When `:app` compiles, Hilt scans **every module on the app's classpath** for `@InstallIn` modules and builds one dependency graph. That's why `:app` must depend on `core:data` even though app code never uses it directly.

So the connection between *feature* and *data* is made **at compile time of `:app`, by Hilt**, not by any import.

### Step 8 — How screens in different modules connect: navigation
- Each feature exposes **only** its route objects + one builder function:
  `feature/auth/.../AuthNavGraph.kt` → `@Serializable data object AuthRoute / SignInRoute / SignUpRoute` and `fun NavGraphBuilder.authGraph(navController)`.
- Inside a feature, it navigates freely (Sign in → Sign up).
- **Across features, it never imports the other feature.** It takes lambdas instead: `onboardingGraph(onNavigateToSignIn = { ... }, onNavigateToSignUp = { ... })`.
- `:app` is the only module that knows every feature, so it fills in those lambdas: `app/.../navigation/SignedOutNavHost.kt` connects onboarding → auth, and `MainScaffold.kt` hosts `profileGraph()` plus the tabs.
- `RecallRoot.kt` + `MainViewModel` pick the top-level surface (Splash / SignedOut / SignedIn) from `ObserveAuthStateUseCase`. Signing in swaps the whole tree, so auth needs no "go to home" callback.

### Step 9 — Full trace: tapping **Sign in**
```
SignInScreen (feature:auth, UI)                       onAction(OnSignInClick)
  → SignInViewModel (feature:auth, @HiltViewModel)    validates, calls use case
  → SignInUseCase (feature:auth/domain/usecase)       authRepository.signIn(...)
  → AuthRepository (core:domain, INTERFACE)           ← Hilt gives the impl
  → AuthRepositoryImpl (core:data, internal)          trims email, delegates
  → AuthRemoteDataSource (core:data, internal)        client.auth.signInWith(Email)  [Supabase]
       errors → AuthError (core:domain) wrapped in Result
  ← Result back up to the ViewModel → error.toUiText() → SignInEvent.Error (snackbar)
On success: Supabase sessionStatus emits → AuthRepositoryImpl.authState → AuthState.SignedIn (core:model)
  → ObserveAuthStateUseCase (core:domain) → MainViewModel.rootState (app) = SignedIn
  → RecallRoot (app) crossfades to MainScaffold
```
Count the module boundaries: feature → domain → data → domain types → app. No arrow goes the wrong way.

### Step 10 — Testing across modules
Feature tests depend on `core:testing` (added by the feature convention plugin as `testImplementation`). They build the ViewModel with real use cases and a `FakeAuthRepository`, so there's no Supabase and no Android. Because `core:domain` is pure Kotlin, this all runs as fast JVM tests.

### Step 11 — Recipe: adding a new feature (what M2 will do for Library)
1. Create `feature/library/build.gradle.kts` → `plugins { alias(libs.plugins.recallai.android.feature) }`.
2. Add `":feature:library"` to `include(...)` in `settings.gradle.kts`.
3. Put shared models (`Document`) in `core:model`, the `DocumentRepository` interface in `core:domain/repository`, and `DocumentRepositoryImpl` (internal) + `@Binds` in `core:data`.
4. In the feature: `presentation/` (State/Action/Event, ViewModel, Root/Screen, `LibraryRoute` + `libraryGraph()`) and `domain/usecase/`.
5. In `:app`: `implementation(projects.feature.library)`, then replace the placeholder `composable<LibraryRoute>` in `MainScaffold.kt` with `libraryGraph(...)` and delete `LibraryRoute` from `app/.../Routes.kt`.

### Step 12 — Quick "where does this go?" table
| You're writing… | Module |
|---|---|
| A data class shared by features (`Document`) | `core:model` |
| A repository interface, `Result`/errors, a use case used by 2+ features | `core:domain` |
| Supabase/Room/DataStore code, DTOs, mappers, repo impls, Hilt `@Module`s | `core:data` (all `internal`) |
| Theme, icons, reusable composables, `UiText` | `core:designsystem` |
| A screen, its ViewModel, a use case only it uses | `:feature:<name>` |
| Fakes for tests | `core:testing` |
| Wiring features together, Application, Activity | `:app` |
