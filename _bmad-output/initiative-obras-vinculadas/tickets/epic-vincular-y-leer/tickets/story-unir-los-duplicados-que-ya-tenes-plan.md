---
title: 'Merge works saved more than once'
type: feature
ticket: '4'
created: '2026-12-22'
status: built
baseline_revision: '56e8edac6f936816d401ef424d81affc3e8b7ad8'
route: full
route_source: auto
risk: high
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - '{project-root}/AGENTS.md'
  - '{project-root}/_bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-unir-los-duplicados-que-ya-tenes.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Works saved from two pages before Minfus stay as separate library entries, each with its own progress, categories and notes.

**Approach:** A notice at the top of the library opens a "Duplicate works" screen. Each group shows its entries with cover, extension and highest chapter; you pick the one that stays, confirm, and the others become its linked pages. An undo snackbar restores everything.

## Boundaries & Constraints

**Always:** the ticket's Requirements and Boundaries hold. Save the links and wait for the result before touching the library; remove entries from the library last. A merge is done on confirming and outlives the screen. AniList and MyAnimeList tracks move to the kept entry and leave the others; any other tracker's track stays on its own page. Trackers are changed only on the phone.

**Never:** merge without confirmation; send requests; delete covers, downloads or history; add tables or migrations; offer titles that are only similar; change Mihon's duplicate dialog or migration.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Same work | Same AniList or MyAnimeList id, or an equal normalized title, short ones included | One group | N/A |
| Conflict | Ids differ on a tracker, or either page was refused for the other | Never in one group, even through a third entry | N/A |
| Kept entry | Highest chapter wins; tie: saved first; no numbered chapters: last | Preselected, changeable | N/A |
| Merge | Linked pages and refusals of the entries that leave | Move to the kept entry; a page linked to it isn't refused for it | N/A |
| Data | Categories, notes, bookmarks, tracks | Union; notes joined, equal ones once; same-number bookmarks copied; furthest stored track chapter kept | N/A |
| Reaches progress | Kept entry's highest chapter ≥ your progress | Read up to it | N/A |
| Falls short | Kept entry at 12, progress 57 | Nothing marked; the confirmation says 12 and 57 | N/A |
| One left out | 3+ entries, one unchecked | The rest merge; it is refused for the kept entry | N/A |
| Not the same | Answered on a group | Every pair refused, for good | N/A |
| Undo | Snackbar action | Entries, links, refusals, chapters, tracks and date added as before; offered again | N/A |
| Failure | Links not written, or a later step fails | What changed is restored; every entry stays in the library | Snackbar says it couldn't merge |

</frozen-after-approval>

## Code Map

- `app/src/main/java/minfus/linked/TitleIndex.kt` `toEntries` -- fills `TitleEntry` from library works and their AniList/MyAnimeList tracks.
- `.../TitleMatcher.kt` -- `normalizeTitle` to compare; `TitleEntry` lacks tracker ids and the entries aren't exposed.
- `.../WorkLinks.kt` -- pure link model (`refuse`, `isRefused`, `pagesOf`); a linked page still saved counts as its own work, so a half-done merge is harmless.
- `.../LinkStore.kt` -- `change` is fire-and-forget and `write` swallows `IOException`: merging needs a suspend variant that returns success. `sourceName(sourceId)`.
- `.../LinkedProgress.kt` -- reuse `yourProgress` and `openingOutcome` (`Mark` / `PageBehind`). `FurthestPage.kt` `highestChapter` is private: make it internal.
- `MangaRepository`, `ChapterRepository`, `TrackRepository` (domain) -- interactors such as `SetMangaCategories` and `UpsertTrack` swallow errors, so the merge interactor uses the repositories; `updateAll` for manga returns false on failure. `TrackRepository.delete` is local only.
- `GetCategories.await(mangaId)` -- drop the system category (id 0).
- `Manga.removeCovers`, `awaitUpdateFavorite` -- don't use: one deletes the custom cover, the other resets the date added.
- `app/src/main/java/eu/kanade/tachiyomi/ui/library/LibraryTab.kt` `LibraryContent` call; `presentation/library/components/LibraryContent.kt` -- its top `Column` takes the notice as a slot above the tabs.
- `core/navigation/src/main/kotlin/mihon/core/navigation/AppRoutes.kt` (`UpcomingRoute`), `app/src/main/java/mihon/core/navigation/AppNavGraph.kt:87` -- route pattern; `mihon/feature/upcoming/` -- screen and view model pattern.
- `i18n/src/commonMain/moko-resources/{base,es}/strings_minfus.xml` -- `link_undo` exists.
- `app/src/test/java/minfus/linked/LinkedReadingTest.kt` -- mocking pattern.

## Tasks & Acceptance

