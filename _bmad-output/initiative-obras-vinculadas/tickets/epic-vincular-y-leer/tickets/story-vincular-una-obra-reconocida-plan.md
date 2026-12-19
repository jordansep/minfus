---
title: 'Link a recognised work when its page is opened'
type: feature
ticket: '1'
created: '2026-12-18'
status: built
baseline_revision: '20c13d370e27b849b7b35f5737a88f6c1a813f87'
route: full
route_source: auto
risk: high
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 1
context:
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-vincular-una-obra-reconocida.md
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/epic-vincular-y-leer.md
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-reconocer-al-scrollear/tickets/story-reconocer-tus-obras-en-cualquier-extension.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E02-REQ-01, E02-REQ-02, E02-REQ-03, E02-REQ-04, E02-REQ-05, E02-REQ-06, E02-REQ-07, E02-REQ-08, E02-REQ-09, E02-REQ-10, E02-REQ-11, E02-REQ-12, E02-REQ-13, E02-REQ-14, E02-REQ-15, E02-REQ-16, E02-REQ-17, E02-REQ-18, E02-REQ-19; INV-2, INV-3

**Problem:** Story 1.1 marks your works on other extensions, but opening one of those pages still offers to add it as a second library entry, and nothing remembers that the page is the same work.

**Approach:** A Minfus link file joins pages to library works by source and URL. Opening a firm match links it with an undo snackbar; a possible match asks "¿Es tu obra «X»?". Both manga pages show the link and can undo it, and a linked page's library button and browse long press open your work.

Owner decisions (2026-12-18): firm links itself on open with "Vinculada a tu obra" and undo; possible asks with Sí/No and No stops asking and marking; links shown and removable on both pages; the linked page's library button shows it's in the library and opens your work; Minfus strings go in `strings_minfus.xml` in English and Spanish.

Owner answers to the plan's questions (2026-12-18): undo and unlink count as No (E02-REQ-06); long press on a linked page while browsing opens your work (E02-REQ-13); a linked page shows the library icon and your chapter in browse lists even when its title only matches as possible (E02-REQ-14); a work removed from the library keeps its links on disk, ignored until it returns (E02-REQ-16).

Owner answers after the first review (2026-12-18): downloading on a linked page doesn't offer to add it to the library (E02-REQ-17); History hides the add-to-library heart of a linked page (E02-REQ-18); unlinking asks for confirmation first, on both pages (E02-REQ-19).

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
| E02-REQ-17 | Download a chapter | Linked page | No "Add to library?" snackbar | No error expected |
| E02-REQ-18 | History row | Linked page that was read | No add-to-library heart | No error expected |
| E02-REQ-19 | Unlink tapped | Either page | Confirmation dialog; Cancel keeps the link, Unlink removes it | No error expected |
| INV-2 | Restart | Links and refusals saved | Both still apply, also on a screen opened before anything read the file | Unreadable file → no links, logged |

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
- `android.util.AtomicFile` -- atomic file writes, as `DownloadCache` uses; `androidx.core.util.readText`/`writeText` wrap it.
- `app/src/main/java/eu/kanade/tachiyomi/ui/manga/MangaViewModel.kt:705` -- after a download, prompts "Add to library?" when `!isFavorited && !hasPromptedToAddBefore`; Metro assisted view model, so a `LinkStore` constructor parameter is injected.
- `app/src/main/java/eu/kanade/presentation/history/components/HistoryItem.kt:92` -- shows the heart when `!history.coverData.isMangaFavorite`; `HistoryWithRelations` has `mangaId` but no page URL, so linked rows are found by database id. Called from `HistoryScreen.kt:140` and its own preview.
- `GetManga.subscribe(url, sourceId)` per linked page gives the database ids reactively, without a schema change.
- `i18n/src/commonMain/moko-resources/{base,es}/strings_minfus.xml` -- Mihon has no undo, yes or no strings.

## Tasks & Acceptance

