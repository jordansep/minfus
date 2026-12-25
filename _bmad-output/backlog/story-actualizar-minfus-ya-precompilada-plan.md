---
title: 'Install Minfus updates precompiled'
type: feature
ticket: 1
created: '2026-12-24'
status: built
baseline_revision: '6ab3763bc6ba2a5fb5a3717a27f15a531dd5cdfb'
route: full
route_source: auto
risk: high
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** story criteria R1–R8

**Problem:** Every in-app update leaves Minfus uncompiled, so it opens slower (1038 ms against 725 ms on the moto g72) until Android compiles it by itself.

**Approach:** Each release also publishes the `.dm` the build already makes. The updater downloads it with the APK and installs both in one `PackageInstaller` session, falling back to the APK alone.

**Decisions (owner, 2026-12-24):**
- The `.dm` is for Android 12 and later only.
- Minfus asks to install without a second confirmation; if Android still wants one, it is shown.
- When Play Protect stops the install, the screen says it failed. Minfus doesn't retry by itself, and "Install" stays available. This narrows R5.
- Notification permission isn't requested when updating.

## Boundaries & Constraints

**Always:**
- Installed versions keep getting their APK: every published `.dm` has `-foss` in its name.
- An update is only installed from a complete file of the offered version.
- New strings go in `strings_minfus.xml`, in `base/` and `es/`.

**Never:**
- Change when an update is offered, prereleases, skipping, "Open on GitHub", extension installs, signing, `applicationId` or `versionCode`.
- Add Minfus's own classes to the profile, support `.dm` on Android 9–11, or update without being asked.
- Touch `gradle/` or Mihon's `release.yml`.

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| R2 | Old version checks | Assets with the `.dm`, both orders, 4 ABIs | arm64 gets the arm64 APK, the others the universal one | No error expected |
| R3 | Update with profile | Android 12+, `.dm` published | Both installed; `speed-profile`, `install-dm` | No error expected |
| R4 | No profile | No `.dm`, its download fails, or Android < 12 | APK alone | Logged, not shown |
| R5 | Pair rejected | Any failure but a cancel or Play Protect | One retry with the APK alone | Fails again → R6 |
| R5 | Play Protect stops it | `STATUS_FAILURE_ABORTED`, message starts with `INSTALL_FAILED_VERIFICATION_FAILURE` | Failure shown, "Install" available | No retry |
| R6 | Cancelled | `STATUS_FAILURE_ABORTED`, any other message | "Install" available, no error | No download |
| R6 | Confirmation left unanswered | Back to the screen | "Install" works again | Old session abandoned |
| R6 | Killed midway | Partial file, or one of another version | Can start again | Never installed |
| R7 | Updated by itself | Replaced, installer is Minfus | Notification opens the app | No permission → nothing shown |
| R8 | Can't install apps | Permission off | Android's own screen asks for it | Declined → "Install" available |

</frozen-after-approval>

## Code Map

- `.github/workflows/minfus-release.yml` -- "Rename APKs" and "Publish prerelease" steps.
- `app/build/outputs/apk/release/output-metadata.json` -- AGP lists `.dm` files under `baselineProfiles`; the entry with `minApi` 31 points to `baselineProfiles/0/`. All its `.dm` files are byte-identical, since every split has the same dex files, so one serves every APK.
- `data/.../release/ReleaseServiceImpl.kt` -- `getDownloadLink` keys assets by ABI in the name, last one wins, and ignores the extension. `BUILD_TYPES` looks for `foss` first.
- `data/.../release/ReleaseServiceImplTest.kt` -- reuse its fake client. `Build.SUPPORTED_ABIS` is null in unit tests.
- `domain/.../release/model/Release.kt`, `core/navigation/.../AppRoutes.kt` (`NewUpdateRoute`), `app/.../AppNavGraph.kt`, `MainActivity.kt`, `AboutScreen.kt` -- carry `downloadLink` to the screen.
- `app/.../ui/more/NewUpdateScreenModel.kt`, `ui/more/NewUpdateScreen.kt`, `presentation/more/NewUpdateScreen.kt` -- download, stages and button.
- `app/.../extension/installer/PackageInstallerInstaller.kt` -- model for the session, the status receiver and `IntentSanitizer`. Don't change it.
- `app/.../data/notification/Notifications.kt` -- `GROUP_APK_UPDATES`. `app_apk_update_channel` is deprecated: use a new id.
- `app/.../util/system/NotificationExtensions.kt` -- `notify` already does nothing without the permission.

