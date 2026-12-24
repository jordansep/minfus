---
title: 'Show the publication status from AniList and MyAnimeList on the manga page'
type: feature
ticket: '1'
created: '2026-12-23'
status: built
baseline_revision: '716ea6ff27e576d502e9cb3e78c8c05ca6de68e5'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
followup_review_recommended: true
context:
  - '{project-root}/AGENTS.md'
  - '{project-root}/_bmad-output/initiative-obras-vinculadas/tickets/epic-estado-de-publicacion/tickets/story-estado-de-publicacion-en-la-ficha.md'
warnings: [oversized]
deferred: []
---

<intent-contract>

## Intent

**Traces:** E03-REQ-01 to E03-REQ-08; INV-1, INV-2, INV-5. The story file holds the full wording.

**Problem:** The manga page shows the status the extension reports, which is often missing or old, though AniList and MyAnimeList know whether the original work is running, on hiatus, finished or cancelled.

**Approach:** Save each work's publication status with the lists Minfus already downloads, request those lists again on every library update, and show the trackers' status in place of the extension's on the manga page.

## Boundaries & Constraints

**Always:**
- Statuses: ongoing, on hiatus, finished, cancelled, upcoming. An unknown or missing one counts as no status and never fails the list.
- A library work finds its status by tracker id, never by title: from its own track on each tracker, or, for a tracker it has no track on, from the list work joined with it (E01-REQ-18). A track whose work isn't on that list gives nothing.
- A list counts even where the work is paused, and novels count for library works.
- A linked page shows its work's status. An unsaved page with a firm match of your lists shows that work's, unless `isAnotherWork` says the page is another one.
- A tracker's saved list survives any failure of that tracker or the other, also when the library updates without the app having been opened.
- New strings go in both `strings_minfus.xml` (base and es), with the wording in the matrix.

**Never:**
- Request anything while browsing or opening a manga page, or write to either list.
- Change the stored `Manga.status`, what a library update skips, filters, statistics, backups, the database schema or `gradle/`.
- Change which works browsing marks. The status dot on covers (story 3.2) is out.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Agree | Both say hiatus, extension says ongoing | "En hiatus" once (en: "On hiatus"), Mihon's hiatus icon | N/A |
| Each status | Every AniList and MyAnimeList value | En curso, En hiatus, Terminada, Cancelada, Próximamente (en: Ongoing, On hiatus, Finished, Cancelled, Upcoming) | Unknown, null or absent: no status, rest of the list saved |
| Disagree | AniList hiatus, MyAnimeList ongoing | "AniList: En hiatus · MyAnimeList: En curso", neutral info icon, never cut off | N/A |
| Not joined | Library work tracked on both, lists don't join them, statuses differ | Both named | N/A |
| One tracker | Only one gives a status | That status, no tracker name | N/A |
| None | Tracked but off the list; no tracks, even with its title on a list | Extension's status | N/A |
| Linked page | Page linked to a library work | Same as the work | N/A |
| Firm unsaved | Firm list match; also when paused on one list and active on the other | Both lists count | N/A |
| Another work | Firm list match, page reports another id, or other authors and titles | Extension's status | N/A |
| Unsure or refused | Doubtful match; refused page with no other firm match | Extension's status | Refused but firm for another list work: that work's |
| Update | Status changes on the tracker, library updates | Open page changes without a restart, also when the update skips the work or every work | N/A |
| Update, app closed | Saved lists on disk, not loaded; AniList answers, MyAnimeList fails | File has AniList's new list and MyAnimeList's old one | Logged; chapters still update |
| Partial or no session | Half a list, or logged out | Last saved list | Kept |
| Older file | `tracker_lists.json` saved without statuses | Marks still work, extension's status | N/A |

</intent-contract>

## Code Map

`{project-root}` is the checkout that holds this plan, a worktree on its own branch: edit and run Gradle only there, and leave the changes uncommitted.

