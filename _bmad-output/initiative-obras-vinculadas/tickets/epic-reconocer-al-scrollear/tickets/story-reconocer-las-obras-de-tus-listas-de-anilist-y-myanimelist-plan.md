---
title: 'Recognise the works of your AniList and MyAnimeList lists'
type: feature
ticket: '2'
created: '2026-12-23'
status: ready-for-dev
baseline_revision: ''
route: full
route_source: auto
risk: medium
review: ''
review_source: ''
lenses_ran: []
review_loop_iteration: 0
context:
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-reconocer-al-scrollear/tickets/story-reconocer-las-obras-de-tus-listas-de-anilist-y-myanimelist.md
  - AGENTS.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E01-REQ-14 to E01-REQ-28; INV-1, INV-2, INV-4. The story file holds the full wording and its Verification table is the acceptance matrix.

**Problem:** Works you follow on AniList or MyAnimeList but haven't saved look like any other work while browsing, and saving one means tracking it and marking its chapters by hand.

**Approach:** Keep a copy of both lists on the phone, match browse titles against it after the library, and mark matches with the tracker's logo or a "following" icon plus your chapter. Adding a marked work saves its tracks locally and marks its chapters read, without writing to either list.

## Boundaries & Constraints

**Always:**
- Lists are requested on app start and on login only; scrolling makes no request (INV-1).
- A list replaces the saved copy only when every page arrived; another account's copy is dropped.
- Two list works are one by AniList's MyAnimeList id. Without it, they need one shared title plus a shared author, or the same original title and start year; never a one-shot with a series, never with several candidates.
- Adding compares the page with the list: its tracker id decides alone; otherwise its authors and other titles. A mismatch asks "¿Es «X»?" first. No information, or no answer from the page, doesn't ask.
- Yes links, No adds without trackers, dismissing adds nothing. The question comes before the duplicate and category dialogs, and nothing is linked until the work is in the library.
- "Following" uses Mihon's Sync icon. Every icon has a description; new strings go in both `strings_minfus.xml`.

**Never:**
- Call `bind`, `update`, `add` or MyAnimeList's `refresh` while adding: each can write to the list.
- Change the database schema, `gradle/`, Mihon's behaviour for unmarked works, or the long press in global search and migration.
- Import whole lists, support other trackers, or show publication status.

</frozen-after-approval>

## Code Map

Paths under `app/src/main/java/`; `T/` is `eu/kanade/tachiyomi/`, `M/` is `minfus/linked/`.

- `M/TitleIndex.kt` -- started in `MainActivity`; the atomic JSON cache, `toEntries` and `isLoggedInFlow` patterns to reuse.
- `M/TitleMatcher.kt` -- `normalizeTitle`, exact and similar matching. Library-only today.
- `M/WorkLinks.kt` -- `recognize` (badge) and `pageLinkState` (manga page); refusals are applied here.
- `M/RecognizedWorkBadge.kt` -- drawn by both grids, the list and global search.
- `M/LinkedProgress.kt` -- `openingOutcome` gives Mark or PageBehind; reuse it.
- `M/LinkedReading.kt` -- `markRead` avoids deleting downloads; same rule here.
- `T/data/track/myanimelist/MyAnimeListApi.kt` -- `getListPage` pages by 250 but omits `nsfw`, titles and list status.
- `T/data/track/anilist/AnilistApi.kt` -- authenticated client, 25 requests a minute; `findLibManga` only reads. `MediaListCollection` returns chunks, custom lists and private entries.
- `T/ui/browse/source/browse/BrowseSourceViewModel.kt`, `BrowseSourceScreen.kt` -- long press; adds in `changeMangaFavorite`.
- `T/ui/manga/MangaViewModel.kt` -- `toggleFavorite`, `moveMangaToCategoriesAndAddToLibrary`.
- `T/ui/history/HistoryViewModel.kt` -- `addFavorite`, `moveMangaToCategoriesAndAddToLibrary`.
- `mihon/domain/source/interactor/UpdateMangaFromRemote.kt` -- every chapter fetch passes here; `Manga.trackers`, `altTitles` and `author` hold what the page reports.

## Tasks & Acceptance

**Execution:**
- [ ] `M/TrackerLists.kt` (new) -- list entry model and pure functions: status and novel filter, joining both lists, furthest chapter, page-versus-list check -- testable without I/O.
- [ ] `T/data/track/anilist/`, `T/data/track/myanimelist/` and an AniList list query -- read-only full-list requests, and a read-only MyAnimeList entry lookup.
- [ ] `M/TrackerListStore.kt` (new) -- fetch on start and login, save per tracker and account in `minfus/tracker_lists.json`.
- [ ] `M/TitleIndex.kt`, `M/TitleMatcher.kt`, `M/WorkLinks.kt` -- match list works after library works; a firm list match beats a doubtful library one on the badge and the manga page; list titles of a saved work join its entry.
- [ ] `M/RecognizedWorkBadge.kt`, `strings_minfus.xml` (base, es) -- logo, following and doubtful badges.
- [ ] `M/AddListedWork.kt` (new) -- fetch the page, decide whether to ask, then save tracks and mark chapters with progress read at that moment.
- [ ] `UpdateMangaFromRemote.kt` plus a small Minfus file of pending pages -- mark on the first chapters received when the page didn't answer.
- [ ] Browse, manga page and history view models and screens -- call it from the three places, through one shared question dialog.
- [ ] `app/src/test/java/minfus/linked/` -- every "Test unitario" row of the story, including that adding sends no write request.
- [ ] `CHANGELOG.md`, `README.md` -- describe it in plain words.

**Acceptance Criteria:**
- Given the story's Verification table, when each row runs by its check method, then it gives the expected output.
- Given an unmarked work, when it is added from any place, then nothing differs from before.

## Implementation Notes

## Plan Change Log

## Review Triage Log

## Design Notes

From the grid the page is unknown until fetched, so the long press shows a progress dialog while its details and chapters arrive in one request. It can be cancelled, which adds nothing, and after 10 seconds counts as no answer: the work is added and marked later. From the manga page the data is already loaded.

`TrackChapter` raises only trackers behind the chapter you read, so saving tracks as they are keeps "agregar no lo sube; se pone al día cuando leés" true.

## Verification

**Commands:**
- `./gradlew :app:testDebugUnitTest --tests 'minfus.linked.*'` -- expected: all pass.
- `./gradlew check` -- expected: BUILD SUCCESSFUL, no new compiler or lint warnings against the baseline, no `.sq` or `.sqm` change.

**Manual checks:**
- The story's "prueba en el celular" rows, on a device or emulator with real sessions. Confirm there whether MyAnimeList needs `nsfw=true` to list adult works.
