---
title: 'Mark library covers with a status dot'
type: feature
ticket: '2'
created: '2026-12-24'
status: built
baseline_revision: '7873832253a926b218cb4816ef555c2c68ac0f1f'
route: full
route_source: auto
risk: low
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
followup_review_recommended: false
context:
  - '{project-root}/AGENTS.md'
  - '{project-root}/_bmad-output/initiative-obras-vinculadas/tickets/epic-estado-de-publicacion/tickets/story-punto-de-estado-en-la-portada.md'
warnings: [oversized]
deferred: []
---

<intent-contract>

## Intent

**Traces:** E03-REQ-09 to E03-REQ-14; INV-2, INV-5. The story file holds the full wording.

**Problem:** To know which library works are finished and fully read, on hiatus or cancelled, you have to open each one.

**Approach:** Work out a cover status for each library work from the saved tracker lists and its tracks, and draw it as a small dot on its cover in the four library views.

## Boundaries & Constraints

**Always:**
- The publication status comes from `ListedStatuses.ofLibraryWork`, with the same rules as the manga page. Only an agreed status can give a dot.
- Finished needs, on AniList or on MyAnimeList, your chapter there at or past the total that same tracker gives, or the work being reread there. Never compare one tracker's chapter with the other's total. A total of 0 is unknown.
- On a tracker the work is tracked on, your chapter and rereading come from its own track in the database, which changes as you read. The list's are used only on a tracker it isn't tracked on, through the works joined with it; with several, all of them must be read.
- Only a tracker whose list has the work counts. The total is the list's, or the track's when the list has none.
- The dot is green for finished, amber for on hiatus and red for cancelled in both themes, with a thin ring that separates it from any cover. The screen reader says the status along with the title.
- A cover without a dot looks exactly as before, with no space kept for it.
- The library shows without waiting for the statuses.

**Never:**
- Request anything from a tracker or write to one.
- Show the dot outside the library: browse, global search, history and updates share the cover components.
- Change sorting, filters, statistics, the manga page, backups, the database schema or `gradle/`. No setting to hide the dot.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Hiatus | Both say hiatus, or only one gives a status; chapter 3; also paused on the list | On hiatus | N/A |
| Cancelled | Unread; read up to the total | Cancelled in both | N/A |
| Finished and read | Finished, 100 of 100; 101 of 100 | Finished | N/A |
| One tracker read | Finished on both; AniList 100/100, MyAnimeList 80/102 | Finished | N/A |
| Totals not mixed | Finished on both; AniList 100 with no total, MyAnimeList 80/100 | No dot | N/A |
| No total | Finished, total 0 on list and track | No dot | N/A |
| Unread | Finished, 80 of 100 | No dot | N/A |
| Rereading | Finished, rereading at 5 of 100, on AniList; on MyAnimeList | Finished | N/A |
| Joined | Tracked only on MyAnimeList at 80/100; the AniList work joined with it is at 100/100 | Finished | N/A |
| Differing | Hiatus and ongoing; finished and read, and ongoing | No dot | N/A |
| Other statuses | Ongoing and read to the last chapter; upcoming | No dot | N/A |
| No data | Off your lists, or no tracks, whatever the extension says | No dot | N/A |
| Reading on | The track goes from 99 to 100 of 100, lists unchanged | The dot appears without a restart | N/A |
| New list | A refreshed list changes hiatus to ongoing | The dot goes away | N/A |

</intent-contract>

## Code Map

`{project-root}` is the checkout that holds this plan, a worktree on its own branch: edit and run Gradle only there, and leave the changes uncommitted.

Under `app/src/main/java/`; `M/` is `minfus/linked/`, `L/` is `eu/kanade/presentation/library/components/`.