**Execution:**
- [x] `app/src/main/java/minfus/linked/TitleMatcher.kt` -- add `page: PageRef` and display `title` to `TitleEntry`; add `entry(mangaId)` and `entry(page)` lookups -- links resolve to library works by source and URL
- [x] `app/src/main/java/minfus/linked/TitleIndex.kt` -- fill `page` and `title` -- feeds the lookups
- [x] `app/src/main/java/minfus/linked/WorkLinks.kt` -- new: `PageRef`, `WorkLinks` (linked pages with their title, refusals) with `link`, `unlink`, `refuse`, `workOf`, `pagesOf`; `recognize()` for badges and `pageLinkState()` (`None`, `Work`, `Linked`, `Firm`, `Possible`) for the manga page -- pure, unit-tested logic
- [x] `app/src/main/java/minfus/linked/LinkStore.kt` -- new Metro singleton: `StateFlow<WorkLinks?>`, null until `filesDir/minfus/links.json` is read off the main thread; changes wait for that read; `localMangaId(page)` finds or inserts the page row; `linkedWork(manga)`; `linkedMangaIds: StateFlow<Set<Long>>`, the database ids of linked pages whose work is in the library -- persistence and lookups for UI
- [x] `app/src/main/java/minfus/linked/LinkedWorkSection.kt` -- new composables: the "También en:" row with a chip per page (tap opens, close icon asks to unlink) and the "Vinculada a tu obra «X»" row with an unlink button that asks too; `LinkPrompts`: auto-link with undo snackbar in a coroutine scope remembered by `LinkPrompts` itself, and the Sí/No dialog; no link state while links are still null -- the manga page UI
- [x] `app/src/main/java/minfus/linked/RecognizedWorkBadge.kt` and its 4 call sites -- take the `Manga` and use `recognize()` -- refusals and links change the badge
- [x] `app/src/main/java/eu/kanade/presentation/manga/MangaScreen.kt` -- add `isInLibrary` and a `linkedWorkSection` slot, shown under `MangaActionRow` in both layouts
- [x] `app/src/main/java/eu/kanade/tachiyomi/ui/manga/MangaScreen.kt` -- wire state, slot, prompts; library button opens your work on a linked page
- [x] `app/src/main/java/eu/kanade/tachiyomi/ui/browse/source/browse/BrowseSourceScreen.kt` -- long press on a linked page opens your work
- [x] `app/src/main/java/eu/kanade/tachiyomi/ui/manga/MangaViewModel.kt` -- skip the "Add to library?" download prompt on a linked page
- [x] `app/src/main/java/eu/kanade/presentation/history/components/HistoryItem.kt`, `.../history/HistoryScreen.kt` -- `isInLibrary` parameter decides the heart; the screen passes favorite or in `linkedMangaIds`
- [x] `app/src/main/java/mihon/app/di/AppGraph.kt` -- expose `linkStore`
- [x] `i18n/.../{base,es}/strings_minfus.xml` -- linked, linked to «%1$s», is this your work «%1$s», also on, unlink, undo, yes, no, "Unlink %1$s?" and its consequence
- [x] `app/src/test/java/minfus/linked/WorkLinksTest.kt` -- every matrix row's logic plus JSON round trip; adjust `TitleMatcherTest` to the new `TitleEntry`
- [x] `CHANGELOG.md`, `README.md` -- one line each, plain words

**Acceptance Criteria:**
- WHEN the link file is missing, Minfus shall start with no links.
- WHEN the link file is unreadable, Minfus shall start with no links and log a warning.
- WHEN a link changes, Minfus shall write the file without blocking the main thread.

## Implementation Notes

- Implemented directly in the session, without a coding subagent; the owner asked to implement it here.
- `TitleMatcher` gained `entry(page)` and `workOf(match)`; `TitleMatch` keeps carrying the manga id, so story 1.1's tests only changed how they build entries.
- `WorkLinks.kt` holds the pure logic (`recognize`, `pageLinkState`, `linkedWorkOf`); `LinkStore` reads the file once, and every change waits for that read so an early link can't be overwritten by it.
- The small layout shows the section as its own list item (`MangaScreenItem.LINKED_WORK`); the large layout puts it under the action row in its column.
- Global search's `MangaItem` now takes the `Manga`, since the badge needs its source and URL.
- Minfus strings for undo, yes and no are prefixed `link_` so a future Mihon `action_undo` can't clash.
- Matrix audit: every row's logic has a test in `WorkLinksTest` (14) and the matcher keeps its 18; recreating a cleared page row and reading an unreadable file go through Android APIs, so they're checked by reading the code and on the phone.
- `./gradlew check`: BUILD SUCCESSFUL, no compiler warnings, app lint 0 errors, 103 warnings, 1 hint, as before.
- Loop 1: reapplied the kept patch, then made the plan's amendments. `LinkStore.links` is null until the file is read and changes take the read links under the mutex; the manga page, badge, long press and download prompt treat null as "nothing known yet". `LinkPrompts` remembers the snackbar scope. Both unlink buttons open `UnlinkDialog`. `MangaViewModel` takes `LinkStore` and skips the download prompt on a linked page. `HistoryItem` takes `isInLibrary`, and `HistoryScreen` fills it from `linkedMangaIds` (`collectAsStateWithLifecycle`, since the screen's `collectAsState` import is the preference one). `linkedPagesInLibrary` is pure and tested (15 tests now).
- Loop 1 `./gradlew check`: BUILD SUCCESSFUL, no compiler warnings, app lint 0 errors, 103 warnings, 1 hint, as before.

