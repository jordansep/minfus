---
title: 'Read on a linked page with your progress'
type: feature
ticket: '2'
created: '2026-12-20'
status: built
baseline_revision: 'bb6d2072f402f6b7440e3d5cb56755e79610cf8a'
route: full
route_source: auto
risk: high
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 2
context:
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-leer-en-la-pagina-vinculada.md
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-vincular-una-obra-reconocida-plan.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E02-REQ-20, E02-REQ-21, E02-REQ-22, E02-REQ-23, E02-REQ-24; INV-2, INV-3

**Problem:** Story 2.1 links a page to your library work, but the linked page opens with nothing read, and what you read there doesn't reach your entry or your AniList and MyAnimeList progress.

**Approach:** Opening a linked page marks its chapters read up to your progress, the highest of AniList, MyAnimeList and your entry's read chapters, and raises the trackers that are behind to it. Finishing a chapter on a linked page marks your entry read up to that number and raises both trackers.

Owner decisions (2026-12-20): progress is the max of AniList, MyAnimeList and your entry; without trackers it's your entry's; marking happens on every open; reading on the linked page also marks your entry; if the page's highest chapter is below your progress nothing is marked and a notice says how far the page goes and where you are; a tracker that doesn't answer counts with its last saved progress; chapters without a recognised number are neither marked nor counted; incognito saves nothing; with automatic tracker updates off Minfus doesn't write to trackers but still marks the page and your entry; trackers behind your entry rise to it.

