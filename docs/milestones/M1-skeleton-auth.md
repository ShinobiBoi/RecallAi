# M1: Skeleton + auth (Level 2 plan)

**Goal:** A buildable app with the Recall theme, a 4-tab shell, and email/password auth against the Supabase project **"Recall Ai"**, with the session kept across restarts.
**Demo:** fresh install → Sign up → land in Library (empty placeholder) → kill the app → reopen and stay signed in → Profile → Sign out → back to Sign in. Dark mode follows the system.
**Out of this milestone:** Room, WorkManager and the database tables (they arrive in M2 when first used), Google sign-in, password reset.

**Added after approval (2026-11-22, user request):** a full-design Compose splash and 3-page first-run onboarding (DataStore flag, Skip → Sign in, Get started → Sign up).

## Supabase project (checked 2026-11-22)
- Name "Recall Ai", ref `jrocboddrfnioypiqhve`, region eu-west-1, Postgres 17, status ACTIVE_HEALTHY.
- The `public` schema is empty and `vector` is not installed yet. Both are fine for M1, since auth uses only the built-in `auth` schema. `vector` gets enabled in M3.
- The app uses the project URL plus the **publishable key** (`sb_publishable_…`, not the legacy anon JWT). Both go in `local.properties`, which is gitignored, and get exposed through `BuildConfig`. Neither key is written into tracked files.
- **Action for you (Dashboard → Authentication → Sign In / Providers → Email):** decide on "Confirm email". With it **off**, sign-up logs you straight in, which is the easiest demo. With it **on**, the app shows a "Check your inbox" state after sign-up (both cases are handled). Recommended for development: off.
- No migrations and no Edge Functions in M1.

## Steps

### 1. Build setup
- `gradle/libs.versions.toml` + `app/build.gradle.kts`:
  - Align the toolchain for AGP 9.0.1: AGP 9 has Kotlin built in, so raise Kotlin to the version AGP 9 requires and update the Compose BOM to the current stable.
  - Add these plugins: `kotlin-serialization`, `de.mannodermaus.android-junit5`.
  - Add these dependencies (pin the latest stable versions at implementation time):
    - Koin (`koin-android`, `koin-androidx-compose`)
    - Navigation Compose (type-safe)
    - `kotlinx-serialization-json`
    - `lifecycle-runtime-compose` / `lifecycle-viewmodel-compose`
    - `core-splashscreen`
    - supabase-kt BOM with `auth-kt` and `postgrest-kt`, plus the Ktor OkHttp engine
    - `material-icons-extended`, or vector drawables for the design icons
    - Tests: JUnit5 (jupiter api/engine/params), AssertK, Turbine, `kotlinx-coroutines-test`
  - Remove the JUnit4 template tests.
- `buildFeatures.buildConfig = true`. Read `SUPABASE_URL` and `SUPABASE_PUBLISHABLE_KEY` from `local.properties` into `BuildConfig`, and fail the build with a clear message if they are missing.
- Manifest: `INTERNET` permission, an `Application` class (`RecallApp`), and a splash theme.

### 2. Core
- `core/domain/Result.kt`: `Result<D, E : Error>`, `EmptyResult`, `map`, `onSuccess`, `onFailure`, `asEmptyResult` (android-error-handling skill).
- `core/domain/DataError.kt`: `Network` (NO_INTERNET, TIMEOUT, SERVER, UNKNOWN), `Auth` (INVALID_CREDENTIALS, EMAIL_TAKEN, WEAK_PASSWORD, EMAIL_NOT_CONFIRMED, RATE_LIMITED).
- `core/presentation/UiText.kt` + `DataError.toUiText()`, and `ObserveAsEvents.kt`.
- `core/DispatcherProvider` (an interface, faked in tests).
- `core/di/`: `appModule`, `dataModule`, `presentationModule`. `RecallApp.onCreate` calls `startKoin`.

### 3. Theme (from `design/README.md`)
- `ui/theme/Color.kt`: light and dark token palettes. `Theme.kt`: `RecallTheme` with the M3 `colorScheme` mapping from the README, **dynamic color removed**, and `ExtendedColors` (processing/ready/failed + highlight) through a CompositionLocal.
- `Type.kt`: the h1, h2, h3, t, ts, cap and lbl styles mapped to M3 typography slots, with a `serif` style for later use. Fonts are Inter + Source Serif 4 in `res/font`. *Downloading the font files (Google Fonts, OFL) needs your OK at implementation time. Until then the theme falls back to the system sans/serif.*
- `Shape.kt`: radii 12 / 16 / 20 / 26 / 28.
- Rename the template's `RecallAiTheme` to `RecallTheme` and delete the template colours.

### 4. Shared components (`ui/components/`, with light and dark previews)
- `RecallButton` (filled, tonal, outlined variants, 52 dp pill)
- `RecallTextField` (leading icon, focused border, password toggle, error text)
- `PasswordStrengthBar`
- `RecallTopBar`, with back navigation as an icon button
- `EmptyPlaceholder`, used by the tabs that aren't built yet

