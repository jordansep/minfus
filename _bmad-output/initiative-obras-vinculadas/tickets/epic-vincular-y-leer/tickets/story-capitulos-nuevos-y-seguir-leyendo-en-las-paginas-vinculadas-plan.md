---
title: 'New chapters and continue reading across linked pages'
type: feature
ticket: '3'
created: '2026-12-20'
status: built
baseline_revision: '6ffd14fee8c523d8b10390116d44d0c2b093bd66'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
followup_review_recommended: false
context:
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-capitulos-nuevos-y-seguir-leyendo-en-las-paginas-vinculadas.md
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-leer-en-la-pagina-vinculada-plan.md
warnings: [oversized]
deferred:
  - summary: >-
      The update's request count and every phone row of the story's Verification table are unchecked on a device.
    evidence: |-
      AGENTS.md asks for a run on a device or emulator through every path the change touches; none was available to
      this run. By inspection, updateLinkedPages runs after the notification and error file and discards new chapters,
      and linkedPagesToUpdate returns one row per linked page (LinkedChaptersTest), but the HTTP requests per page
      depend on each extension's getMangaUpdate. Settled by updating with and without linked pages on the phone,
      counting requests, and walking the Verification table.
    location: >-
      app/src/main/java/eu/kanade/tachiyomi/data/library/LibraryUpdateWorker.kt updateLinkedPages
    severity: medium (unverified)
---

<intent-contract>

## Intent

**Traces:** E02-REQ-25 to E02-REQ-30; INV-2, INV-3

**Problem:** Linked pages (2.1, 2.2) only get chapters when you open them, the work's page doesn't say a linked page is ahead, and every "continue reading" button opens your own page even when it has fallen behind.

**Approach:** The library update also fetches the chapters of each updated work's linked pages; "También en:" shows "MangaKakalot +3" for a page with chapters above your page's highest; continue reading in the library, the work's page and History opens the first unread chapter after your progress on the furthest page, your page winning ties and pages below your progress never chosen.

Owner decisions (2026-12-20): the update always checks linked pages, with Mihon's filters; the "+N" goes only on the work's page, in that page's chip; furthest = highest numbered chapter, without pages below your progress, your page on a tie; "+N" counts over your page's highest numbered chapter; the library's unread count stays your page's; the library button also shows when only a linked page has chapters after your progress.

Owner decision after the build (2026-12-20): a linked page whose last library update failed isn't chosen for continue reading until an update succeeds again; it still shows in "También en:".

## Boundaries & Constraints

**Always:** your progress is 2.2's saved progress (stored AniList/MyAnimeList tracks and your entry's read chapters), with no tracker request. When your page wins, or the work has no linked pages, every button behaves exactly as in Mihon. INV-2 — no tables or migrations; INV-3 — a linked page never enters the library.

**Never:** requests while scrolling or searching (INV-1); linked pages in the new-chapters notification, Updates, the widget, the new-updates count, auto-downloads or the update error file; linked pages of works the update's filters skip; changes to the unread badge or unread filter; merging duplicates (2.4), backups (2.5).

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| REQ-25 | Update a linked work | Yours to 60, MangaKakalot linked | MangaKakalot's chapters fetched to 63; one extra request per linked page | A linked page that fails is logged only |
| REQ-25 | Work skipped by a filter | "Only ongoing", work completed | Neither the work nor its linked page fetched | No error expected |
| REQ-25 | Linked page row cleared | Link stored, no row | Row recreated, then fetched | No error expected |
| REQ-26 | Page ahead | Yours 1–60, page 1–63 | Chip "MangaKakalot +3" | No error expected |
| REQ-26 | Page level or behind | Page max 60 or 50 | Chip without number | No error expected |
| REQ-27, 30 | Read to 60, page to 63 | Your page all read | Library button shows; opens page's 61 | No error expected |
| REQ-27 | Same from the work's page and History | As above | Opens page's 61; work's page shows its button | No error expected |
| REQ-28 | Page restarts by season | Page max 12, progress 60 | Never chosen | No error expected |
| REQ-29 | Tie | Both reach 63 | Your page, as Mihon picks it | No error expected |
| — | No progress | Nothing read anywhere | Highest page from its first unread numbered chapter | No error expected |
| Owner, after build | Furthest page's last update failed | Page to 63 stored, update errors | Next furthest page, or yours, is chosen; chosen again after an update succeeds | Failure logged |
| Boundary | No linked pages | Any | Update and continue reading as in Mihon | No error expected |

</intent-contract>

## Code Map

