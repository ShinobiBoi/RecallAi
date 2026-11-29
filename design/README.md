# Recall AI: design reference

Source: Claude Design canvas "Recall AI — Mobile UI"
(https://claude.ai/code/artifact/ed4da8fd-7443-4804-85e7-fc6636b76740). That canvas is the source of truth. This folder holds a local copy of the in-scope screens so sessions can read them offline.

- `tokens.css`: the shared stylesheet every screen links to (as `/_blob/8822e8…`). All colours, type and component styles live here.
- `screens/*.html`: one file per artboard, 390×844 px phone frames. They are HTML mockups and are not meant to render on their own. Read the markup and class names, then match them using `tokens.css`.

## Rules for UI work
- Map tokens to the Compose theme (`:core:designsystem`, package `core.designsystem.theme`) once. Components shared by 2+ features live in `core.designsystem.components`; one-feature pieces stay `internal` in that feature. Screens use `MaterialTheme` and project tokens and never hard-code hex values.
- Ship both light and dark themes (dark = `.dark` block in `tokens.css`). Dynamic color stays off.
- Fonts: **Inter** (UI) and **Source Serif 4** (AI summary text, passages, viewer page). Bundle both in `res/font`.
- Use Material 3 components restyled to match. Don't rebuild Material components from scratch.

## Colour tokens → Material 3

| Token | Light | Dark | M3 role / use |
|---|---|---|---|
| `--ac` | `#4A3FC9` | `#B1AAFF` | `primary` (buttons, FAB, active tab, user bubble) |
| `--onac` | `#FFFFFF` | `#17104F` | `onPrimary` |
| `--act` | `#E6E3FB` | `#34308A` | `primaryContainer` (selected chip, nav pill, citation chip, PDF thumb) |
| `--onact` | `#2B2491` | `#E2DFFF` | `onPrimaryContainer` |
| `--bg` | `#FAF9FD` | `#12111C` | `background` |
| `--sf` | `#FFFFFF` | `#1B1A29` | `surface` / cards / sheets / nav bar |
| `--sf2` | `#F3F1FA` | `#242335` | `surfaceContainer` (inputs, search bar, tonal cards, options) |
| `--sf3` | `#E7E4F4` | `#2E2C44` | `surfaceContainerHighest` (progress track, skeleton, viewer backdrop) |
| `--ln` | `#E4E1EF` | `#34324D` | `outlineVariant` (card borders, dividers) |
| `--ink` | `#17152B` | `#EEEDF8` | `onSurface` / `onBackground` |
| `--ink2` | `#58557A` | `#B6B3D1` | `onSurfaceVariant` (secondary text) |
| `--ink3` | `#6B6884` | `#9F9CBC` | `outline` (captions, labels) |
| `--am` / `--amb` | `#7A4A00` / `#FDEFCF` | `#F5C46B` / `#3A2B0E` | extended: Processing status |
| `--gr` / `--grb` | `#176638` / `#DDF3E5` | `#7ED9A0` / `#12301F` | extended: Ready status |
| `--rd` / `--rdb` | `#A3202C` / `#FCE4E5` | `#FF9CA4` / `#411920` | `error` / `errorContainer` (Failed, delete) |
| `--hl` | `#E1DBFF` | `#3E3994` | extended: search-hit highlight |

Splash uses its own brand indigo `#3B31B8` with `#DAD6FF` subtitle.
Status colours (amber, green) are not M3 roles, so expose them through a small `ExtendedColors` CompositionLocal.

## Type scale (Inter unless noted)
| Class | Size / line | Weight | Use |
|---|---|---|---|
| `.h1` | 28 / 34, -0.02em | 700 | Screen titles |
| `.h2` | 22 / 28, -0.01em | 600 | Sheet titles, section heroes |
| `.h3` | 16 / 22 | 600 | Card titles, top-bar titles |
| `.t` | 15 / 23 | 400 | Body |
| `.ts` | 14 / 20 | 400 | Small body |
| `.cap` | 12 / 16 | 400 | Captions (`--ink3`) |
| `.lbl` | 11 / 16, +0.08em, UPPERCASE | 600 | Section labels |
| `.sf` | Source Serif 4, 16 / 26 | 400 | AI summary |
| `.sn` | Source Serif 4, 15 / 23 | 400 | Search snippets |

## Shape, spacing, elevation
- Radii: card 20, sheet 28 (top), button/search 26 (pill, height 52), small button 20 (h 40), chip 12 (h 36), tag 14 (h 28), badge 12 (h 24), input 16 (h 52), FAB 20 (h 56), doc thumb 12 (52×68).
- Screen horizontal padding 20. Typical vertical gaps: 16 between sections, 10–12 inside lists.
- Card shadow: soft, 1–2 px + 8/24 px blur. Sheet shadow: upward 40 px blur. Use low M3 tonal elevation plus a 1 px `outlineVariant` border on cards.
- Touch targets ≥ 44 dp (icon buttons 44, nav pill 60×32).

## Key components (class → Compose)
- `.btn` / `.btnt` / `.btno` / `.btnd` → Button / FilledTonalButton / OutlinedButton / error-tonal Button
- `.fab` → ExtendedFloatingActionButton "Add"
- `.chip` / `.chip.on` → FilterChip
- `.bdg.am/.gr/.rd` → status badge with dot (Processing / Ready / Failed)
- `.cit` → citation chip (`[n] file · p.12`), `.num` → inline numbered superscript bubble
- `.bar` → LinearProgressIndicator (6 dp, rounded), `.ring` → circular progress with % label
- `.th` → document thumbnail tile ("PDF")
- `.nav` / `.ni` → NavigationBar with pill indicator
- `.tabs` / `.tab` → PrimaryScrollableTabRow
- `.bu` / `.ba` → user / assistant chat bubbles (asymmetric corners 22/6)
- `.compose` + `.send` → chat input pill with round send button
- `.sheet` + `.grab` + `.opt` → ModalBottomSheet with option rows
- `.sk` → skeleton shimmer blocks
- `.search` → search bar pill

## Screens → milestones
| Screen file | Milestone | Notes |
|---|---|---|
| Splash | M1 | Matched exactly in Compose (rings, logo tile, wordmark, tagline, dots). The system splash before it is plain indigo with no icon, so the hand-off doesn't jump. Shown for at least 1.2 s. |
| Onboarding1–3 | M1 | First launch only (stored in DataStore). Skip → Sign in; Get started → Sign up. Adapted to the MVP: page 1 shows PDFs only, and page 3 is "Find it by meaning" (semantic search) instead of flashcards, keeping the same layout. |
| SignIn, SignUp | M1 | Hide the Google button and the "or" divider. Hide "Forgot password" unless it's built. |
| Nav | M1 | **4 tabs**: Library, Search, Ask, Profile (Study is hidden). |
| Settings | M1 | Sign-out (and account info) only. |
| Main (Library), LibraryEmpty, LibraryLoading, AddContent | M2 | No type chips (PDF only). The Collections row came back in M7. The Add sheet shows **only** "Upload PDF". Hide "Explore with a sample". |
| LibraryProcessing, DetailProcessing, DetailFailed | M3 | Stages: extracting → embedding → summarizing. Copy that mentions images/OCR is out of scope. |
| DetailSummary, DetailInfo | M4 | Detail tabs: **Summary / Ask / Details** only. Hide suggested tags and the Tags row (the Collection row came back in M7). |
| Search, SearchResults | M5 | Drop the type filter chips (PDF only). |
| AskEmpty, AskStreaming, AskAnswer, AskNoAnswer, AskScope, DetailAsk, Viewer | M6 | Scope: "This document" / "Everything" (Collection added in M7). Hide the "Make flashcards" / "Save to note" actions. |
| Collections | M7 | Collections list only: hide the Collections / Tags switch and the "Your tags" section. A collection's own screen has no artboard; it reuses the top bar, buttons and document cards. Also M7: the Library "Collections" row (Main), the Detail "Collection" row (DetailInfo), the Collection option in AskScope, and a scope chip on Search. |
| LibraryDark | all | Dark-theme reference (imports Main in dark mode). |

Hidden for the MVP and not copied here: note editor, tags, study decks, flashcards, quizzes. (Collections are in scope since M7.) They remain on the canvas.
