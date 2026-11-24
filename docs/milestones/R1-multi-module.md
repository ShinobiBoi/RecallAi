# R1: Multi-module + Hilt refactor to the updated skills (Level 2 plan)

> **Status: code done on 2026-11-22.** `assembleDebug` passes and 88 unit tests pass. The device demo hasn't been rerun yet. Small deviations from this plan: Contract files stay separate from the Screen files, and validation got a `ValidateNameUseCase` and a `GetPasswordStrengthUseCase` too.

**Why:** you updated the Android skills and asked to rewrite the M1 code to follow them, and to move from one `app` module to multi-module. The updated skills use the **small multi-module pattern** with **Hilt**. Your decisions (2026-11-22):
- **DI: switch Koin → Hilt.**
- **Networking: keep supabase-kt**, hidden inside `:core:data` behind repositories. Retrofit is not added now; it may come in M6 if SSE chat needs a raw HTTP client.

This reverses three decisions in `docs/PLAN.md` §2/§3 and `CLAUDE.md` (single module, Koin, "android-module-structure not applicable"), so both get updated in the same change.

> Replaces the earlier draft of this file, which targeted the old skills (Koin, three modules per feature, `core:presentation`).

**Goal:** same app behaviour as M1 today (splash, onboarding, sign up / sign in / sign out, session restore, 4 tabs, profile), split into the skill's modules with convention plugins and Hilt.

**Demo at the end:** the M1 demo still passes on a device, and `./gradlew assembleDebug test` is green in every module.

**Not in scope:** M2 work (Room, `documents`, upload, WorkManager). Their placement is noted below so M2 can follow it.

---

## 0. Safety net first

The project folder is **not a git repository**. Step 0 is `git init`, a `.gitignore` check (`local.properties`, `build/`, `.gradle/`, `.idea/`), and a baseline commit of today's working M1, so the refactor can be diffed and rolled back. Needs your OK.

## 1. Target modules (exactly the skill's small pattern)

```
:app                    RecallApplication (@HiltAndroidApp), MainActivity (@AndroidEntryPoint),
                        MainViewModel (root state), SplashScreen, MainScaffold (4 tabs; Library/Search/Ask
                        placeholders), RecallNavHost wiring the feature graphs + cross-feature lambdas
:core:model      (JVM)  User, AuthState, SignUpOutcome
:core:domain     (JVM)  util/ Result, Error, DataError, Dispatcher qualifier
                        repository/ AuthRepository, OnboardingRepository   (interfaces)
                        usecase/ ObserveAuthStateUseCase, ObserveOnboardingCompletedUseCase
:core:data       (Android + Hilt)
                        supabase/ SupabaseModule (@Provides SupabaseClient), BuildConfig keys (moved from :app)
                        auth/ AuthRepositoryImpl, UserInfo.toDomain(), Supabase error mapping
                        onboarding/ OnboardingLocalDataSource (DataStore), OnboardingRepositoryImpl
                        network/ SafeSupabaseCall.kt (exceptions → DataError)
                        di/ DataModule (@Binds), DataStoreModule, DispatchersModule
:core:designsystem (Android + Compose)
                        theme/ RecallTheme, Color, Type, Shape, ExtendedColors, RecallIcons
                        components/ RecallButton, RecallTextField, EmptyPlaceholder, BrandMark,
                                    DocThumb, StatusBadge, CitationChip
                        util/ UiText, ObserveAsEvents, DataError.toUiText(), shared error strings
:feature:auth           presentation/ SignIn, SignUp (+ internal PasswordStrengthBar, TermsRow), routes, authGraph()
                        domain/ AuthValidator → ValidateEmailUseCase, ValidatePasswordUseCase,
                                EmailValidationError, PasswordValidationError, AuthError,
                                SignInUseCase, SignUpUseCase
:feature:onboarding     presentation/ Onboarding screen + illustrations + internal PageIndicator, route, onboardingGraph()
                        domain/usecase/ CompleteOnboardingUseCase
:feature:profile        presentation/ Profile screen, route, profileGraph()
                        domain/usecase/ SignOutUseCase
```

`core/` and `feature/` are plain folders. Packages: `com.besha.recallai.core.model`, `…core.domain`, `…feature.auth.presentation`, etc.; each module gets its own `namespace`.

