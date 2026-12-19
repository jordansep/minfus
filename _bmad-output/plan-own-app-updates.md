---
title: 'Check for and install Minfus updates from its own releases'
type: feature
ticket: ''
created: '2026-12-19'
status: built
baseline_revision: 'be874bd3671943d8a8813adc5cee101ef2b0090f'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** The in-app update check is off (`enable-updater=false`, commit 85c16a6) because it looked at Mihon's releases. Each CI APK is also signed with the runner's throwaway debug key, so a new APK often won't install over the old one without a backup, uninstall and restore.

**Approach:** GitHub Actions publishes Minfus releases signed with a fixed key from the repo secrets. Each release is tagged by its commit count, like Mihon's preview builds. Only those release builds turn the update checker on, pointed at Minfus's releases. A switch picks whether prereleases are offered.

**Success signal:** With a release build installed, publishing a newer release makes More → About → "Check for updates" offer it, and the update installs over the app and keeps the library.

**Decisions (owner, 2026-12-19):**
- The owner makes `jordansep/minfus` public, so the app reads its releases without a token.
- Every push to `main` that passes *Build & Test* publishes a **prerelease** tagged `r<commit count>`. Pushes that only change `.md` files don't run *Build & Test*, so they publish nothing.
- A release becomes stable when an epic closes. The epic's last prerelease is promoted in GitHub (Releases → Edit → untick "Set as a pre-release"), by the owner or by Claude on request. There is no extra workflow. The owner set when; how is an assumption, and the owner has been told.
- More → About gets an "Include prereleases" switch under "Check for updates", only in builds with the updater. On: the newest release, prerelease or stable. Off: only stable releases. It defaults to on, because the owner tests each story on the phone (assumption, told to the owner).
- About shows the installed build as `r<commit count>`, matching the release names.
- CI APKs are signed with the same key when the secrets exist, so any CI APK installs over a release and the other way round.
- The owner creates the keystore, keeps a backup of it, and stores it in the repo secrets under Mihon's names: `SIGNING_KEY` (base64), `KEY_STORE_PASSWORD`, `ALIAS`, `KEY_PASSWORD`.

## Boundaries & Constraints

**Always:**
- The app holds no token; the release workflow uses only its own `GITHUB_TOKEN`.
- Only the release workflow turns the updater on (`-Penable-updater=true`). Local and CI builds keep it off, and telemetry stays off everywhere.
- `applicationId`, `versionName` and `versionCode` stay as they are. An equal `versionCode` installs as an update.
- Builds without the signing secrets, such as pull requests from forks, still build with the debug key.

**Never:**
- Edit Mihon's `release.yml` (it only runs in `mihonapp/mihon`), anything under `gradle/`, or `minfus.linked`.
- Semver tags or version bumps.
- A prerelease or stable label on the update screen (not asked).

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| U-1 | Switch on, newer prerelease | Installed r800; newest release r815, prerelease | Offers r815 | No error expected |
| U-2 | Switch off, newer prerelease only | Installed r800; stable r790; prerelease r815 | "No new updates available" | No error expected |
| U-3 | Switch off, no stable yet | Only prereleases; `releases/latest` answers 404 | "No new updates available", no error toast | 404 → no release |
| U-4 | Promoted stable | Switch off; r815 promoted; installed r800 | Offers r815 | No error expected |
| U-5 | Up to date | Installed r815 is the newest | "No new updates available" | No error expected |
| U-6 | Offline | No network | Same error toast as before | Unchanged |
| U-7 | CI or local build | Updater off | No "Check for updates", no switch, no startup check | No error expected |

</frozen-after-approval>

## Code Map