- `app/src/main/java/minfus/linked/LinkStore.kt` -- `links: StateFlow<WorkLinks?>` (null until read; `start()` reads it), `localMangaId(LinkedPage)` recreates a cleared row, `linkedWorkId(page)`. `WorkLinks.pagesOf(work: PageRef)`; `linkedPagesInLibrary(links, matcher)` and `TitleIndex.matcher` give pages whose work is in the library.
- `app/src/main/java/minfus/linked/LinkedReading.kt:101` -- `savedProgress(workId): Flow<Double?>`: reuse it as "your progress". Its `yourProgress`/`chaptersReadUpTo` live in `LinkedProgress.kt`.
- `app/src/main/java/minfus/linked/LinkedWorkSection.kt:352` -- `AlsoOnRow` draws one `InputChip` per linked page labelled with the source name; the "+N" goes in that label.
- `app/src/main/java/eu/kanade/tachiyomi/data/library/LibraryUpdateWorker.kt:251` -- `updateChapterList` updates `mangaToUpdate` (already filtered in `addMangaToQueue`) grouped by source under `Semaphore(5)`; field injection via `@Inject private lateinit var` + `graph.inject(this)`. `updateMangaFromRemote(source, manga, updateChapters = true)` syncs a non-library page's chapters; its `newChapters` must be ignored for linked pages.
- `app/src/main/java/eu/kanade/tachiyomi/ui/library/LibraryViewModel.kt:418` -- `getFavoritesFlow` builds `LibraryItem`; `getNextUnreadChapter(manga)` (492) serves the library button. `LibraryItem.kt` holds the item. The button shows on `libraryItem.unreadCount > 0` in `LibraryComfortableGrid.kt:58`, `LibraryCompactGrid.kt:59`, `LibraryList.kt:66`.
- `app/src/main/java/eu/kanade/tachiyomi/ui/manga/MangaScreen.kt:176` -- `onContinueReading = { continueReading(context, viewModel.getNextUnreadChapter()) }`. The FAB shows on `state.hasUnreadChapters` in `eu/kanade/presentation/manga/MangaScreen.kt` (two layouts, ~337 and ~578). `MangaViewModel` already injects `LinkStore` and `LinkedReading`.
- `app/src/main/java/eu/kanade/tachiyomi/ui/history/HistoryViewModel.kt:121` -- `getNextChapter()` (tab reselect) and `getNextChapterForManga(mangaId, chapterId)` (resume button) use `GetNextChapters`.
- `domain/.../manga/interactor/GetMangaWithChapters.kt` -- `subscribe(id)` for live chapters; `GetManga.subscribe(url, sourceId)` for a page's row; `GetChaptersByMangaId.await(id, applyScanlatorFilter)`.
- `app/src/main/java/eu/kanade/tachiyomi/util/chapter/ChapterGetNextUnread.kt` -- `applyFilters(manga, downloadedOnly, downloadManager)` filters chapters as Mihon's button does; `BasePreferences.downloadedOnly`.
- `updatesView.sq` filters `user_favorite_at IS NOT NULL`: Updates and the widget already ignore linked pages.

## Tasks & Acceptance

**Execution:**
- [x] `app/src/main/java/minfus/linked/FurthestPage.kt` -- new, pure: `extraChapters(yourChapters, pageChapters): Int` (distinct recognised numbers above your highest; all when you have none); `furthestLinkedPage(progress, yourChapters, linkedPages): T?` (null when your page ties or wins or no page reaches progress); `nextChapterAfter(progress, chapters): Chapter?` (first unread recognised chapter numbered above progress, by number) -- the rules, unit-tested
- [x] `app/src/main/java/minfus/linked/LinkedChapters.kt` -- new Metro singleton: `linkedPagesToUpdate(work: Manga): List<Manga>` (awaits the links file, one row per linked page, skipping library pages); `extraChapters(workId): Flow<Map<PageRef, Int>>`; `chapterAhead(work: Manga): suspend Chapter?` and `chaptersAhead(): Flow<Map<Long, Chapter>>` (per library work with links, the chosen linked page's next chapter after the page's `applyFilters`; null/absent when your page wins) -- the I/O around the rules
- [x] `LibraryUpdateWorker.kt` -- after the work loop, fetch chapters of `linkedPagesToUpdate` for every work in `mangaToUpdate`, grouped by source under the same semaphore, `updateDetails = false`, discarding new chapters, logging failures -- REQ-25
- [x] `LibraryItem.kt`, `LibraryViewModel.kt`, the three grid/list files -- `LibraryItem.hasLinkedChapterAhead` from `chaptersAhead()`; button shows on `unreadCount > 0 || hasLinkedChapterAhead`; `getNextUnreadChapter` tries `chapterAhead` first -- REQ-27, 30
- [x] `ui/manga/MangaScreen.kt`, `MangaViewModel.kt`, `presentation/manga/MangaScreen.kt` -- for a library work, a `chapterAhead` state; FAB visible on it too; continue reading opens it first -- REQ-27
- [x] `LinkedWorkSection.kt` -- `AlsoOnRow` collects `extraChapters(workId)` and labels a page ahead with `linked_page_extra_chapters` -- REQ-26
- [x] `HistoryViewModel.kt` -- both entry points resolve a history row of a work, or of a page linked to one, to the work and open `chapterAhead` when it exists -- REQ-27
- [x] `i18n/.../{base,es}/strings_minfus.xml` -- `linked_page_extra_chapters`: "%1$s +%2$d" in both
- [x] `app/src/test/java/minfus/linked/FurthestPageTest.kt` -- every matrix row's rule; `LinkedChaptersTest.kt` with mockk -- one row per linked page, none for a page saved in the library, and the links file awaited when still unread
- [x] `CHANGELOG.md` -- one plain line under Added