**Execution:**
- [x] `.../linked/TitleMatcher.kt`, `TitleIndex.kt` -- add `remoteIds: Map<Long, Long>` by tracker to `TitleEntry`; expose `entries` -- detection input
- [x] `.../linked/DuplicateWorks.kt` -- new, pure: `duplicateGroups(entries, links)` joins by id first, then by title, never putting a conflicting pair together; `proposedWork(...)` -- E02-REQ-32, 33, 35, 43
- [x] `.../linked/WorkLinks.kt` -- `merge(kept, others)` and `restore(before, pages)` -- E02-REQ-38, 42
- [x] `.../linked/LinkStore.kt` -- suspend change returning whether it was written, leaving memory unchanged when it wasn't -- E02-REQ-47
- [x] `.../linked/MergeWorks.kt` -- new interactor: `merge` returns the snapshot `undo` needs, or null on failure after restoring -- E02-REQ-38 to 42, 45 to 47
- [x] `.../linked/DuplicateWorksViewModel.kt`, `DuplicateWorksScreen.kt` -- new: groups, choice, leave-out checkbox from three entries, confirmation, undo and failure snackbars -- E02-REQ-34 to 37, 42 to 45
- [x] `.../linked/DuplicateWorksNotice.kt`, `LibraryContent.kt`, `LibraryTab.kt` -- notice with the count, hidden while selecting or searching -- E02-REQ-31
- [x] `AppRoutes.kt`, `AppNavGraph.kt`, `AppGraph.kt` -- `DuplicateWorksRoute` and wiring
- [x] `strings_minfus.xml` (base, es), `CHANGELOG.md` -- texts and one plain entry
- [x] `app/src/test/java/minfus/linked/` -- `DuplicateWorksTest`, `MergeWorksTest`, more `WorkLinksTest`: every matrix row

**Acceptance Criteria:**
- Given a merge was confirmed, when the screen closes before it ends, then it still completes.
- Given a merged page, when an earlier chapter is reread on it, then no tracker goes down.
- Given two merges in a row, when undo is tapped, then only the last one is reverted.
- Given links not read yet, when the library opens, then no notice shows.

## Implementation Notes

- `duplicateGroups` takes the `TitleMatcher`, whose normalized titles it reuses, instead of the entries.
- "Not the same" asks for confirmation, as unlinking does, because the answer is for good.
- Merging also carries over the refusals where the entry that leaves was the page, so the kept entry isn't offered with a work you had told apart from it.
- `./gradlew check` passes after the review fixes; lint has 0 errors and 105 warnings, as on main; 132 `minfus.linked` tests pass.
- Emulator, with works added through the app: notice, list of three, leaving one out, cancelling, changing the kept entry, merging, undoing (also after rotating), "Not the same" and a merge surviving a restart.
- Not run on a device: progress, trackers, categories, notes, bookmarks and downloads with real data, the shortfall message, the failure notices, undoing during another merge, and counting against a backup.

## Plan Change Log

## Review Triage Log

| Finding | Verdict | Route | Evidence |
| --- | --- | --- | --- |
| "Not the same" and leaving out keep an existing link | medium | patch | `linkedWorkOf` wins over refusals, so the refused page would act as linked once it left the library |
| A group can be merged twice before it leaves the list | medium | patch | the buttons came back before the groups were recomputed; the second snapshot would record the merged state |
| Undo during another merge is dropped | medium | patch | `change` returned silently while busy |
| A failure after closing the screen isn't reported | medium | patch | the result died with the view model scope; E02-REQ-47 asks to tell |
| Rotating loses Undo | medium | patch | the snapshot lived only in the snackbar call |
| Queued offline tracker updates of a merged entry are dropped | low | reject | true, but only when merging before the connection returns; the progress stays marked and the next chapter read raises the tracker; the fix has to move queue entries between track rows and back |
| No shortfall message for a kept entry without numbered chapters | low | reject | the list already says it has none, and REQ-45 compares a highest chapter |
| "No duplicate works" shown before the library is read | low | reject | only for a moment after Android restores the app on this screen; the KDoc that promised otherwise is fixed |

## Design Notes

When an entry without ids matches two that conflict, it joins the one saved first; answering "not the same" then offers the other.

The merge runs in the app scope: links, then categories, notes, chapters and tracks, and the library removal in one last `updateAll`. The snapshot keeps the previous values of only the rows it changes, so undo touches nothing else.

## Verification

**Commands:**
- `./gradlew :app:testDebugUnitTest --tests 'minfus.linked.*'` -- expected: all pass
- `./gradlew spotlessApply check` -- expected: BUILD SUCCESSFUL, no new compiler or lint warnings

**Manual checks (if no CLI):**
- On a device: every phone row of the ticket's Verification table, after a backup, counting works, categories and downloads before and after.