- `M/PublicationStatus.kt` -- `ListedStatuses` (list works by id, joined works), `TrackerStatus.Agreed`/`Differing`. Its private `statusOn` shows how own and joined works are found; share that lookup rather than copying it.
- `M/TrackerListStore.kt` -- `listedStatuses: StateFlow<ListedStatuses>`, kept up to date by the app; empty until the file is read.
- `M/TrackerLists.kt` -- `ListedWork.track` holds chapter, total and status; `isPaused` is the pattern for a status that differs per tracker.
- `eu/kanade/tachiyomi/data/track/{anilist/Anilist,myanimelist/MyAnimeList}.kt` -- `ID` and `REREADING` constants.
- `domain/.../track/interactor/GetTracksPerManga.kt` -- `subscribe()`: tracks by manga id, emits on every track change.
- `eu/kanade/tachiyomi/ui/library/LibraryViewModel.kt` -- `getFavoritesFlow()` builds each `LibraryItem`; `linkedChapters.chaptersAhead()` there is the pattern to follow, with `onStart` and `distinctUntilChanged`. Leave its `tracks` flow alone.
- `eu/kanade/tachiyomi/ui/library/LibraryItem.kt` -- gets the status.
- `L/CommonMangaItem.kt` -- `MangaCompactGridItem` (null title is the cover-only view), `CoverTextOverlay`, `MangaComfortableGridItem`, `MangaGridCover`, `MangaListItem`. Browse uses them too, so the dot is an optional slot that defaults to none.
- `L/LibraryCompactGrid.kt`, `LibraryComfortableGrid.kt`, `LibraryList.kt` -- the only callers that pass it.
- `M/RecognizedWorkBadge.kt` -- pattern for a mark with a `contentDescription`.
- `i18n/src/commonMain/moko-resources/{base,es}/strings_minfus.xml` -- has `publication_status_on_hiatus` and `publication_status_cancelled` to reuse. `publication_status_finished` is "Terminada" in Spanish; the dot says "Finalizada", so it needs its own string.
- `app/src/test/java/minfus/linked/` -- `ListedWorks.kt` builders (total fixed at 0), `PublicationStatusTest`, `TrackerListStoreTest`.

## Tasks & Acceptance

**Execution:**
- [x] `M/PublicationStatus.kt` and `M/CoverStatus.kt` (new) -- a pure function from a work's tracks and the listed statuses to finished, on hiatus, cancelled or none, and an injectable class giving a flow of statuses by manga id -- testable without a view model.
- [x] `LibraryItem.kt`, `LibraryViewModel.kt` -- carry the status, worked out off the main thread and never while scrolling.
- [x] `M/CoverStatusDot.kt` (new) -- the dot, its colours, ring and description.
- [x] `L/CommonMangaItem.kt` and the three library views -- bottom left on the cover in the comfortable grid, cover-only grid and list; beside the title in the compact grid.
- [x] `strings_minfus.xml` (base, es), `CHANGELOG.md`, `README.md` -- plain words, next to the entries on publication status.
- [x] `app/src/test/java/minfus/linked/CoverStatusTest.kt` (new), `ListedWorks.kt` -- every matrix row, the last two through the flow.

**Acceptance Criteria:**
- Given a work with a dot, when it shows in each of the four views with "continue reading" on and off, then the dot is in its place and covers neither the title nor the button.
- Given the compact grid with a two-line title, a large font and the most columns, when it shows, then dot, title and button can all be seen.
- Given a white, a black and a same-coloured cover in light and dark themes, also selected, when a dot shows, then it can be told apart.
- Given a work with a dot, when the screen reader focuses it, then it says both its title and its status.
- Given the phone is offline, when the library opens, then the dots of the last saved lists show.

## Implementation Notes

- Only trackers whose list has the work count as read, as with the status itself.
- The ring is black: white disappears on white covers and is weak next to amber.
- Compact grid: beside the title the dot squeezed the button and pushed the title out on narrow covers. When fewer than 24sp would be left for the title, the dot goes above it, on the right, and the title takes one line. On a 360dp phone that is from about 4 columns with "continue reading" on. The two criteria, beside the title and not covering it, can't both hold there.

## Plan Change Log

