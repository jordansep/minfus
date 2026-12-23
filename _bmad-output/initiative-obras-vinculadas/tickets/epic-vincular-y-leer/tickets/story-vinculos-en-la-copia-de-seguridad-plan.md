---
title: 'Work links in backups'
type: feature
ticket: '5'
created: '2026-12-22'
status: built
baseline_revision: 'fccc8634cf1325fe354bf5ee6dc5a403f09a7aa0'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - '{project-root}/AGENTS.md'
  - '{project-root}/_bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-vinculos-en-la-copia-de-seguridad.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Links between works and their pages live in a file backups don't include, so a new phone or a reinstall loses them.

**Approach:** Backups that include the library also carry the linked and refused pages, in a field of the same file that Mihon skips. Restoring the library adds them to the phone's links; where they disagree, the phone wins.

## Boundaries & Constraints

**Always:** the ticket's Requirements and Boundaries hold. Links go with the library option, both ways. Add them after the entries are restored, against the library as it then is. A failure to save them never stops the rest of the restore.

**Never:** a new option or screen; tables or migrations; requests; adding linked pages to the library; changing existing backup fields or how they restore; changing the duplicates notice.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Create | Library included, app never opened in this process | All linked and refused pages, and the name of each linked page's extension | N/A |
| Create without library | Library option off | No links | N/A |
| New phone | No links on it | The backup's links and refusals, including those whose work isn't in the library, which wait for it | N/A |
| Add | Phone links page A, backup links page B | Both; restoring twice repeats nothing | N/A |
| Two works | Phone links P to X, backup to Y | X; Y only if X isn't in the library and Y is | N/A |
| Refused on the phone | Phone refused P for X, in either direction; backup links them | Stays refused, not linked | N/A |
| Linked on the phone | Phone links P to X; backup refused them, in either direction | Stays linked, refusal not added | N/A |
| Unrelated refusal | Phone refused P for X, backup links P to Y | Linked to Y, refused for X | N/A |
| Chains | A to B with B to C, or A to B with B to A | Every library work shows as a work; no page leads to a work that isn't there | N/A |
| No links in the file | Mihon's or an older Minfus backup | Restored as before, phone's links untouched | N/A |
| Library not restored | Library option off | Phone's links untouched | N/A |
| Write fails | The links file can't be written | Library restored, previous links kept | Counted and named in the restore errors |

</frozen-after-approval>

## Code Map

All under `app/src/main/java/` unless noted; `backup/` is `eu/kanade/tachiyomi/data/backup/`.

- `backup/models/Backup.kt` -- top-level fields, up to number 106. `BackupStream.kt` sets aside any unknown field and ProtoBuf skips it: nothing to change there.
- `backup/create/BackupCreator.kt` -- `sourceIds` only holds the written entries' sources; `sourcesBackupCreator(sourceIds)` writes their names.
- `backup/restore/BackupRestorer.kt` -- `restoreManga` returns its `Job`; `errors` feeds the log and the final count; `restoreSourceNames` already creates stubs from `backupSources`.
- `minfus/linked/LinkStore.kt` -- `awaitLinks()` reads the file when nothing has yet; `links.value` may be null in a worker, so don't use it. `changeOnceWritten` returns whether the change reached the file and leaves memory unchanged if not.
- `minfus/linked/WorkLinks.kt` -- pure model. Refusals are stored in one direction and `isRefused` checks only that one. `linkedWorkOf` follows one hop and requires the work in the library, so chains are safe to read.
- `minfus/linked/TitleIndex.kt` -- rebuilt asynchronously: don't use its matcher as the restored library; use `GetFavorites`.
- `app/src/test/java/minfus/linked/{WorkLinksTest,MergeWorksTest}.kt`, `eu/kanade/tachiyomi/data/backup/BackupStreamTest.kt` -- test patterns.

## Tasks & Acceptance

**Execution:**
- [x] `backup/models/BackupWorkLinks.kt` -- new: serializable linked and refused pages, converting to and from `WorkLinks` -- the file format, independent of `links.json`
- [x] `backup/models/Backup.kt` -- one optional field with a number far from Mihon's, with a comment saying why -- E02-REQ-52
- [x] `backup/create/creators/WorkLinksBackupCreator.kt`, `BackupCreator.kt` -- write the links when the library is included, and add the linked pages' sources to `sourceIds` -- E02-REQ-48, 49
- [x] `minfus/linked/WorkLinks.kt` -- pure function adding a backup's links given the works in the library -- E02-REQ-50, 51
- [x] `backup/restore/restorers/WorkLinksRestorer.kt`, `BackupRestorer.kt` -- after the entries, with the library option and only if the backup has links; a failed write goes to `errors` -- E02-REQ-49, 53, 54
- [x] `i18n/src/commonMain/moko-resources/{base,es}/strings_minfus.xml` -- the error text
- [x] `CHANGELOG.md` -- one plain entry
- [x] `app/src/test/java/` -- every matrix row: `WorkLinksTest`, the creator, `BackupRestorer` with mocks, and a stream test that decodes a backup with links using a copy of `Backup` without the field

**Acceptance Criteria:**
- Given an entry fails to restore, when the restore ends, then the links of every other work are there and that one's waits.
- Given links restored, when the app is still open, then your works show them without a restart.

## Implementation Notes

- The field is `backupWorkLinks`, number 26000, and is left out when there are no links.
- When the backup's link replaces one to a work that left the library, the backup's refusal for that old work is added too: nothing on the phone contradicts it any more.
- Not run on a device: installing on the emulator was refused, so backing up, reinstalling, restoring, seeing the links without a restart and opening the backup in Mihon are still to check. In the tests the links file is mocked, so its real write isn't exercised.

## Plan Change Log

## Review Triage Log

| Finding | Verdict | Route | Evidence |
| --- | --- | --- | --- |
| No unit test that works answered "Not the same" aren't offered after a restore | medium | patch | the ticket's Verification table asks for it; the behaviour was right, and `DuplicateWorksTest` now covers it through the backup format |

## Design Notes

Whether a linked page's last update failed isn't carried: the next library update finds out again.

The restore screen, in Mihon too, will also list a linked page's missing extension, since its name travels in the same list.

## Verification

**Commands:**
- `./gradlew :app:testDebugUnitTest --tests 'minfus.linked.*' --tests 'eu.kanade.tachiyomi.data.backup.*'` -- expected: all pass
- `./gradlew spotlessApply check` -- expected: BUILD SUCCESSFUL, no new compiler or lint warnings

**Manual checks (if no CLI):**
- On an emulator: link a page, back up, clear the app by reinstalling it, restore; same links and same number of works. Then restore over changed links.
- On the owner's phone: every phone row of the ticket's Verification table, including restoring a Minfus backup in Mihon.
