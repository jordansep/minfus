---
title: 'Link a recognised work when its page is opened'
type: feature
ticket: '1'
created: '2026-12-18'
status: in-progress
baseline_revision: '20c13d370e27b849b7b35f5737a88f6c1a813f87'
route: full
route_source: auto
risk: high
review: ''
review_source: ''
lenses_ran: []
review_loop_iteration: 0
context:
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-vincular-una-obra-reconocida.md
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/epic-vincular-y-leer.md
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-reconocer-al-scrollear/tickets/story-reconocer-tus-obras-en-cualquier-extension.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E02-REQ-01, E02-REQ-02, E02-REQ-03, E02-REQ-04, E02-REQ-05, E02-REQ-06, E02-REQ-07, E02-REQ-08, E02-REQ-09, E02-REQ-10, E02-REQ-11, E02-REQ-12, E02-REQ-13, E02-REQ-14, E02-REQ-15, E02-REQ-16; INV-2, INV-3

**Problem:** Story 1.1 marks your works on other extensions, but opening one of those pages still offers to add it as a second library entry, and nothing remembers that the page is the same work.

**Approach:** A Minfus link file joins pages to library works by source and URL. Opening a firm match links it with an undo snackbar; a possible match asks "¿Es tu obra «X»?". Both manga pages show the link and can undo it, and a linked page's library button and browse long press open your work.

Owner decisions (2026-12-18): firm links itself on open with "Vinculada a tu obra" and undo; possible asks with Sí/No and No stops asking and marking; links shown and removable on both pages; the linked page's library button shows it's in the library and opens your work; Minfus strings go in `strings_minfus.xml` in English and Spanish.

Owner answers to the plan's questions (2026-12-18): undo and unlink count as No (E02-REQ-06); long press on a linked page while browsing opens your work (E02-REQ-13); a linked page shows the library icon and your chapter in browse lists even when its title only matches as possible (E02-REQ-14); a work removed from the library keeps its links on disk, ignored until it returns (E02-REQ-16).

## Boundaries & Constraints

**Always:** INV-2 — links and refusals live in a Minfus file under `filesDir/minfus/`, never in Mihon's database. INV-3 — no path in this story adds a linked page to the library.

**Never:** read progress or chapters on the linked page (2.2); library update or "continue reading" across pages (2.3); merging existing duplicates (2.4); links in backups (2.5). Never change Mihon's add-to-library, duplicate dialog or long press for pages that aren't linked.

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| E02-REQ-01, 02 | Firm match opened | Page not linked, not refused | Linked; snackbar "Vinculada a tu obra" with undo | No error expected |
| E02-REQ-06 | Undo or unlink | Linked page | Link removed, page refused for that work, no badge | No error expected |
| E02-REQ-03, 04 | Possible match opened, Sí | Page not linked, not refused | Dialog; Sí links it | Dismissing asks again next time |
| E02-REQ-05 | No | Possible match | Refused: no dialog, no badge | No error expected |
| E02-REQ-07, 08, 10 | Your work opened | Work with linked pages | "También en:" with each source; tap opens the page; unlink per page | Missing page row is recreated from the link |
| E02-REQ-09, 10 | Linked page opened | Work in library | "Vinculada a tu obra «X»" with unlink | No error expected |
| E02-REQ-11, 12, 13 | Library button, browse long press | Linked page | Shows in library; both open your work | No error expected |
| E02-REQ-14 | Linked page in browse | Title only a possible match | Library icon and your chapter | No error expected |
| E02-REQ-15 | Your own saved page opened | Favorite page | No link, no snackbar, no dialog | No error expected |
| E02-REQ-16 | Work left the library | Link kept on disk | Page treated as unlinked; link back if the work returns | No error expected |
| INV-2 | Restart | Links and refusals saved | Both still apply | Unreadable file → no links, logged |

</frozen-after-approval>

## Code Map

- `app/src/main/java/minfus/linked/TitleMatcher.kt` -- `TitleEntry(mangaId, titles, chapter)` and `TitleMatcher.match(title)`; matching rules stay as they are.
- `app/src/main/java/minfus/linked/TitleIndex.kt` -- builds `TitleEntry` per library work from `LibraryManga.manga` (`source`, `url`, `title`); Metro singleton, file cache pattern in `filesDir/minfus/`.
- `app/src/main/java/minfus/linked/RecognizedWorkBadge.kt` -- badge reads `context.appGraph.titleIndex.matcher`; called from `BrowseSourceComfortableGrid.kt:77`, `BrowseSourceCompactGrid.kt:77`, `BrowseSourceList.kt:70`, `GlobalSearchCardRow.kt:71` (its `MangaItem` gets title and favorite only; the caller has the `Manga`).
- `app/src/main/java/eu/kanade/tachiyomi/ui/manga/MangaScreen.kt:73` -- route composable: `viewModel.snackbarHostState`, `navigator`, `onAddToLibraryClicked` (line 121), `MangaRoute(id)`.
- `app/src/main/java/eu/kanade/presentation/manga/MangaScreen.kt` -- `MangaActionRow(favorite = state.manga.favorite, …)` in `MangaScreenSmallImpl` (ACTION_ROW item, ~390) and `MangaScreenLargeImpl` (~610).
- `app/src/main/java/eu/kanade/tachiyomi/ui/browse/source/browse/BrowseSourceScreen.kt:218` -- `onMangaLongClick`: remove / duplicate dialog / add. Global search long press already only opens the page.
- `app/src/main/java/mihon/app/di/AppGraph.kt:125` -- `val titleIndex: TitleIndex`; add the store beside it.
- `domain/.../manga/interactor/GetManga.kt` -- `subscribe(url, sourceId): Flow<Manga?>` finds a page row; `NetworkToLocalManga` inserts one. Don't upsert an existing row: its conflict clause overwrites `remote_memo`.
- `android.util.AtomicFile` -- atomic file writes, as `DownloadCache` uses.
- `i18n/src/commonMain/moko-resources/{base,es}/strings_minfus.xml` -- Mihon has no undo, yes or no strings.