Under `app/src/main/java/`; `T/` is `eu/kanade/tachiyomi/`, `M/` is `minfus/linked/`.

- `M/TrackerLists.kt` -- `ListedWork` (serialized), `FollowedWork`, `joinLists` (drops novels), `matcherOf`, `isAnotherWork`.
- `M/TrackerListStore.kt` -- only `start()`, called from `MainActivity`, reads the file. `save` rewrites the whole file from `lists.value`, so refreshing before reading it erases the other tracker's list.
- `M/TitleMatcher.kt` -- `entry(page)` gives a library work with its `remoteIds` by tracker; `followedWorks` holds only unsaved works to mark.
- `M/WorkLinks.kt` -- `linkedWorkOf`, `recognize`, `pageLinkState`.
- `M/LinkedWorkSection.kt` -- `rememberPageLinkState`, the pattern for reading Minfus state from the manga page.
- `app/src/main/graphql/mihon/graphql/anilist/AniListGetMangaList.graphql` -- media lacks `status`. `T/data/track/anilist/AnilistUtils.kt` `Entry.toListedWork` maps it. `MediaStatus` has FINISHED, RELEASING, NOT_YET_RELEASED, CANCELLED, HIATUS.
- `T/data/track/myanimelist/MyAnimeListApi.kt` -- `USER_LIST_FIELDS`, `MALUserListEntry.toListedWork`; `dto/MALUserList.kt` `MALUserListManga`. Expected values: finished, currently_publishing, not_yet_published, on_hiatus, discontinued.
- `T/data/library/LibraryUpdateWorker.kt` -- `doWork` runs for every update, manual or automatic, even with an empty queue.
- `eu/kanade/presentation/manga/components/MangaInfoHeader.kt` -- `MangaContentInfo` draws the status row, shared by phone and tablet through `MangaInfoBox`; `presentation/manga/MangaScreen.kt` calls it twice; `T/ui/manga/MangaScreen.kt` supplies state.
- `app/src/test/java/minfus/linked/` -- `ListedWorks.kt` builders, `TrackerListStoreTest`, `TrackerListRequestsTest`, `TrackerListsTest`.

## Tasks & Acceptance

**Execution:**
- [x] `M/TrackerLists.kt` -- add the status, optional so older files still load -- one shared vocabulary.
- [x] AniList query and mapper, MyAnimeList fields, dto and mapper -- fill it, tolerating unknown values.
- [x] `M/PublicationStatus.kt` (new) -- pure functions: status by tracker for a page, and whether they agree -- testable without I/O.
- [x] `M/TrackerListStore.kt` -- expose what the lookup needs, and a suspending refresh that first loads the file, never throws for a tracker's failure, and doesn't save a list whose session is no longer the current one.
- [x] `LibraryUpdateWorker.kt` -- refresh alongside the update without delaying or failing the chapters.
- [x] Manga page: `MangaInfoHeader.kt`, both `MangaScreen.kt` -- show it live on phone and tablet. When trackers disagree the text wraps on its own line above the source name.
- [x] `strings_minfus.xml` (base, es), `CHANGELOG.md`, `README.md` -- plain words; the README line on when lists are requested changes.
- [x] `app/src/test/java/minfus/linked/` -- a test for every matrix row that isn't only drawing, including that no request writes.

**Acceptance Criteria:**
- Given a work both trackers give a status for, when its manga page opens offline, then the saved status shows and no request is made.
- Given a work the trackers say nothing about, when its page opens, then the status row looks exactly as before.
- Given a large font on a narrow phone, when trackers disagree, then both statuses can be read whole.

## Implementation Notes