- `app/src/main/java/eu/kanade/tachiyomi/data/updater/AppUpdateChecker.kt` -- builds `GetApplicationRelease.Arguments`; `GITHUB_REPO`, `RELEASE_TAG`, `RELEASE_URL` (About → "What's new"). Already changed: `jordansep/minfus`, `isNightly = true` (commit-count compare), `RELEASE_TAG = r<count>`. Still to do: inject `BasePreferences` and pass the switch.
- `domain/src/main/java/tachiyomi/domain/release/interactor/GetApplicationRelease.kt` -- `Arguments`; its nightly branch compares tag digits with `commitCount`. Leave the comparison alone.
- `data/src/main/java/tachiyomi/data/release/ReleaseServiceImpl.kt` -- `latest()` GETs `releases/latest`; `awaitSuccess()` throws `HttpException(code)` (`core/common/.../network/HttpException.kt`). Asset picking stays: `-arm64-v8a` in the name, else the universal APK.
- `app/src/main/java/eu/kanade/domain/base/BasePreferences.kt` -- `skippedAppUpdate`, next to which the new switch preference goes.
- `app/src/main/java/eu/kanade/presentation/more/settings/screen/about/AboutScreen.kt` -- "Check for updates" inside `if (updaterEnabled)`; `getVersionName` already shows `r<count>`. Use `SwitchPreferenceWidget` (`presentation/more/settings/widget/`) and `Preference.collectAsState()` (`presentation-core/.../util/Preference.kt`); preferences come from `context.appGraph.basePreferences`.
- `app/src/main/java/eu/kanade/tachiyomi/ui/main/MainActivity.kt` -- the startup check calls `checkForUpdate()`. No change.
- `app/build.gradle.kts` -- reads the signing env vars when `MIHON_GITHUB_RELEASE=true`. No change.
- `.github/workflows/build.yml` -- *Build & Test*: shallow checkout and `assembleRelease -Pdist=ci`. `release.yml` holds the pinned action SHAs to reuse.

## Tasks & Acceptance