**Acceptance Criteria:**
- Given a library update over works with N linked pages in total, when it runs, then exactly N extra page fetches happen and the notification, Updates and new-updates count list only your pages.
- Given a work without linked pages, when updating or tapping any continue reading button, then the result is Mihon's.
- Given your page all read and no linked page ahead, when looking at the library, then no continue reading button shows.

## Implementation Notes

- Implemented by a coding subagent in the worktree, without committing.
- `FurthestPage.kt`: `extraChapters`, `furthestLinkedPage` (pages below your progress dropped first, then the highest one; null when your highest numbered chapter ties or beats it), `nextChapterAfter` (progress may be null: first unread numbered chapter).
- `LinkedChapters`: one private flow per work (`workWithLinkedPages`) gives your chapters and each linked page's row and chapters (pages without a row or saved in the library are left out, rows aren't recreated from the UI); `extraChapters(workId)`, `chapterAhead(workId): Flow<Chapter?>` (only for a library work; the chosen page's chapters with scanlator filter + `applyFilters`), `chapterAhead(work)` = its first value, `chaptersAhead()` over the works of `linkedPagesInLibrary`.
- `LinkStore.awaitLinks()` reads the file under the file mutex when `links` is still null, so the worker doesn't depend on `MainActivity` calling `start()`.
- `LibraryUpdateWorker.updateLinkedPages` runs at the end of `updateChapterList`, after the notifications and error file, over `mangaToUpdate`, distinct by page id, grouped by source under the same `Semaphore(5)`; `updateDetails = false`, the result is only logged on failure. Failure to list a work's linked pages is logged and skipped.
- Library: `LibraryItem.hasLinkedChapterAhead` and `canContinueReading` (`unreadCount > 0 || hasLinkedChapterAhead`), used by the three grid/list files; the library combines `chaptersAhead().map { keys }` with an initial empty set so it never waits for links. `getNextUnreadChapter` tries `chapterAhead(manga)` first.
- Manga page: `MangaViewModel.chapterAhead: StateFlow<Chapter?>`; `getNextUnreadChapter()` returns it first; presentation `MangaScreen` gets `hasLinkedChapterAhead` and shows the FAB on it in both layouts. `LinkedWorkSection` takes the shown manga's id for `AlsoOnRow`.
- History: `GetHistory.awaitLast()` added in `domain` (UI reaches the last history row through an interactor, not the repository); both entry points resolve the row's manga to the library work (itself, or the work it's linked to) and open `chapterAhead` when non-null, else Mihon's pick.
- `LinkedChapters` is exposed on `AppGraph` for `AlsoOnRow`.
- Tests: `FurthestPageTest` (15) covers every matrix rule; `LinkedChaptersTest` (5, mockk) covers one row per linked page, none for a page saved in the library or linked to another work, and the links file awaited. All 87 `minfus.linked` tests pass.
- `./gradlew check` BUILD SUCCESSFUL; no compiler warnings; lint 0 errors, 105 warnings as on main (the one in `MangaViewModel` is the pre-existing `StaticFieldLeak` on `context`). Not run on a phone.

- Owner follow-up after the build (applied in the orchestrating session): `WorkLinks.failing` (a set of pages, default empty, so older links files still read) with `recordUpdate(page, succeeded)`, cleared on unlink; `LinkStore.recordUpdate`, and `change` skips the write when nothing changed; `LibraryUpdateWorker.updateLinkedPages` records each linked page's result, rethrowing a cancellation instead of recording it; `LinkedChapters.nextLinkedChapter` leaves failing pages out before choosing, while "+N" still counts them. Only the library update marks a page failing. Owner follow-up: a successful fetch of the page's chapters from its manga page (pull to refresh, or the first fetch on opening it) clears the mark, in `MangaViewModel.fetchAllFromSource`; a failed one leaves it as it was. Tests: 3 in `WorkLinksTest`, 3 in `LinkedChaptersTest` (furthest page chosen, a failing one gives way, all failing → your page). 93 `minfus.linked` tests pass.

## Plan Change Log

## Review Triage Log