- `joinLists` still leaves novels out for browsing; `joinSameWorks` does the same with them, for the status lookup.
- `TrackerListStore` loads its file once, under the mutex that guards saves, and drops a list whose session changed since it was requested.
- The library update waits for the lists up to 1 minute, since no other update can start until it ends. A list that arrived by then stays saved.
- "Finished" uses the icon of Mihon's "Publishing finished", not the double check of "Completed".
- A firm match with a library work shows the extension's status until the page links itself, right after opening.
- Not checked yet: no list came from a real account, so MyAnimeList's `on_hiatus` and `discontinued` are still unconfirmed. If they're wrong, those works show the other tracker's status or the extension's.

## Plan Change Log

## Review Triage Log

### 2026-12-23 — Review pass
- verdicts: 4 findings — high 0, medium 2, low 2, false 0, maybe-false 0
- findings:
  - `[medium]` `[patch]` The library update doesn't end until both lists arrive — real: `refresh` is a child of `doWork`, each call can take 2 minutes, and `startNow` refuses another update meanwhile. The refresh is now cut off after 1 minute.
  - `[low]` `[patch]` `if (session != null)` split over three lines in `TrackerListStore.start()` — real, hard to read. Now `session?.let`.
  - `[medium]` `[patch]` No test that chapters still update when a tracker doesn't answer, nor with a library whose works are all skipped — real, the only worker test had an empty library. Both added; the first fails without the timeout.
  - `[low]` `[patch]` The strict mocks don't prove that nothing is written — real: `refreshList` catches what they throw. The write methods are now checked one by one, and the test fails with a write added on purpose.

## Design Notes

The lookup reads the raw lists as well as the joined works: `joinLists` leaves out novels, and a library work tracked on both sites may be two separate `FollowedWork`s. When several list works on one tracker claim the same library work without its own track there, and their statuses differ, that tracker gives none.

Building the lookup goes over whole lists, so do it once per list change, not on each recomposition.

## Verification

**Commands:**
- `./gradlew :app:testDebugUnitTest --tests 'minfus.linked.*'` -- expected: all pass.
- `./gradlew check` -- expected: BUILD SUCCESSFUL, no new compiler or lint warnings, no `.sq` or `.sqm` change.

**Manual checks:**
- On an emulator or phone: agreeing, disagreeing and missing statuses on the manga page, with a large font on a narrow screen and in landscape. With real sessions: a work on hiatus and one cancelled on MyAnimeList, since its values weren't confirmed in its documentation.

## Auto Run Result

Status: built

**Change:** the manga page shows the publication status AniList and MyAnimeList give a work in place of the extension's, names both when they differ, and refreshes it with every library update.

**Files:**
- `minfus/linked/PublicationStatus.kt`, `TrackerStatusText.kt` (new) -- which status a page shows, and its text and icon.
- `minfus/linked/TrackerLists.kt`, `TrackerListStore.kt` -- the status saved with each list, and a refresh that works with the app closed.
- AniList query and mapper; MyAnimeList api and dto -- read the status.
- `LibraryUpdateWorker.kt` -- requests the lists alongside the chapters, for 1 minute at most.
- `MangaInfoHeader.kt`, both `MangaScreen.kt` -- draw it on phone and tablet.
- Strings in both languages, `CHANGELOG.md`, `README.md`, and tests under `app/src/test/java/minfus/linked/`.

**Review:** 4 findings, all patched (2 medium, 2 low). None deferred or rejected.

**Follow-up review:** recommended, as two medium findings were patched. The unverified risk is the 1 minute cut: no real, long list has been refreshed under it.

**Verification:**
- `./gradlew check` -- BUILD SUCCESSFUL after the patches, with no compiler warnings, no lint entries in the new files and no `.sq`, `.sqm` or `gradle/` change.
- Emulator, before the patches, which didn't touch the screen, with lists written by hand: agreeing, disagreeing, single and missing statuses, offline, with a large font on a narrow screen, in landscape and in the tablet layout. A library update with failing trackers left the saved lists as they were.

**Residual risks:**
- Real accounts: MyAnimeList's values for hiatus and cancelled.
- Seen only in unit tests: the status changing on an open page, and linked, unsaved and refused pages.
- Not seen on screen: the English text.