## Tasks & Acceptance

**Execution:**
- [ ] `app/src/main/java/minfus/linked/TitleMatcher.kt` -- add `page: PageRef` and display `title` to `TitleEntry`; add `entry(mangaId)` and `entry(page)` lookups -- links resolve to library works by source and URL
- [ ] `app/src/main/java/minfus/linked/TitleIndex.kt` -- fill `page` and `title` -- feeds the lookups
- [ ] `app/src/main/java/minfus/linked/WorkLinks.kt` -- new: `PageRef`, `WorkLinks` (linked pages with their title, refusals) with `link`, `unlink`, `refuse`, `workOf`, `pagesOf`; `recognize()` for badges and `pageLinkState()` (`None`, `Work`, `Linked`, `Firm`, `Possible`) for the manga page -- pure, unit-tested logic
- [ ] `app/src/main/java/minfus/linked/LinkStore.kt` -- new Metro singleton: `StateFlow<WorkLinks>` read from and written to `filesDir/minfus/links.json` off the main thread; `localMangaId(page)` finds or inserts the page row; `linkedWorkId(manga)` -- persistence and lookups for UI
- [ ] `app/src/main/java/minfus/linked/LinkedWorkSection.kt` -- new composables: the "También en:" row with a chip per page (tap opens, close icon unlinks) and the "Vinculada a tu obra «X»" row with an unlink button; `LinkPrompts`: auto-link with undo snackbar in a screen-scoped coroutine, and the Sí/No dialog -- the manga page UI
- [ ] `app/src/main/java/minfus/linked/RecognizedWorkBadge.kt` and its 4 call sites -- take the `Manga` and use `recognize()` -- refusals and links change the badge
- [ ] `app/src/main/java/eu/kanade/presentation/manga/MangaScreen.kt` -- add `isInLibrary` and a `linkedWorkSection` slot, shown under `MangaActionRow` in both layouts
- [ ] `app/src/main/java/eu/kanade/tachiyomi/ui/manga/MangaScreen.kt` -- wire state, slot, prompts; library button opens your work on a linked page
- [ ] `app/src/main/java/eu/kanade/tachiyomi/ui/browse/source/browse/BrowseSourceScreen.kt` -- long press on a linked page opens your work
- [ ] `app/src/main/java/mihon/app/di/AppGraph.kt` -- expose `linkStore`
- [ ] `i18n/.../{base,es}/strings_minfus.xml` -- linked, linked to «%1$s», is this your work «%1$s», also on, unlink, undo, yes, no
- [ ] `app/src/test/java/minfus/linked/WorkLinksTest.kt` -- every matrix row's logic plus JSON round trip; adjust `TitleMatcherTest` to the new `TitleEntry`
- [ ] `CHANGELOG.md`, `README.md` -- one line each, plain words

**Acceptance Criteria:**
- WHEN the link file is missing or unreadable, Minfus shall start with no links and log a warning.
- WHEN a link changes, Minfus shall write the file without blocking the main thread.

## Implementation Notes

## Plan Change Log

## Review Triage Log

## Design Notes

Both sides of a link are `PageRef(sourceId, url)`, not manga ids: page rows can be cleared from the database and ids change on restore, so 2.5 can copy the file as is. The page's title is kept so its row can be recreated.

The auto-link snackbar runs in `rememberCoroutineScope()`, not the `LaunchedEffect` that starts it: linking turns the state from `Firm` into `Linked`, which would cancel the effect and dismiss the snackbar.

`TitleIndex` keeps its own cache write; switching it to `AtomicFile` is outside this story.

## Verification

**Commands:**
- `./gradlew :app:testDebugUnitTest --tests 'minfus.linked.*'` -- expected: all pass
- `./gradlew check` -- expected: BUILD SUCCESSFUL, no new compiler warnings, app lint still 0 errors, 103 warnings, 1 hint

**Manual checks (if no CLI):**
- On the phone with the CI APK: every row of the story's Verification table, then count library works and categories before and after; they match.