### 5. Auth data + domain
- `domain/model/User.kt` (id, email, name). `domain/model/AuthState` has `Loading`, `SignedIn(user)` and `SignedOut`.
- `domain/repository/AuthRepository`: `authState: Flow<AuthState>`, `signIn(email, pw): EmptyResult<DataError>`, `signUp(name, email, pw): Result<SignUpOutcome, DataError>` where the outcome is `SignedIn` or `ConfirmEmail`, and `signOut()`.
- `domain/validation/AuthValidator`: email format, password ≥ 8 characters, strength score 0–3 (length, digit, symbol), non-empty name. Pure Kotlin.
- `data/remote/SupabaseClientProvider`: `createSupabaseClient(url, key) { install(Auth); install(Postgrest) }`. Sessions persist through auth-kt's default session manager.
- `data/auth/SupabaseAuthRepository`:
  - Maps `sessionStatus` to `AuthState`.
  - The name is stored in `user_metadata.full_name`.
  - Maps supabase-kt and Ktor exceptions to `DataError`.

### 6. Navigation shell
- Routes (`@Serializable`), all in `ui/navigation/`:
  - Auth graph: `SignIn`, `SignUp`.
  - Main graph: `Library`, `Search`, `Ask`, `Profile`.
- `MainActivity`:
  - `installSplashScreen()` keeps the system splash (brand indigo `#3B31B8` + logo) up while `authState` is `Loading`. Once it resolves, the start graph is chosen by session. This replaces a separate Compose splash.
  - `AuthState` is observed at the root. Changing to `SignedOut` clears the back stack to `SignIn`, and changing to `SignedIn` clears it to `Library`.
- `MainScaffold` uses a `NavigationBar` styled like `design/screens/Nav.html`: 4 items, a pill indicator, and the Library/Search/Chat/User icons. Library, Search and Ask show `EmptyPlaceholder` for now.

### 7. Screens (MVI: State / Action / Event, Root + Screen, android-presentation-mvi skill)
- **SignIn** (`design/screens/SignIn.html`)
  - Uses the logo tile, the "Welcome back" title, the email and password fields, and the "Sign in" button. The footer has a "Create an account" link.
  - Hidden: Google button, "or" divider, "Forgot password".
  - State: email, password, isPasswordVisible, isLoading, emailError, canSubmit.
  - Actions: change email, change password, toggle visibility, submit, go to sign-up.
  - Events: `Error(UiText)` (snackbar).
- **SignUp** (`design/screens/SignUp.html`): name, email, password + strength bar + hint, a terms checkbox that must be checked, "Create account", and a "Sign in" link. When the outcome is `ConfirmEmail`, it shows a "Check your inbox" message and goes to SignIn.
- **Profile** (a cut-down `design/screens/Settings.html`): avatar initial, name, email, and a "Sign out" row/button with a confirm dialog.
- Package per feature: `ui/feature/auth/signin/…`, `ui/feature/auth/signup/…`, `ui/feature/profile/…`. Strings go in `strings.xml`.

### 8. Tests (JUnit5 + AssertK + Turbine, `FakeAuthRepository`)
- `AuthValidatorTest`: empty or space-only input, unicode/emoji email, a password of exactly 8 characters, and each step of the strength score.
- `SignInViewModelTest`:
  - Submit is disabled until the input is valid.
  - While loading, a double submit sends only one call.
  - Invalid credentials produce an Error event with the right UiText.
  - Success emits no error, because navigation is driven by `authState`.
- `SignUpViewModelTest`: the terms checkbox is required, and both the `ConfirmEmail` and `SignedIn` outcomes are covered.
- `ProfileViewModelTest`: confirming sign-out calls the repository.

## Files (representative)
`gradle/libs.versions.toml`, `app/build.gradle.kts`, `AndroidManifest.xml`, `RecallApp.kt`, `MainActivity.kt`,
`core/{domain,presentation,di}/…`, `ui/theme/{Color,Type,Shape,Theme,ExtendedColors}.kt`, `ui/components/…`,
`ui/navigation/{Routes,RecallNavHost,MainScaffold}.kt`, `domain/{model,repository,validation}/…`,
`data/{remote/SupabaseClientProvider,auth/SupabaseAuthRepository}.kt`, `ui/feature/{auth,profile}/…`,
`res/values/strings.xml`, `res/values/themes.xml` (splash), `res/font/…`, `app/src/test/…`.

## Verification
1. `./gradlew :app:assembleDebug` and `./gradlew :app:testDebugUnitTest` both pass.
2. On an emulator: fresh install, sign up with a new email, land on Library, and see the new user in Supabase Auth → Users.
3. Force-stop the app and relaunch: it goes straight to Library with no flash of Sign in.
4. Sign out → Sign in. Signing in with a wrong password shows a snackbar. Turning on airplane mode shows the "No internet" message.
5. Toggle system dark mode: every screen matches the dark palette. Compare screens against `design/screens/*.html`.
6. `git grep` (or a search) finds no key values in tracked files.

## Done → update `docs/PLAN.md`
Tick M1 and add notes: the versions chosen, the state of the email-confirmation setting, and any deviations from the design.