## Tasks & Acceptance

**Execution:**
- [x] `data/.../ReleaseServiceImpl.kt`, `Release.kt` -- choose among `.apk` assets only; add `profileLink: String?`, the `.dm` asset -- take the ABI as a parameter so every ABI can be tested.
- [x] `ReleaseServiceImplTest.kt` -- the new choice, plus r8442's rule copied into the test, over the exact published names, in both orders, for the 4 ABIs -- R2.
- [x] `AppRoutes.kt`, `AppNavGraph.kt`, `MainActivity.kt`, `AboutScreen.kt`, `ui/more/NewUpdateScreen.kt` -- pass `profileLink` and the version.
- [x] `app/.../data/updater/AppUpdateInstaller.kt` (new) -- write `base.apk` and `base.dm` to a session, launch the confirmation, map the status to an outcome in a pure function, retry once without the profile, and abandon only earlier sessions for Minfus's own package.
- [x] `NewUpdateScreenModel.kt` -- name files by version, download to a temporary file and rename it, delete other versions' files, fetch the `.dm` on Android 12+ without moving the progress; add `Installing` and `InstallFailed` stages.
- [x] `presentation/more/NewUpdateScreen.kt` -- show both stages.
- [x] `app/.../data/updater/AppUpdatedReceiver.kt` (new), `AndroidManifest.xml`, `Notifications.kt` -- on `MY_PACKAGE_REPLACED`, notify only when Minfus installed the update.
- [x] `strings_minfus.xml` in `base/` and `es/`, `CHANGELOG.md` -- new strings and a plain-words entry.
- [x] Unit tests for the status mapping, the single retry and the file handling -- matrix R4–R6.
- [x] `.github/workflows/minfus-release.yml` -- publish the API 31+ `.dm` as `minfus-foss-<tag>.dm`; fail when it is missing or empty; keep the release a draft until every file is up -- R1. Read the pinned action's source first: if it doesn't already do this, use `gh release`.

**Acceptance Criteria:**
- R1: WHEN a release is published, it shall hold both APKs and a non-empty `.dm` in the Android 12 format.
- R1: IF any file is missing or fails to upload, THEN the workflow shall fail and no incomplete release shall be visible.
- R3: WHILE downloading, the progress shall go from 0 to 100 once.
- R3: WHEN the owner updates from one release with this change to the next, `dumpsys package dexopt` shall show `speed-profile` and `install-dm` before the first launch, and the median of 7 cold starts shall be 800 ms or less.

## Implementation Notes

- The download lives in its own class, `app/.../data/updater/AppUpdateDownloader.kt`, so its file handling could be unit tested.
- The pinned `softprops` action creates prereleases already visible, so the workflow uses `gh release create`, which uploads to a draft first.
- `NewUpdateScreenModelTest.kt` covers the unanswered confirmation. R3's pair, R7 and R8 have no unit test: they need a phone.

- 2026-12-24, before any code: a throwaway app updated itself on the moto g72 (Android 13) with an APK and `.dm` in one session. It took about 3 seconds, asked nothing, and ended in `speed-profile`, `install-dm`. This answers the story's first open question; the identical `.dm` files answer the second.
- Play Protect stopped the corrupt and mismatched `.dm` attempts first, so how Android answers those is still unknown.
- The first attempt showed Play Protect reporting status 3, the same as a cancel, with `INSTALL_FAILED_VERIFICATION_FAILURE: Install not allowed`.