### 2026-12-24 — Changes the owner asked for after the build
- In the compact grid the dot always goes above the title, on the left. This replaces the narrow cover layout in Implementation Notes and settles the three review findings about it; titles keep their two lines. On a 360dp phone it can meet the unread badge from about 6 columns; the owner uses 3.
- An unknown MyAnimeList publication status is logged instead of dropped silently. `on_hiatus` and `discontinued` are confirmed by API responses quoted in a client's documentation (https://mal-api-client-upgraded.readthedocs.io/en/latest/Inconsistencies.html), not yet with a real account.

## Review Triage Log

### 2026-12-24 — Review pass
- verdicts: 3 findings — high 0, medium 1, low 2, false 0, maybe-false 0
- findings:
  - `[medium]` `[patch]` On narrow covers the language or local badge can be drawn over the dot — real from 6 columns on a 360dp phone, by the sizes in the code. The title above which the dot goes now takes one line and no top padding, so the dot sits lower. It can still overlap from about 7 columns with the button on.
  - `[low]` `[patch]` At 10 columns dot, title and button can't all be seen — real, but without a dot the title already has about 7dp of width there. The same fix gives the title back its height with the button off; with it on, the button still loses some.
  - `[low]` `[reject]` The dot isn't always beside the title in the compact grid — real and deliberate: beside it, it would cover or squeeze the title or the button, which the criteria also forbid. Now recorded in Implementation Notes, for the owner to judge on the phone.

## Design Notes

`TitleIndex` already keeps every track subscribed, so a second subscription adds no new kind of load; the existing comment on `tracks` in the view model is about filters and sorting.

Lists refresh only with the library, on start and on login, so taking your chapter from them would leave a work you just finished without its dot.

## Verification

**Commands:**
- `./gradlew :app:testDebugUnitTest --tests 'minfus.linked.*'` -- expected: all pass.
- `./gradlew check` -- expected: BUILD SUCCESSFUL, no new compiler or lint warnings, no `.sq` or `.sqm` change.

**Manual checks:**
- On an emulator, the acceptance criteria above.

## Auto Run Result

Status: built

**Change:** library covers carry a green, amber or red dot for finished and fully read, on hiatus and cancelled works, from the saved tracker lists and your chapter on each tracker.

**Files:**
- `minfus/linked/CoverStatus.kt`, `CoverStatusDot.kt` (new) -- the rules, their flow by manga id, and the dot.
- `minfus/linked/PublicationStatus.kt`, `TrackerLists.kt` -- the lookup shared with the manga page, and rereading.
- `LibraryItem.kt`, `LibraryViewModel.kt` -- carry the status without delaying the library.
- `CommonMangaItem.kt`, `LibraryCompactGrid.kt`, `LibraryComfortableGrid.kt`, `LibraryList.kt` -- place it in the four views.
- Strings in both languages, `CHANGELOG.md`, `README.md`, `CoverStatusTest.kt` (new) and `ListedWorks.kt`.

**Review:** 3 findings: 2 patched (1 medium, 1 low), 1 low rejected as deliberate. None deferred.

**Follow-up review:** not recommended; one medium finding was patched.

**Verification:**
- `./gradlew check` -- BUILD SUCCESSFUL on the final code, with no compiler warnings, no lint entries for the changed files and no `.sq`, `.sqm` or `gradle/` change. `CoverStatusTest`: 14 tests, all passed.
- Emulator, on a build before the narrow cover layout, offline and with made-up lists: the saved dots load; the three colours stand out on white, black and same-coloured covers; the four views place the dot; title and status are both in the accessibility tree.

**Residual risks:**
- Never seen on a device: the dot above the title in the compact grid. Installing the final build on the emulator was denied.
- Not checked on a device: selected covers, spoken TalkBack, large fonts, the list, comfortable and cover-only views in dark theme or without the button, a dot changing live, and scrolling with hundreds of works.
- From about 6 columns, the corner dot overlaps the button in the comfortable and cover-only grids.
- MyAnimeList's hiatus and cancelled works haven't been seen with a real account.