### 2026-12-20 — Review pass
- verdicts: 6 findings — high 0, medium 2, low 3, false 1, maybe-false 0
- findings:
  - `[low]` `[patch]` A library or History tap before the links file is read waits for it, even for works without linked pages (`LinkedChapters.chapterAhead(work)` over `links.filterNotNull()`) — real only in the first moments after launch; fixed: `chapterAhead(work)` calls `linkStore.awaitLinks()` first, reading the file on demand.
  - `[medium]` `[patch]` `nextLinkedChapter` re-fetched the page's chapters by hand and read offline mode and downloads once, so the library and work-page buttons went stale (and broke AGENTS.md's derive-from-the-Flow rule) — fixed: page chapters come from `getMangaWithChapters.subscribe(pageId, applyScanlatorFilter = true)`, and `downloadedOnly.changes()` and `downloadCache.changes` (shared, replay 1, emits at start) are inputs of `chapterAhead(workId)`. Side effect: excluded scanlators no longer count toward a linked page's highest chapter or "+N".
  - `[low]` `[reject]` A work removed from the library during an update still fetches its linked pages — only when removed mid-update, and the fix adds a guard; the filters themselves are respected, since only works in `mangaToUpdate` are asked for pages.
  - `[false]` `[reject]` History's resume opens the linked page's next chapter instead of the half-read chapter on your page — REQ-27 and the owner's decision say continue reading opens the first unread chapter after your progress on the furthest page; told to the owner as something to try on the phone.
  - `[medium]` `[defer]` The update's acceptance criterion (N extra fetches, notification and counts untouched) and the phone checks aren't verified — no device in this run; see `deferred`.
  - `[low]` `[reject]` `LinkedChaptersTest` mocks `LinkStore.awaitLinks()`, so the real file read is untested — testing it needs Android's `Context` and `AtomicFile`, more than a direct fix; the read itself reuses `loadedLinks()` from 2.1.

## Design Notes

Resolved while building (not in the ticket): "+N" counts distinct chapter numbers, so two scanlations of 61 count once. The linked page's next chapter goes through that page's chapter filters and offline mode, as Mihon's button does for yours. The work's page shows its button when a linked page is ahead, since the ticket's Verification taps it with your page all read. In History, a row of a linked page resolves to its work too, since reading there leaves that row on top; the tab reselect uses the same pick. Linked pages are fetched after all works so each source keeps one queue; the worker reads the links file itself because it can run before the UI starts.

## Verification

**Commands:**
- `./gradlew :app:testDebugUnitTest --tests 'minfus.linked.*'` -- expected: all pass
- `./gradlew check` -- expected: BUILD SUCCESSFUL, no new compiler warnings, lint still 0 errors and no new warnings

**Manual checks (if no CLI):**
- On the phone with the CI APK: every row of the story's Verification table, plus counting requests of an update with and without linked pages (the ticket's risk check).

## Auto Run Result

- Summary: the library update also fetches the chapters of each updated work's linked pages, outside the notification, Updates, counts, downloads and error file; "También en:" shows "MangaKakalot +3" for a page ahead; continue reading in the library, the work's page and History opens the first unread chapter after your progress on the furthest page, with your page winning ties and pages below your progress never chosen; without linked pages everything is Mihon's.
- Files: `FurthestPage.kt` (pure rules) and `LinkedChapters.kt` (flows and update rows), new; `LinkStore.awaitLinks()`; `LibraryUpdateWorker.updateLinkedPages`; `LibraryItem`/`LibraryViewModel` and the three grid/list files (button on `canContinueReading`); `MangaViewModel.chapterAhead`, both `MangaScreen`s (FAB); `LinkedWorkSection` ("+N" chip); `HistoryViewModel` and `GetHistory.awaitLast()`; `AppGraph`; `strings_minfus.xml` (base, es); `CHANGELOG.md`; tests `FurthestPageTest` (15) and `LinkedChaptersTest` (5).
- Review: 2 patches applied (1 medium, 1 low); 1 deferred (device and request-count checks); 3 rejected — removal mid-update (rare, needs a guard), the half-read chapter in History (matches REQ-27), the mocked links read (needs Android harness).
- Follow-up review recommended: false — patched 0 high, 1 medium, 1 low.
- Verification: `./gradlew spotlessApply :app:testDebugUnitTest --tests 'minfus.linked.*' check` BUILD SUCCESSFUL after the patches; 87 `minfus.linked` tests pass; no compiler warnings; lint 0 errors, 105 warnings as on main. Matrix audit: every row has a passing test in `FurthestPageTest` or `LinkedChaptersTest`; the filter-skipped row is covered by `linkedPagesToUpdate` returning only the asked work's pages plus the worker only asking works in its queue.
- Residual risks: not run on a phone; requests per linked page depend on the extension; the library button appears once the title index is built; History's resume prefers the furthest page over a half-read chapter on yours.