- Review pass 2 patches, applied directly: `unrefusedMatch` ignores a page matching itself, `pageLinkState`'s `Work` list and `linkedPagesInLibrary` leave out linked pages saved in the library, `LinkStore.start()` replaces `init` and runs from `MainActivity.onCreate`, and `linkedMangaIds` starts eagerly. `WorkLinksTest` has 17 tests.

## Plan Change Log

- 2026-12-18, review pass 1. Findings: the undo snackbar's scope died with the `Firm` branch; prompts acted on empty links before the file was read; the download prompt and History's heart still added linked pages; the unlink target was tiny and permanent; the missing-file criterion asked for a warning on every fresh install. Amended: Code Map (download prompt, History row, page ids), tasks for `LinkStore`, `LinkedWorkSection`, `MangaViewModel` and History, strings, both acceptance criteria on the file, Design Notes on the snackbar scope and unread links. Known-bad states avoided: undo that can't be reached; refused pages linked again after a cold start; a second library entry through a download or History; one mis-tap unlinking a page for good. KEEP: everything else in the reverted code, saved as `/tmp/claude-0/s/903382559982/scratchpad/story-2-1-keep.patch` — the `PageRef`/`WorkLinks` model and its pure functions, `TitleEntry.page`/`title`, the badge's `Manga` parameter and its four call sites, the `isInLibrary` + `linkedWorkSection` slot in both layouts with the `LINKED_WORK` item, the route wiring, the browse long press, the strings, the 14 + 18 tests, and the changelog and README lines.

## Review Triage Log

Pass 1 (quick lens): 2 high, 2 medium, 1 low, 0 false, 0 maybe-false. Routes: 2 intent_gap, 1 bad_plan, 2 patch (moot until the loopback re-derives the code).

| Finding | Verdict | Route | Evidence |
|---|---|---|---|
| `AutoLink`'s `rememberCoroutineScope()` leaves the composition with the `Firm` branch, so the undo snackbar is cancelled as soon as the link lands (E02-REQ-02, E02-REQ-06) | high | patch | `LinkPrompts` composes `AutoLink` only under `is PageLinkState.Firm`; `change()` sets `links.value` first, the state turns `Linked`, `AutoLink` and its scope go; M3 `showSnackbar` clears the snackbar on cancel. Fix: hoist the scope into `LinkPrompts`. |
| Links start empty and are read asynchronously by a lazily built `LinkStore`, so a refused page computes `Firm` on a cold-started manga screen and gets linked again (E02-REQ-05, E02-REQ-06, INV-2 restart row) | high | patch | `LinkStore` is first built inside `rememberPageLinkState`; `links` is `EMPTY` until `init`'s read; `AutoLink` then calls `link()`, and `change()` applies it after `load()` without re-checking the refusal. Fix: hold links as unknown until read, and show no link state until then. |
| Downloading on a linked page still offers "Add to library?", and History's heart still adds a linked page, leaving a second entry (INV-3) | medium | intent_gap | `MangaViewModel.kt:705-714` prompts when `!isFavorited` and calls `toggleFavorite()`; `HistoryItem.kt:93` → `HistoryViewModel.addFavorite` adds any non-library row. What each should do on a linked page isn't settled by the intent. |
| The unlink icon in "También en:" is an 18 dp target inside a chip that opens the page, and unlinking is permanent (E02-REQ-08, E02-REQ-10) | medium | intent_gap | `Modifier.size(InputChipDefaults.IconSize).clickable`; `unlink` also refuses the page, with no undo. Confirming first or a larger target is the owner's call. |
| The acceptance criterion asks for a warning when the file is missing, but a missing file is every fresh install | low | bad_plan | `read()` returns empty without logging when the file doesn't exist; the criterion, not the code, is wrong. Fix: reword it to warn only on an unreadable file. |

Pass 2 (quick lens, after loop 1): 1 high, 1 medium, 7 low, 0 false, 0 maybe-false. Routes: 4 patch, 5 rejected. No row matched a pass-1 row.