**Execution:**
- [x] `app/src/main/java/eu/kanade/tachiyomi/data/updater/AppUpdateChecker.kt`, `app/src/main/java/eu/kanade/presentation/more/settings/screen/about/AboutScreen.kt` -- point the checker at `jordansep/minfus` by commit count, and show `r<count>` as the version.
- [x] `domain/.../GetApplicationRelease.kt`, `data/.../ReleaseServiceImpl.kt`, `app/.../BasePreferences.kt`, `AppUpdateChecker.kt` -- add `includePrerelease` to `Arguments` (default `false`, so Mihon's tests keep their meaning). With it, `latest()` reads the first entry of `releases?per_page=1`. Without it, `latest()` reads `releases/latest` and returns `null` on a 404. Add the `includePrereleaseUpdates` preference (default `true`, a user setting so backups carry it), which the checker passes on.
- [x] `AboutScreen.kt`, `i18n/src/commonMain/moko-resources/base/strings.xml` -- add an "Include prereleases" switch under "Check for updates", inside `if (updaterEnabled)`, with a new English string.
- [x] `.github/workflows/minfus-release.yml` (new) -- `workflow_run` on *Build & Test* completed, for branch `main`, only when it concluded with success on a push event; `contents: write`. Check out `head_sha` with full history, decode `SIGNING_KEY`, set the tag to `r$(git rev-list --count HEAD)`, and run `assembleRelease -Pdist=github -Penable-updater=true` with `MIHON_GITHUB_RELEASE=true` and the signing env vars. Rename the APKs to `minfus-<tag>.apk` (universal) and `minfus-arm64-v8a-<tag>.apk`. Publish with `softprops/action-gh-release`, pinned as in `release.yml`: `prerelease: true`, `target_commitish: head_sha`, generated notes.
- [x] `.github/workflows/build.yml` -- check out with full history so CI APKs show the right `r<count>`. Sign with the secrets when `SIGNING_KEY` is set, through job-level env and an `if: env.SIGNING_KEY != ''` decode step.
- [x] `gradle.properties`, `README.md`, `CHANGELOG.md` -- update the comment on `enable-updater`. In the README, cover releases and updates, creating the keystore and secrets, promoting a release at an epic's close, and the one last backup, uninstall and restore needed to move off the old CI key. Add a plain-words changelog entry.

**Acceptance Criteria:**
- WHEN a push to `main` passes *Build & Test*, the release workflow shall publish a prerelease `r<commit count>` with both APKs, signed with the secrets key.
- WHEN the signing secrets are missing, *Build & Test* shall still build the APK.
- WHERE the build is a release, More → About shall show "Check for updates" and "Include prereleases"; WHERE it is a CI or local build, it shall show neither.
- About shall show the installed build as `r<commit count>`.

## Implementation Notes

Started as oneshot. The whole in-app flow already exists (`AppUpdateChecker`, `GetApplicationRelease`, `ReleaseServiceImpl`, `NewUpdateScreenModel`, the startup check in `MainActivity`). The owner then asked to tell prereleases from stable releases and picked a switch in the app, which takes the change past 100 lines over more than five files. It moved to the full route.

- The implementer ticked every task. `./gradlew check` passes with no Kotlin warnings, and there are no lint findings in the touched files. The app's count is 105 warnings and 1 hint, all in untouched code. A local release build signed with a throwaway key has `UPDATER_ENABLED=true` and `TELEMETRY_INCLUDED=false`, and contains both endpoints and the new string. actionlint is clean apart from the `ubuntu-26.04` label it doesn't know. The checkout in `minfus-release.yml` uses `persist-credentials: false`, so the write token stays out of `.git/config` during the build.
- The Design Notes line about `data` having no test setup turned out wrong. An OkHttp interceptor stands in for MockWebServer, so nothing under `gradle/` changes. `data/build.gradle.kts` takes the same three test dependencies as `domain`. `ReleaseServiceImplTest` covers U-1 to U-6, an empty list, and other HTTP errors still failing: 8 tests, all passing. It uses the FOSS asset path, because `Build.SUPPORTED_ABIS` is null in unit tests. U-7 depends on `BuildConfig.UPDATER_ENABLED`, so the release build above checks it.
- `build.yml` filtered only pull requests by path, so a `.md`-only push to `main` would still have run *Build & Test* and published a release, against the owner's decision. `push` now has the same path filter.
- Not run on a device or emulator: this machine has no KVM or emulator. Not exercised: the About switch, the `r<count>` version line, the startup check, and "Check for updates" → update screen → download → install over the app with the library kept. The owner checks these on the phone (Verification, manual checks).
- Mihon's `update_website.yml` runs on every release published, edited or deleted, with no repository check. Promoting a release would have run it and sent the owner a failure email. It now runs only in `mihonapp/mihon`, like `release.yml`.

## Plan Change Log

## Review Triage Log

### 2026-12-19 — Review pass (quick)
- verdicts: 7 findings — high 0, medium 1, low 6, false 0, maybe-false 0
- `[medium]` `[patch]` `minfus-release.yml`: re-running *Build & Test* on a released commit runs the release again, and `prerelease: true` turns a promoted stable release back into a prerelease (breaks U-4). Real: softprops updates an existing release with the inputs it is given. Fix: skip build and publish when the tag already has a release.
- `[low]` `[patch]` `build.yml`: `push.paths` copied the whole pull-request filter, so `fastlane/` and translation-only pushes also skipped the release. The owner agreed only to `.md`. Fix: `'**'` and `'!**.md'` only.
- `[low]` `[patch]` `build.yml`: `SIGNING_KEY` in the job env reaches every step and third-party action. Real, though the build step's Gradle code gets the keystore anyway. Fix: a boolean job env for the `if:`, and the key only in the decode step.
- `[low]` `[patch]` `getVersionName`: "Stable r<count>" on every prerelease, which is false now that the owner tells the two apart. Fix: just `r<count>`, FOSS keeps its word.
- `[low]` `[patch]` "What's new" in CI and local builds links to `releases/tag/r<count>`, which doesn't exist for them. Fix: show it only `if (updaterEnabled)`.
- `[low]` `[patch]` No device or emulator run, and the notes didn't say so, though AGENTS.md asks for one. Real: this machine has no KVM or emulator. Fix: the note below. The asset-name part (tests resolve only the FOSS asset) is rejected: the non-FOSS lookup reads `Build.SUPPORTED_ABIS`, so testing it needs Robolectric. By reading the code, `minfus-arm64-v8a-r<n>.apk` maps to `arm64-v8a` and `minfus-r<n>.apk` to the universal fallback.
- `[low]` `[patch]` `ReleaseServiceImplTest`: a local named like the helper that builds it, against AGENTS.md "Don't shadow names". Fix: rename the helper to `createGetApplicationRelease`.

## Design Notes

- Keep `Arguments.isNightly` and pass `true`, with a one-line why. Renaming it would make every merge from Mihon conflict in the domain layer, for a name only.
- Releasing from `workflow_run` instead of `push` means only commits that passed *Build & Test* get released, and only on pushes Mihon's path filter already lets through.
- `data` has no test setup, and adding MockWebServer means touching `gradle/`. So U-2, U-3 and U-4 are checked against the live API after the first releases. The existing `GetApplicationReleaseTest` keeps covering the comparison.

## Verification

**Commands:**
- `./gradlew check` (the SDK path is in `local.properties`) -- expected: BUILD SUCCESSFUL, with no new Kotlin warnings and lint at the main baseline.
- `python3 -c "import yaml,sys; [yaml.safe_load(open(f)) for f in sys.argv[1:]]" .github/workflows/*.yml` -- expected: every workflow parses.

**Manual checks (if no CLI):**
- After merge, the release workflow publishes prerelease `r<count>` with both APKs, and `curl https://api.github.com/repos/jordansep/minfus/releases/latest` answers 404 until one is promoted (U-3).
- On the phone, the release build shows `r<count>`, "Check for updates" and the switch in More → About. A later prerelease is offered with the switch on, and not with it off (U-1, U-2). The owner does this check.