- Work in the worktree `.claude/worktrees/story-actualizar-precompilada`, branch `claude/story-actualizar-precompilada`, not pushed. `origin/main` is merged up to PR #32.
- **Phone check, 2026-12-25, moto g72 (Android 13):** all 8 cases of `build/probe-minfus/test.py` end as the matrix asks.
  - Good, mismatched, cancelled, unanswered, no install permission and no notification permission: `speed-profile`, `install-dm`. The mismatched `.dm` is accepted.
  - Corrupt `.dm`: status 4, `INSTALL_FAILED_BAD_DEX_METADATA`, then the APK alone. Unavailable `.dm`: the APK alone, no error shown.
  - The unanswered confirmation failed at first: Android brought back the old confirmation and accepting it did nothing. `FLAG_ACTIVITY_CLEAR_TASK` fixes it. Cases 1-5 ran before that fix, 6-8 after it.
  - Opened with the notification's intent and no server, the updated app starts in the library. The offer seen before came from the test server, whose versions are always newer.
  - Play Protect asked to scan some of the copies, and held those installs for over a minute.
- **Left to do:** ask the owner before pushing. The test app is already uninstalled. The checks after merging are below.
- The throwaway app is in `build/probe/` (ignored by git): `build.py` builds it, `test.py` runs the corrupt and mismatched cases. The harness denies `adb install` and some `adb` reads in a background session, so the owner runs those.
- Another session, "optimizar minfus con mary", also measures on the moto g72. Agree on turns before using it. The owner wants the installed Minfus left as it is.
- That session reports the Minfus now on the phone is the CI build of PR #21 (`dist=ci`), which has no updater. The check from r8442 after merging needs the r8442 release installed first, with the owner's yes.

## Plan Change Log

## Review Triage Log

| Finding | Verdict | Evidence | Route |
|---------|---------|----------|-------|
| `NewUpdateRoute.profileLink` has no default, so a back stack saved by an older version can't be restored | medium | The back stack is persisted, and a nullable property without a default is still required when decoding | patch: `= null` |
| "Install" keeps failing if the downloaded file is deleted while the screen is open | low | True, but it takes clearing the cache with that screen open, and reopening the screen fixes it. The fix would add a guard | rejected |
| The notification may reopen the app on the update screen of the version just installed | maybe-false | Depends on Android keeping the task's saved state after a self-update. The phone check settles it. Medium if true | defer |
| A verification timeout is shown as a cancel, since it may also arrive as `STATUS_FAILURE_ABORTED` | maybe-false | The Android source couldn't be read from this session, so it's unknown whether a timeout ever arrives with a message other than `INSTALL_FAILED_VERIFICATION_FAILURE`. Low if true: "Install" stays available, only the error is missing. `VerifyingSession` and `installStatusToPublicStatus` in AOSP settle it | rejected |
| The notification may reopen the app on the update screen of the version just installed, which also stops newer updates from being offered | maybe-false | carried: same claim as the deferred row. `MainActivity` does skip the offer while a `NewUpdateRoute` is in the stack, until "Not now" removes it | settled on the phone: false |
| R3 and R5-R8 haven't been checked on a phone | medium | True and already in the manual checks below. No code to change | done, see the notes |
| Accepting the confirmation after leaving an earlier one unanswered does nothing | medium | Phone check, case 6: `CONFIRM_INSTALL` only brought the old task to the front, for an abandoned session | patch: clear the task |

## Design Notes

- `-foss` makes old versions file the `.dm` under a key they never read. Any other name could replace an APK.
- Once the confirmation is on screen, the stage goes back to `Downloaded`: leaving it unanswered sends no status, so waiting would lock the button.
- A successful install kills the process, so nothing after `commit` can depend on it. That is why the notification comes from a manifest receiver.

## Verification

**Commands:**
- `./gradlew check` -- expected: BUILD SUCCESSFUL, no new compiler or lint warnings.
- `./gradlew assembleRelease -Pdist=github -Penable-updater=true` -- expected: `baselineProfiles/0/app-universal-release.dm` exists and starts its profile with `pro 015`.

**Manual checks:**
- Before merging, on the phone with a separate `applicationId`: update with a good, a corrupt and a mismatched `.dm`, cancel, leave the confirmation, and turn the install permission off.
- After merging: update from r8442 as soon as the release is out; if it downloads anything but its APK, remove the `.dm` from the release. Then check R3 on the next release.