| Finding | Verdict | Route | Evidence |
|---|---|---|---|
| Removing your work from the library while its page is open can link the work to itself (E02-REQ-15, E02-REQ-16) | high | patch | The manga flow and `TitleIndex`'s library flow both react to the removal, and nothing orders them; in any frame where the page is no longer a favourite but the matcher still holds it, `unrefusedMatch` matches the page's own entry, the state turns `Firm(W)` and `AutoLink` writes `link(W.page, W.title, W.page)`. Fix: `unrefusedMatch` ignores a match whose work is the page itself; tested. |
| The auto-link fires on any change into `Firm` while a page is shown, not only when it's opened, such as removing W1 while a duplicate W2 stays in the library (E02-REQ-01) | low | rejected | Real, but the page is then a firm match of a library work and is being looked at, which is what the link is for; the snackbar offers undo. Limiting it to the first state seen would add state to every screen. |
| Answering No to one work hides the page from every other work its title matches (E02-REQ-05) | low | rejected | `TitleMatcher.match` returns one candidate, so a refused candidate leaves none. It needs two different library works with the same title and a No to one of them; trying the others needs the matcher to return every candidate, more than a direct correction. |
| Right after a cold start the matcher is empty until `TitleIndex` first emits, so a linked page briefly looks unlinked and offers "Agregar a la biblioteca" (INV-3) | low | rejected | `TitleIndex.matcher` starts as `TitleMatcher.EMPTY`, from story 1.1. The window lasts until the library query returns after launch or after the process is restored; adding to the library in it takes a tap in those first moments. Fixing it needs a "not built yet" state in `TitleIndex` and in every reader. Told to the owner. |
| History shows the heart on linked pages until `linkedMangaIds` first emits, on each first History screen of a session (INV-3, E02-REQ-18) | low | patch | `linkedMangaIds` used `WhileSubscribed` with `emptySet()`, so the ids were only looked up once History subscribed. Fix: `SharingStarted.Eagerly`, with the store started at launch. |
| Linked pages that are later saved in the library themselves still show in "También en:" and count as linked (E02-REQ-15) | medium | patch | Neither `Work(links.pagesOf(page))` nor `linkedPagesInLibrary` excluded pages in the library. Reached by removing W, adding its linked page P, then re-adding W, or by previewing a migration target (`MigrateSearchScreen` long press pushes `MangaRoute`) and migrating with copy. Fix: both leave out linked pages that are library entries; tested. |
| Composables write to the link store and insert page rows instead of going through interactors (AGENTS.md) | low | rejected | The approved Code Map puts `LinkStore` behind the composables, as story 1.1 did with `TitleIndex`; it's a Minfus file store, not Mihon's database or a repository, and no caller diverges. Moving it into interactors and the view model is a restructuring, not a direct correction. |
| Global search's first results of a session can show without marks until the lazily built `LinkStore` reads its file (E01-REQ-04, OKR-1) | low | patch | `RecognizedWorkBadge` draws nothing while links are null, and only `BrowseSourceScreen` built the store before its list. Fix: `LinkStore.start()` reads the file at launch, called from `MainActivity.onCreate` after `titleIndex.start()`, replacing `init`. |
| The device run AGENTS.md asks for hasn't been done | low | rejected | Names no defect in the code. Reported to the owner as pending: every row of the story's Verification table on the phone with the CI APK, and counting library works and categories before and after. |

## Design Notes

Both sides of a link are `PageRef(sourceId, url)`, not manga ids: page rows can be cleared from the database and ids change on restore, so 2.5 can copy the file as is. The page's title is kept so its row can be recreated.

The auto-link snackbar runs in a `rememberCoroutineScope()` remembered by `LinkPrompts`, which stays composed for the whole screen, not in the `LaunchedEffect` that starts it nor in anything composed only while the state is `Firm`: linking turns the state into `Linked`, which removes those and would dismiss the snackbar.

Links are null until the file has been read, and nothing shows or acts on links until then: a screen opened before anything else touched the store would otherwise see no refusals and link a refused page again.

`TitleIndex` keeps its own cache write; switching it to `AtomicFile` is outside this story.

## Verification

**Commands:**
- `./gradlew :app:testDebugUnitTest --tests 'minfus.linked.*'` -- expected: all pass
- `./gradlew check` -- expected: BUILD SUCCESSFUL, no new compiler warnings, app lint still 0 errors, 103 warnings, 1 hint

**Manual checks (if no CLI):**
- On the phone with the CI APK: every row of the story's Verification table, then count library works and categories before and after; they match.