Owner answers after review pass 2 (2026-12-20): marks Minfus makes on its own never delete downloads, even with "remove after marked as read" on, as Mihon's own automatic marks don't; while a linked page is shown, each time your saved progress rises (your entry, or the trackers' saved progress), such as coming back to the page after reading in your entry, the page is marked up to it without asking the trackers.

## Boundaries & Constraints

**Always:** chapters already read stay read; a tracker's progress never goes down, checked against its refreshed remote value, not only the stored one. INV-2 — no tables, migrations or tracks on the linked page. INV-3 — the linked page never enters the library.

**Never:** new chapters or "continue reading" across pages (2.3); other trackers than AniList and MyAnimeList; tracker requests while scrolling or searching (INV-1); changes to reading your own entry or unlinked pages, or to Mihon's `TrackChapter`/`RefreshTracks`.

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| REQ-20, 21 | Open, trackers uneven | AniList 57, MAL 55, entry 30 | Page read up to 57; MAL raised to 57 | No error expected |
| REQ-20 | Open, no trackers | Entry read up to 30 | Page read up to 30 | No error expected |
| REQ-20, 21 | Open, entry ahead | Entry 60, trackers 57 | Page read up to 60; both trackers to 60 | No error expected |
| REQ-22 | Finish chapter 58 on the page | Trackers 57 | Entry read up to 58; both trackers 58 | Tracker failure logged; next open raises it (REQ-21) |
| REQ-22 | Reread chapter 40 | Trackers 58 | Nothing changes, nothing unread | No error expected |
| REQ-23 | Page tops out below progress | Page max 50, progress 57 | Nothing marked; snackbar with 50 and 57 | No error expected |
| REQ-24 | Tracker refresh fails | Network up, AniList errors | Its stored progress is used | Logged, no toast |
| — | Unnumbered chapters | Page has "Extra" | Neither marked nor counted for page max | No error expected |
| Boundary | Incognito for the page's extension | Open and read | Nothing marked, no tracker writes | No error expected |
| Owner, pass 2 | Automatic mark, "remove after marked as read" on | Opening the page or reading on it | Chapters marked read; downloads kept | No error expected |
| Owner, pass 2 | Back to the open page after reading 59 in your entry | Page read up to 58 | Page read up to 59; no tracker request | No error expected |
| Boundary | Auto tracker update off | Uneven trackers | Page and entry marked; trackers untouched | No error expected |

</frozen-after-approval>

## Code Map

- `app/src/main/java/minfus/linked/LinkStore.kt` -- `linkedWork(manga): TitleEntry?` (null while `links` is unread or the work left the library); `links: StateFlow<WorkLinks?>`.
- `app/src/main/java/minfus/linked/TitleMatcher.kt` -- `TitleEntry(mangaId, page, title, titles, chapter)`; `furthestChapter()`.
- `app/src/main/java/eu/kanade/tachiyomi/ui/manga/MangaViewModel.kt:316` -- `init` waits for the first `State.Success` and fetches chapters when empty; run the open sync right after that fetch, only when `!manga.favorite`. `snackbarHostState` (line 160) shows the notice. Already injects `LinkStore`.
- `app/src/main/java/eu/kanade/tachiyomi/ui/reader/ReaderViewModel.kt:709` -- `updateChapterProgressOnComplete(readerChapter)`, on `appScope`, never reached in incognito (`updateChapterProgress` returns early at 660); call the read sync there. `manga` is the reader's manga.
- `domain/.../track/interactor/GetTracks.kt` -- `await(mangaId)`; `UpsertTrack.await(track)`; `Track.toDbTrack()` / `DbTrack.toDomainTrack()` in `app/.../eu/kanade/domain/track/model/Track.kt`.
- `app/.../data/track/TrackerManager.kt` -- `aniList`, `myAnimeList`, `get(id)`; `Tracker.isLoggedIn`, `refresh(DbTrack)`, `update(DbTrack, didReadChapter)`.
- `eu/kanade/domain/track/service/TrackPreferences.kt:59` -- `autoUpdateTrack: Preference<Boolean>`, the reader's "update progress after reading".
- `eu/kanade/domain/source/interactor/GetIncognitoState.kt` -- `await(sourceId)`, global or per extension.
- `domain/.../chapter/interactor/UpdateChapter.kt` -- `awaitAll(List<ChapterUpdate>)` with `ChapterUpdate(id) { read = true }`, as `ReaderViewModel` marks duplicates; don't use `SetReadStatus`, which deletes downloads when "remove after marked as read" is on. `GetChaptersByMangaId.await(mangaId)`; `Chapter.chapterNumber`, `isRecognizedNumber`.
- `domain/.../manga/interactor/GetMangaWithChapters.kt` -- `subscribe(id): Flow<Pair<Manga, List<Chapter>>>` gives the work's chapters as they change; `GetTracks.subscribe(mangaId)` its stored tracks.
- `AnilistApi.kt:57`, `MyAnimeListApi.kt:113` -- both send `last_chapter_read.toInt()`: trackers hold whole chapters.
- `app/src/main/java/eu/kanade/presentation/util/ChapterNumberFormatter.kt` -- `formatChapterNumber()` for the notice.
- `app/.../data/track/myanimelist/MyAnimeList.kt:136` -- `refresh` is `api.findListItem(track) ?: add(track)`: when the work isn't on your list it adds it, so a MyAnimeList refresh is a write. AniList's `refresh` throws instead.
- `app/src/main/java/minfus/linked/LinkedWorkSection.kt` -- `AutoLink` (`LaunchedEffect` → `linkStore.link`) and `LinkQuestion`'s Sí link the page while its manga page is open, after or during `MangaViewModel.init`; `LinkStore.change` applies them on a launched coroutine.
- Don't use `TrackChapter` (compares only the stored value, then sets the remote to the chapter, which can lower it) nor `RefreshTracks` (touches every tracker and syncs).

## Tasks & Acceptance

**Execution:**
- [x] `app/src/main/java/minfus/linked/LinkedProgress.kt` -- new, pure: `yourProgress(trackerChapters, entryChapters)`, `openingOutcome(progress, pageChapters)` (`Nothing`, `Mark(chapters)`, `PageBehind(pageMax, progress)`), `chaptersReadUpTo(chapters, number)` (unread, recognised, ≤ number) -- unit-tested rules
- [x] `app/src/main/java/minfus/linked/LinkedReading.kt` -- new Metro singleton: `onPageOpened(page: Manga): Outcome` (incognito → nothing; mark page; raise trackers behind) and `onChapterRead(page: Manga, chapter: Chapter)` (mark entry; raise trackers); marks go through `UpdateChapter`; with `autoUpdateTrack` on, AniList/MAL tracks are refreshed (falling back to stored) and raised only when the remote's whole chapter is below the target's whole chapter; with it off, no tracker request at all and progress uses the stored tracks; one `Mutex` serialises every call, so two raises of a tracker never interleave; `savedProgress(work): Flow<Double?>` (stored AniList/MAL tracks + entry chapters, distinct) and `markUpTo(page, progress)` (marks only, no tracker request, no notice) -- the I/O around the rules
- [x] `app/src/main/java/minfus/linked/LinkStore.kt` -- `linkedWorkId(page: PageRef): Flow<Long?>`, the id of the library work the page is linked to, from `links` and `titleIndex.matcher`, distinct -- lets the manga page react to a link made while it's open
- [x] ~~`app/src/main/java/mihon/app/di/AppGraph.kt`~~ not needed: both view models take `LinkedReading` as a constructor parameter -- expose `linkedReading` if the view models can't take it as a constructor parameter
- [x] `app/src/main/java/eu/kanade/tachiyomi/ui/manga/MangaViewModel.kt` -- after the init fetch, for a page outside the library, collect `linkedWorkId(page)`; for each new non-null work call `onPageOpened` and show the `PageBehind` snackbar, then, while that work stays, call `markUpTo` each time its `savedProgress` rises -- REQ-20, 21, 23, 24, a page linked during the visit, and coming back after reading elsewhere
- [x] `app/src/main/java/eu/kanade/tachiyomi/ui/reader/ReaderViewModel.kt` -- in `updateChapterProgressOnComplete`, call `onChapterRead` for a non-library manga -- REQ-22
- [x] `i18n/.../{base,es}/strings_minfus.xml` -- `linked_page_behind`: "This page goes up to chapter %1$s and you’re on chapter %2$s" / "Esta página llega hasta el capítulo %1$s y vas por el %2$s"
- [x] `app/src/test/java/minfus/linked/LinkedProgressTest.kt` -- every matrix row's pure rule
- [x] `app/src/test/java/minfus/linked/LinkedReadingTest.kt` -- with mockk fakes: raises, tracker failure, incognito, auto-update off (no refresh, no update), rereading, a tracker ahead on its site, two overlapping reads never lowering a tracker, exactly one refresh per tracker on opening, a fractional progress not rewriting a tracker at that whole chapter, and `markUpTo` asking no tracker
- [x] `CHANGELOG.md` -- one plain line under Added

**Acceptance Criteria:**
- Given "remove after marked as read" on, when Minfus marks chapters on its own, then no download is deleted.
- Given a linked page whose work has trackers, when it opens, then at most one refresh per AniList/MyAnimeList track is requested, and none while browsing.
- Given the links file isn't read yet, when the page opens, then nothing is marked rather than guessing.

## Implementation Notes

- Implemented by a coding subagent in the worktree, without committing.
- `LinkedProgress.kt` holds the pure rules; `OpeningOutcome.Nothing` is always used qualified, so it never meets `kotlin.Nothing`.
- `LinkedReading` refreshes each AniList/MyAnimeList track of the work once per call (in parallel), upserts the refreshed track, and falls back to the stored one when the tracker fails or is logged out. Only a refreshed track is raised, and only when its remote chapter is below the target; a raise is `Tracker.update(didReadChapter = true)` then upsert, as `TrackChapter` does, minus its delayed-retry queue.
- Opening: skipped for library entries, incognito sources and unread links / pages not linked to a library work. Trackers rise to your progress even when the page is behind (REQ-21 doesn't depend on the page).
- Reading: `ReaderViewModel.updateLinkedWorkRead` launches `onChapterRead` on `appScope`, outside the `progressWrites` mutex, so tracker requests don't hold up later progress writes. Rereading still refreshes the trackers once, then skips the raise.
- `AppGraph` untouched: Metro injects `LinkedReading` into both assisted view models.
- Tests: `LinkedProgressTest` (13) covers every matrix row whose rule is pure; incognito, auto-update off and tracker failure are I/O branches in `LinkedReading`, checked by reading and on the phone.
- Matrix audit (orchestrator): the raises, tracker failure, incognito, auto-update off and rereading had no test, so `LinkedReadingTest` (11, mockk fakes of trackers and interactors) covers them, plus a tracker ahead on its site never lowered. All 59 `minfus.linked` tests pass.
- Lint: 105 warnings, the same count, types and places as main's last report without this change; none are new.

- Loop 1 (re-implemented by a fresh subagent from the kept patch): one `Mutex` around `onPageOpened` and `onChapterRead`; with `autoUpdateTrack` off no tracker is asked anything and opening uses the stored tracks; `LinkStore.linkedWorkId(page)` and `MangaViewModel.syncLinkedPage` mark the page each time it's linked to a new work, including during the visit. `LinkedReadingTest` has 13 tests, among them the overlap one, which fails with the lock removed. All 61 `minfus.linked` tests pass; `./gradlew check` BUILD SUCCESSFUL, no compiler warnings, lint 0 errors, 105 warnings as on main.
- Matrix audit, loop 1: every row has a passing test in `LinkedProgressTest` or `LinkedReadingTest`.

- Loop 2 (fresh subagent from the loop-2 kept patch): marks go through `UpdateChapter` in `markRead`, so no downloads are deleted; raises compare whole chapters; `savedProgress(workId)` (stored AniList/MAL tracks + entry chapters) and `markUpTo(page, progress)` (marks only, under the mutex, skips incognito and pages behind); `syncLinkedPage` uses `collectLatest` on the work id, runs `onPageOpened`, then `markUpTo` on each rise of the saved progress; the page-behind snackbar is launched apart so it doesn't hold that collection. `LinkedReadingTest` has 19 tests. 67 `minfus.linked` tests pass; `./gradlew check` BUILD SUCCESSFUL, no compiler warnings, lint 0 errors, 105 warnings as on main.
- Matrix audit, loop 2: every row, the owner's pass-2 rows included, has a passing test in `LinkedProgressTest` or `LinkedReadingTest`.
- Review pass 3 patch, applied by the loop-2 implementer: `syncLinkedPage` passes the page's current state (`manga ?: page`) to `onPageOpened` and `markUpTo`. Final `./gradlew check`: BUILD SUCCESSFUL, no compiler warnings, lint 0 errors, 105 warnings as on main; 67 `minfus.linked` tests pass. Not yet run on a phone.

## Plan Change Log

- 2026-12-20, review pass 1. Findings: the MyAnimeList refresh adds a missing work to your list, even with automatic updates off; two overlapping raises can lower a tracker; a page linked while its manga page is open isn't marked until reopened. Amended: Code Map (MAL refresh, linking during the visit), tasks for `LinkedReading` (no requests with auto-update off, one mutex), `LinkStore.linkedWorkId`, `MangaViewModel` (react to the link), `LinkedReadingTest`, and the Design Notes' refresh paragraph. Known-bad states avoided: a work you removed from MyAnimeList put back against your setting; a tracker dropping from 59 to 58; the first opening of a just-linked page left unmarked. KEEP: everything in the reverted code, saved as `C:/Users/jorda/.claude/jobs/6dbf6421/tmp/story-2-2-keep.patch` — `LinkedProgress.kt` and its 13 tests, `LinkedReading`'s structure (refreshedTracks/refresh/raise, `WorkTrack`, logging, raise only refreshed tracks below target), the `ReaderViewModel` hook `updateLinkedWorkRead` on `appScope`, `showLinkedPageOutcome`, both strings, the changelog line, and `LinkedReadingTest`'s 11 tests and fakes (adjust auto-update off to expect no refresh; `val _ =` on unused results so the tests compile without warnings).

- 2026-12-20, review pass 2, intent_gap. Findings: automatic marks went through `SetReadStatus` and deleted downloads; coming back to an open linked page after reading in your entry didn't mark it; a fractional progress rewrote both trackers on every open; acceptance criterion 1 had no test; a loose test comment. The owner answered both gaps (in the frozen block). Amended: Code Map (`UpdateChapter`, the work's flows, whole-chapter trackers), tasks for `LinkedReading` (`UpdateChapter`, whole-chapter comparison, `savedProgress`, `markUpTo`), `MangaViewModel` (mark on saved progress rising), tests, an acceptance criterion. Known-bad states avoided: downloads deleted by opening a page; a page left behind after coming back to it; a write to both trackers on every open. KEEP: everything in the reverted code, saved as `C:/Users/jorda/.claude/jobs/6dbf6421/tmp/story-2-2-keep-loop2.patch` — `LinkedProgress.kt` and its 13 tests, `LinkedReading` (mutex, no requests with auto-update off, refreshAll/refresh/raise, `WorkTrack`), `LinkStore.linkedWorkId`, `syncLinkedPage`/`showLinkedPageOutcome`, the `ReaderViewModel` hook, strings, changelog, and `LinkedReadingTest`'s 13 tests and fakes (switch the `setReadStatus` fake to `updateChapter`; put the parallel-fakes comment on its declaration).

## Review Triage Log

Pass 1 (quick lens): 0 high, 3 medium, 2 low, 0 false, 0 maybe-false. Routes: 2 bad_plan, 1 patch (moot until the loopback re-derives the code), 2 rejected.

| Finding | Verdict | Route | Evidence |
|---|---|---|---|
| `LinkedReading.refresh` calls `MyAnimeList.refresh`, which re-adds a work missing from your list, before the `autoUpdateTrack` check (boundary: auto-update off writes nothing) | medium | bad_plan | `MyAnimeList.kt:136` `api.findListItem(track) ?: add(track)`, `add` = `api.updateItem`; the Design Notes claimed a refresh only reads. |
| Overlapping `onChapterRead`/`onPageOpened` calls refresh then raise independently, so a raise to 58 can land after one to 59 (never-lower boundary) | medium | patch | `ReaderViewModel.updateLinkedWorkRead` launches each call on `appScope` outside `progressWrites`; `LinkedReading` has no lock. Fix: one mutex around each call. |
| The open sync runs once in `init`, so a page linked during the visit (Sí always, auto-link when the chapters were already stored) isn't marked until reopened (REQ-20) | medium | bad_plan | `MangaViewModel.init` calls `onPageOpened` once; `AutoLink`/`LinkQuestion` link from composition via `LinkStore.change`'s launched coroutine. The plan never said what a link made during the visit does. |
| Undo after an auto-link that marked the page leaves its chapters read | low | rejected | The boundary keeps read chapters read; unmarking them would need remembering what the sync marked. Told to the owner. |
| The page-behind snackbar waits behind the link snackbar on the same host | low | rejected | `SnackbarHostState` queues; both show, one after the other. |

## Design Notes

"Automatic tracker updates" is `autoUpdateTrack`, the switch the reader already obeys; `autoUpdateTrackOnMarkRead` governs Mihon's manual marking and isn't touched. The REQ-23 notice is a snackbar on the manga page on each open, as 2.1's notices are (ticket note: resolved while building).

Refreshing a MyAnimeList track can add it to your list, so it's a write: trackers are only asked anything when `autoUpdateTrack` is on, where Mihon's own reading refreshes and writes too. With it off, progress comes from the stored tracks. A refreshed track's result is upserted so the stored progress is current, which is also the fallback REQ-24 uses next time. A failed raise after reading isn't queued: the entry is marked, so the next open raises the tracker to it (REQ-21).

## Verification

**Commands:**
- `./gradlew :app:testDebugUnitTest --tests 'minfus.linked.*'` -- expected: all pass
- `./gradlew check` -- expected: BUILD SUCCESSFUL, no new compiler warnings, app lint still 0 errors

**Manual checks (if no CLI):**
- On the phone with the CI APK: every row of the story's Verification table, plus checking AniList and MyAnimeList on the web before and after; progress only rises.

Pass 2 (quick lens, after loop 1): 0 high, 3 medium, 2 low, 0 false, 0 maybe-false. Routes: 2 intent_gap, 3 patch (moot until the loopback re-derives the code). No row matched a pass-1 row.

| Finding | Verdict | Route | Evidence |
|---|---|---|---|
| Automatic marking goes through `SetReadStatus`, which deletes the marked chapters' downloads when "remove after marked as read" is on: opening the page deletes the page's, reading on it deletes your entry's | medium | intent_gap | `SetReadStatus.kt` `if (read && downloadPreferences.removeAfterMarkedAsRead.get())` → `deleteDownload.awaitAll`; Mihon's own automatic marks (`ReaderViewModel` duplicates, `SyncChapterProgressWithTrack`) use `UpdateChapter` instead. The intent doesn't say what automatic marks do to downloads. |
| Coming back to a linked page still on the back stack after reading in your entry doesn't mark the new chapters (Verification row "leer el 59 en tu entrada y volver a abrir") | medium | intent_gap | `syncLinkedPage` runs on a new work id only; reading changes neither it nor `titleIndex.matcher`'s id. Whether returning counts as opening, and whether it asks the trackers again, is the owner's call. |
| A fractional progress (57.5) makes every open write to both trackers again, since they store whole numbers | medium | patch | `AnilistApi.kt:57` and `MyAnimeListApi.kt:113` send `last_chapter_read.toInt()`; the raise filter compares 57 < 57.5. Fix: compare whole chapters. |
| Acceptance criterion 1 (at most one refresh per track) has no test | low | patch | `LinkedReadingTest` only checks zero refreshes. Fix: `coVerify(exactly = 1)` per tracker on an opening. |
| A loose comment in `LinkedReadingTest` reads like a section banner | low | patch | Line 43, cut off from `remoteChapters` by a blank line. Fix: move it onto the declaration. |

Pass 3 (quick lens, after loop 2): 0 high, 0 medium, 1 low, 0 false, 0 maybe-false. Routes: 1 patch. No row matched an earlier row.

| Finding | Verdict | Route | Evidence |
|---|---|---|---|
| `syncLinkedPage` passes the init snapshot of the page to `onPageOpened`/`markUpTo`, so their `favorite` guard misses a page added to the library during the visit | low | patch | While linked, the library button opens your work (`MangaScreen.kt:132`), so it needs the work to leave the library, the page added and the work back, all with the screen alive; rare, but the fix is direct: pass `successState?.manga ?: page` at each call. |