Placement reasons (from the skill's decision steps):
- **Auth and onboarding data are shared**, so their repository interfaces go in `core:domain` and the implementations in `core:data`: `:app` (root state) and Profile both read the session, and `:app` plus Onboarding both read the onboarding flag. Only the *use cases* that one feature needs live in that feature.
- **Shared components:** `DocThumb`, `StatusBadge`, `CitationChip` are used by nothing yet but are "obviously soon" shared (Library, Detail, Ask), so they go to designsystem. `PasswordStrengthBar` (sign-up only) and `PageIndicator` (onboarding only) move into their feature as `internal`.
- **Splash and the tab shell stay in `:app`.** The Library/Search/Ask placeholders become `:feature:library`, `:feature:search`, `:feature:ask` in M2, M5 and M6.
- **Fakes:** `FakeAuthRepository` is needed by `:app`, `:feature:auth` and `:feature:profile` tests, which is the skill's reason for **`:core:testing`** (fakes + `MainDispatcherExtension`). It's the one extra module beyond the base set.
- **M2 preview:** Room lives in `core:data` (split to `:core:database` only if it gets big); the upload worker is a `@HiltWorker` in `core:data` with `HiltWorkerFactory` in `RecallApplication`.

## 2. Convention plugins (`build-logic/convention`, included build)

| Plugin id | Does | Used by |
|---|---|---|
| `recallai.android.application` | AGP app, compileSdk 36 / minSdk 24 / Java 17, JUnit5 platform | `:app` |
| `recallai.android.library` | AGP library, same SDK/Java, JUnit5 + AssertK + Turbine + coroutines-test | all Android libraries |
| `recallai.android.compose` | Compose compiler + BOM + ui / material3 / tooling | designsystem, features, app |
| `recallai.android.feature` | library + compose + hilt + serialization plugin + `hilt-navigation-compose`, lifecycle, navigation + `core:domain` + `core:designsystem` | `:feature:*` |
| `recallai.jvm.library` | `kotlin("jvm")`, Java 17, JUnit5 test deps | `core:model`, `core:domain` |
| `recallai.hilt` | Hilt Gradle plugin + KSP + hilt-android + hilt-compiler | `core:data`, features, app |

No `retrofit` plugin (supabase-kt instead); supabase-kt + Ktor OkHttp are plain dependencies of `core:data`. All versions stay in `gradle/libs.versions.toml`; Koin entries are removed.

## 3. Code changes the updated skills require

**DI** (android-di-hilt)
- `@HiltAndroidApp RecallApplication`, `@AndroidEntryPoint MainActivity` (`by viewModels()`), `@HiltViewModel internal class …ViewModel @Inject constructor`, `hiltViewModel()` only in Root composables.
- `core:data`: `internal` impls with `@Inject constructor`; `DataModule` (`@Binds @Singleton`), `SupabaseModule` / `DataStoreModule` / `DispatchersModule` (`@Provides`). `core:domain` uses `javax.inject` only.
- Koin and `core/di/Modules.kt` are deleted.

**ViewModels inject use cases only** (module-structure + presentation-mvi)
- SignIn → `ValidateEmailUseCase`, `ValidatePasswordUseCase`, `SignInUseCase`. SignUp → validators + `SignUpUseCase`. Profile → `ObserveAuthStateUseCase`, `SignOutUseCase`. Onboarding → `CompleteOnboardingUseCase`. MainViewModel → `ObserveAuthStateUseCase`, `ObserveOnboardingCompletedUseCase`.
- One-line pass-through use cases are what the skill asks for here; validation is the use case with real logic.

**Error handling** (android-error-handling)
- `DataError.Network` takes the skill's set (`BAD_REQUEST … SERIALIZATION, UNKNOWN`), and `DataError.Local` (`DISK_FULL, NOT_FOUND, UNKNOWN`) is added.
- Auth failures get their own `AuthError`. It lives in `core:domain/util` (not in `feature:auth`) because the shared `AuthRepository` returns it: `INVALID_CREDENTIALS, EMAIL_TAKEN, WEAK_PASSWORD, EMAIL_NOT_CONFIRMED, RATE_LIMITED` plus a wrapped `DataError.Network`. One error type per Result.
- `safeSupabaseCall` in `core:data/network` plays the role of the skill's `safeCall` (supabase-kt `RestException` / `HttpRequestException` / timeouts → typed errors, `CancellationException` rethrown).
- DataStore write failures return `EmptyResult<DataError.Local>` instead of being swallowed.
- Validation returns `EmptyResult<EmailValidationError>` / `EmptyResult<PasswordValidationError>`.

**MVI** (android-presentation-mvi)
- Root + Screen in one file; Contract files fold into it where small.
- Plain click navigation goes straight to the callback, not through `onAction` (SignIn → Create account, SignUp → Back / Sign in, confirm-email dialog → Sign in).
- Events only where the ViewModel alone knows: SignIn / SignUp / Profile error snackbar, Onboarding "flag saved → navigate".
- SignUp's name, email and terms survive process death via `SavedStateHandle` (passwords deliberately not).
- ViewModels never touch dispatchers.

**Navigation** (android-navigation)
- Each feature exposes public `@Serializable` routes and `NavGraphBuilder.<feature>Graph(...)`; everything else is `internal`. Cross-feature jumps (Onboarding → Sign in / Sign up) are lambdas wired in `:app`.

**Components** (android-compose-components)
- Design icons as vector drawables in designsystem, exposed through `RecallIcons`; drop `material-icons-extended`.
- Previews per distinct state, light + dark.
- `PageIndicator` reads its animated width in the layout phase.

**Strings** are split by owner: shared/error strings in designsystem, each feature's own strings in that feature, app/tab strings in `:app`.

**Tests** (android-unit-testing): tests move with their code; each suite starts from a break-vector list. Already known:
- Profile avatar initial takes the first `Char`, so `"😀 Amira"` yields half a surrogate pair. **Real bug today**; fix with the first grapheme and test it.
- Email with combining accents, RTL, zero-width space, U+0000, 10k chars; password of exactly 8 chars containing a multi-codepoint emoji.
- Sign-in result arriving after the user edited the email; double-tap submit.
- Every `AuthError` / `DataError` variant mapping to its own message; DataStore throwing; onboarding flag emitting twice or never during the splash.

## 4. Steps (each ends with a green build)

0. `git init` + baseline commit (your OK).
1. `build-logic` + catalog (Hilt, KSP, javax.inject, hilt-navigation-compose; Koin out) + empty module skeleton in `settings.gradle.kts` with type-safe project accessors.
2. `core:model`, `core:domain` (+ unit tests for Result helpers).
3. `core:designsystem` (theme, components, icons, UiText, strings, previews).
4. `core:data` (Supabase, auth + onboarding repositories, Hilt modules, BuildConfig keys) and `core:testing`.
5. `feature:auth`, `feature:onboarding`, `feature:profile` with use cases, graphs and tests.
6. `:app`: Hilt app/activity, root state, splash, scaffold, NavHost; delete the old packages.
7. Docs: `PLAN.md` §2/§3/§4 + dated note, `CLAUDE.md` (stack: Hilt; architecture: modules + "ViewModels call use cases"; skills list: module-structure now applies, `android-di-hilt` replaces koin), `design/README.md` (where components live).

## 5. Risks

- **Hilt/KSP with AGP 9.0.1 + built-in Kotlin 2.2.10.** Needs a Dagger version with AGP 9 support and the KSP release matching Kotlin 2.2.10. I'll pin them in step 1 and stop to tell you if they don't resolve, rather than bump AGP.
- **`kotlin("jvm")` next to AGP's built-in Kotlin** in convention plugins: KGP must be exactly 2.2.10. Fallback: make `core:model`/`core:domain` Android libraries with no Android code, flagged if needed.
- **supabase-kt is a deviation from the data-layer skill** (Retrofit). It stays `internal` to `core:data`, so swapping later touches only that module.
- **Every file changes package**, and 8 modules add some build time. Behaviour must not change: existing tests (moved) plus the device demo show that.

## Verification

- `./gradlew assembleDebug` and `./gradlew test` green in all modules.
- Dependency check: no `:feature:*` depends on `:core:data` or another feature; grep shows no `Impl`, supabase or Ktor import outside `core:data`, and no repository injected into a ViewModel.
- On a device (you): the M1 demo again — splash → onboarding → sign up → kill + reopen still signed in → sign out — in light and dark.
