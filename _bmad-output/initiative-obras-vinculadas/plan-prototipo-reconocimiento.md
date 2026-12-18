---
title: 'Prototype: recognise library works while browsing any extension'
type: feature
ticket: ''
created: '2026-12-18'
status: in-review
baseline_revision: '1a91def97463f7d113816cda2368b10ddebaabae'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 1
followup_review_recommended: false
context:
  - _bmad-output/initiative-obras-vinculadas/prototype-plan-reconocimiento/prototype-plan-reconocimiento.md
warnings: [oversized]
deferred: []
---

<intent-contract>

## Intent

**Problem:** A browse list only flags a work as "in library" when it was saved from that same extension, so the user's ~80 works go unrecognised on every other extension.

**Approach:** Keep an in-memory title index of library works, fed by stored titles, extension alt titles and AniList/MyAnimeList titles fetched once and cached in a Minfus-owned file. Compare each visible browse item's title against it and show a firm "En tu biblioteca · cap. N" badge or a soft "¿Posible?" badge. This is a prototype (scope items 1–2 of the brief only).

## Boundaries & Constraints

**Always:**
- Nothing extension-specific: use only the item's title and favourite flag.
- No network or DB work while scrolling; matching is a pure in-memory lookup.
- A badge only appears when the item is not already a favourite (the existing InLibraryBadge covers that).
- The firm badge is conservative: anything doubtful becomes "¿Posible?".

**Never:**
- No SQLDelight schema changes or migrations, no new DB tables.
- Do not touch `gradle/`, tracker API classes, `BrowseSourceViewModel` or the hide-in-library filter.
- No linking, progress sync, chapter marking or backup changes; these are later scope items of the epic.
- Do not create a second MyAnimeList interceptor, and never refresh MAL tokens. Reuse `MyAnimeList.loadOAuth()` read-only.

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| M1 | Exact match | List title "Solo Leveling!"; one library work has alt title "solo leveling" | Exact(id, chapter) | No error expected |
| M2 | Accents/case/punctuation | "Lúcifer: El Regreso" vs "lucifer el regreso" | Exact | No error expected |
| M3 | Shared key | Two library works both index "the hero" | Possible | No error expected |
| M4 | Short key | "ORV" indexed for one work (fewer than 5 non-space chars) | Possible, never Exact | No error expected |
| M5 | Reordered words | Token sets with Jaccard ≥ 0.9 and not equal strings | Possible | No error expected |
| M6 | Containment | "The Beginning After the End Official" vs indexed "the beginning after the end" (shorter side ≥ 3 words) | Possible | No error expected |
| M7 | Short containment | "Solo Leveling Ragnarok" vs indexed "solo leveling" (2 words) | null | No error expected |
| M8 | No match / blank | "Unrelated Title", "", "!!!" | null | No error expected |
| M9 | Chapter | Exact match on a work whose AniList/MAL tracks read 57.0 and 55.5 | chapter 57.0, shown "cap. 57"; 0 or no tracks shows no chapter | No error expected |
| N1 | Tracker fetch fails | Offline, 401, or user not logged in | Index still built from stored titles; failed ids retried next app start | Log and skip |

</intent-contract>

## Code Map

- `app/src/main/java/minfus/linked/` -- new fork-owned package. All new code goes here.
- `domain/src/main/java/tachiyomi/domain/manga/interactor/GetLibraryManga.kt` -- `subscribe(): Flow<List<LibraryManga>>`. Library works; use `manga.id`, `manga.title` and `manga.altTitles`.
- `domain/src/main/java/tachiyomi/domain/track/interactor/GetTracksPerManga.kt` -- `subscribe(): Flow<Map<Long, List<Track>>>`. Use `trackerId`, `remoteId`, `title` and `lastChapterRead`.
- `app/src/main/java/eu/kanade/tachiyomi/data/track/TrackerManager.kt` -- `aniList.id`, `myAnimeList.id`, `isLoggedIn`, `myAnimeList.isLoggedInFlow`; `myAnimeList.loadOAuth()?.accessToken` (public, read-only).
- `app/src/main/java/eu/kanade/tachiyomi/ui/main/MainActivity.kt` -- `onCreate` calls `graph.inject(this)` first; the index starts right after it. Do not start it from `App.kt`: `App.onCreate` also runs in worker-only and `:error_handler` processes, and keeps `NetworkHelper` behind `Lazy` for that reason.
- `core/common/src/main/kotlin/eu/kanade/tachiyomi/network/` -- `NetworkHelper.client`, `GET`, `POST`, `Call.awaitSuccess()`.
- `core/metro/src/main/kotlin/mihon/core/metro/AppCoroutineScope.kt` -- qualifier for the app `CoroutineScope`. DI is Metro: `@Inject @SingleIn(AppScope::class)` class, exposed as a `val` on `AppGraph`, and read in composables via `context.appGraph` (`mihon.app.di.appGraph`).
- `presentation-core/src/main/java/tachiyomi/presentation/core/components/Badges.kt` -- `Badge(text, ...)` style to copy (bodySmall, Medium weight, 3dp/1dp padding). Do not reuse it for the label: its `maxLines = 1` hides " · cap. N" on grid covers (about 120dp wide) and global-search cards (96dp).
- Badge call sites, each with `InLibraryBadge(...)`:
  - `app/src/main/java/eu/kanade/presentation/browse/components/BrowseSourceCompactGrid.kt`
  - `BrowseSourceComfortableGrid.kt`
  - `BrowseSourceList.kt`
  - `GlobalSearchCardRow.kt` (`MangaItem` has `title` and `isFavorite`)

## Tasks & Acceptance

**Execution:**
- [ ] `app/src/main/java/minfus/linked/TitleMatcher.kt` -- add the pure-Kotlin matching logic: `normalizeTitle`, `TitleEntry(mangaId, titles, chapter)`, sealed `TitleMatch` (`Exact(mangaId, chapter)` and `Possible(mangaId)`), and `TitleMatcher(entries)` with `match(title): TitleMatch?` and an `EMPTY` instance. No Android or Compose imports, so it compiles standalone.
- [ ] `app/src/main/java/minfus/linked/TitleIndex.kt` -- add the app singleton.
  - `start()` is idempotent (an `AtomicBoolean`), since `MainActivity` is created again on configuration changes and relaunches. On the app scope it loads the cache and combines the library and track flows into `matcher: StateFlow<TitleMatcher>`.
  - It takes `Lazy<NetworkHelper>` (kotlin `Lazy`, as in `App.kt`), so the HTTP client is only built when a fetch runs.
  - Fetches are triggered by library or track changes and also when `myAnimeList.isLoggedInFlow` turns true, so logging in to MAL after restoring a backup fetches MAL titles without waiting for a restart.
  - It fetches missing AniList/MAL titles on IO: AniList in batches of up to 50 ids via a raw GraphQL POST, MAL one request per id with the stored bearer token.
  - It caches results as JSON at `filesDir/minfus/tracker_titles.json`, keyed `"<trackerId>:<remoteId>"`.
- [ ] `app/src/main/java/minfus/linked/RecognizedWorkBadge.kt` -- add `@Composable fun RecognizedWorkBadge(title: String, inLibraryHere: Boolean)`.
  - It collects `matcher` and remembers `match(title)` keyed on matcher and title.
  - Firm badge: tertiary / onTertiary. "¿Posible?" badge: surfaceVariant / onSurfaceVariant.
  - Draw the label with its own `Text`, styled like `Badge` but wrapping up to 3 lines, so the whole label stays readable on narrow covers.
- [ ] `app/src/main/java/mihon/app/di/AppGraph.kt` -- expose `val titleIndex: TitleIndex`. That is the only DI change.
- [ ] `app/src/main/java/eu/kanade/tachiyomi/ui/main/MainActivity.kt` -- add `graph.titleIndex.start()` right after `graph.inject(this)` in `onCreate`. `App.kt` stays untouched.
- [ ] The four badge call sites -- add a `RecognizedWorkBadge(...)` line next to each `InLibraryBadge(...)`.
- [ ] `app/src/test/java/minfus/linked/TitleMatcherTest.kt` -- add JUnit 5 + kotest tests for M1–M9. Pin the thresholds at their edges: a unique 4-character key gives Possible and a 5-character one gives Exact; a contained key of exactly 3 words gives Possible and one of 2 words gives null. Also check that "が" and "か" don't share a key, and that a 2-syllable Hangul title counts as 2 characters.

**Acceptance Criteria:**
- WHEN a browse, search or global-search item's title matches exactly one library work on a key of 5 or more non-space characters, the item shall show "En tu biblioteca", followed by " · cap. N" when that work's highest AniList/MAL `lastChapterRead` is above 0.
- WHEN an item matches only by the M3–M6 rules, the item shall show "¿Posible?".
- WHILE the item is already a favourite, or the index is not built yet, no new badge shall show.
- WHEN the app starts with the cache file present, the index shall be built without any tracker request for the cached ids.

## Implementation Notes

- `TitleMatcher.kt` also holds `furthestChapter(chaptersRead)` and a `label` on each `TitleMatch` ("En tu biblioteca · cap. 57", "¿Posible?"), so M9's chapter choice and text are covered by the standalone matcher test. `TitleIndex` feeds `furthestChapter` with the AniList/MAL tracks' `lastChapterRead`.
- The index uses each library work's `manga.title`, `manga.altTitles`, and for its AniList/MAL tracks the stored `track.title` plus the cached tracker titles. Tracks of other trackers are ignored.
- Ids are marked as requested before each AniList batch or MAL request, so a failure is only retried on the next start. MAL is skipped, without marking, while the user is logged out or the stored token is expired.
- An AniList id missing from a successful reply is not cached, so it's asked again on the next start.
- The fuzzy pass skips the word-overlap count when the word-set sizes alone rule out 0.9, and checks plain containment before the space-padded one. A full miss scans about 1,000 keys in roughly 45 µs on the JVM.
- The plan's test command compiles for JVM 1.8, which can't inline kotest's `shouldBeInstanceOf`, so the tests use `shouldBe` and `shouldBeNull` only.
- Loopback 1: the first attempt was reverted after review. It is saved at `/tmp/claude-0/s/479048077514/scratchpad/prototipo-attempt-1.patch`; see the Plan Change Log.

## Plan Change Log

### 2026-12-18 — Loopback 1, after the first quick review
- **Trigger:** `TitleIndex` started from `App.onCreate` and injected `NetworkHelper` eagerly. `App.onCreate` also runs in worker-only and `:error_handler` processes, where `App.kt` keeps `NetworkHelper` lazy on purpose. The same pass found five more plan-rooted or patch-sized defects, folded in so the re-derived code fixes them:
  - the badge label is clipped;
  - nothing refetches on MAL login;
  - NFKD splits Hangul and kana;
  - fetched titles are saved only at the end;
  - the cache write is non-atomic and unguarded;
  - the tests don't pin the thresholds.
- **Amended:**
  - Code Map: added `MainActivity`; dropped reusing `Badge` for the label.
  - Tasks: start from `MainActivity`, idempotently; `Lazy<NetworkHelper>`; MAL login trigger; wrapping label; boundary tests.
  - Design Notes: normalization keeps kana and Hangul whole; save after each fetch; atomic cache write.
- **Known-bad state avoided:** an index and network client built in background and crash-handler processes; a cache written from two processes; " · cap. N" invisible on grids; MAL titles missing for the whole first session after login; Korean 2-syllable titles getting a firm badge.
- **KEEP:** the first attempt is saved at `/tmp/claude-0/s/479048077514/scratchpad/prototipo-attempt-1.patch`. Start from it and keep:
  - `TitleMatcher`'s API (`normalizeTitle`, `furthestChapter`, `TitleEntry`, `TitleMatch` with `label`, `EMPTY`), its fuzzy-pass shortcuts and its 13 tests;
  - `TitleIndex`'s flow design (combine, `distinctUntilChanged`, `Mutex`, in-memory `requestedKeys`, the raw AniList GraphQL POST in pages of 50, MAL via `loadOAuth()` read-only and skipped when logged out or expired, private `@Serializable` DTOs, `"<trackerId>:<remoteId>"` cache keys, rethrowing `CancellationException`);
  - the `AppGraph` line and the four one-line call sites.

## Review Triage Log

### 2026-12-18 — Review pass
- verdicts: 9 findings — high 0, medium 4, low 5, false 0, maybe-false 0
- findings:
  - `[medium]` `[patch]` AniList titles are used and cached only after every MAL request finishes, and are lost if the process dies mid-loop. Real: `fetchMissingTitles` updated and wrote once at the end. Folded into the loopback: save after each fetch.
  - `[medium]` `[bad_plan]` MAL titles aren't fetched when the user logs in to MAL. Real: fetches only follow library/track flows, and login writes preferences. Amended: also trigger on `myAnimeList.isLoggedInFlow`.
  - `[medium]` `[bad_plan]` The firm label " · cap. N" is clipped on grid covers and global-search cards. Real: the plan reused `Badge`, which has `maxLines = 1`. Amended: own wrapping `Text`, up to 3 lines.
  - `[medium]` `[bad_plan]` `start()` in `App.onCreate` runs in worker-only and `:error_handler` processes and builds `NetworkHelper` eagerly, against `App.kt`'s lazy rule. Real: the manifest declares `:error_handler`, and `App.onCreate` injects in every process. Amended: start from `MainActivity.onCreate`, idempotent, with `Lazy<NetworkHelper>`.
  - `[low]` `[patch]` The cache write is not atomic, and an `IOException` escapes into the app scope. Real but rare. Folded in: write a temp file and rename it, catch and log.
  - `[low]` `[reject]` The badge doesn't say which library work it matched, which makes the 85% count harder. Real, but each browse item already shows its own cover and title, which is how the user tells their works apart. Showing the matched work is new UI the plan never asked for; it's noted for the prototype's outcome.
  - `[low]` `[patch]` The tests don't pin the 5-character and 3-word thresholds. Real. Folded in: edge-case tests.
  - `[low]` `[bad_plan]` NFKD plus stripping `\p{M}` splits Hangul into jamo (so a 2-syllable title counts as 5) and merges kana with and without dakuten. Real: it follows the plan's literal steps. Amended: strip only U+0300–U+036F, then recompose with NFC.
  - `[low]` `[reject]` There is no `CHANGELOG.md` entry for a user-visible change. Real against AGENTS.md, but this is a throwaway prototype branch. Every line added to Mihon's own changelog conflicts with upstream releases, which goes against the fork's touch-Mihon-minimally rule. The entry belongs to the hardened build if the prototype is kept.

## Design Notes

**Building the index.**
- One key is `normalizeTitle(t)`:
  1. NFKD.
  2. Strip only the combining diacritics `[\u0300-\u036F]`, so Latin accents go but the kana voicing marks stay.
  3. NFC, which recomposes Hangul syllables and voiced kana, so each counts as one character.
  4. Lowercase with `Locale.ROOT`.
  5. Turn `[^\p{L}\p{N}]+` into a space, then trim.
- Map each key to the set of mangaIds that index it.
- Precompute the token set of each key for the fuzzy pass.

**Matching, in order:**
1. If the key has exactly one id and at least 5 non-space characters, return Exact.
2. If the key has any id, return Possible.
3. Otherwise scan the keys and return Possible on the first hit, where a hit is either:
   - Jaccard ≥ 0.9, or
   - `" $short "` is a substring of `" $long "` and the short key has at least 3 words.

**AniList request.**

```
query($ids:[Int]){Page(perPage:50){media(id_in:$ids,type:MANGA){id title{romaji english native userPreferred} synonyms}}}
```

POST it to `https://graphql.anilist.co`; it needs no auth.

**MyAnimeList request.**

```
GET https://api.myanimelist.net/v2/manga/{id}?fields=alternative_titles
```

Send it with `Authorization: Bearer <token>`. Use `title`, `alternative_titles.en`, `alternative_titles.ja` and `alternative_titles.synonyms`.

**Concurrency.** Guard fetches with a `Mutex` so that track-flow emissions don't start duplicate fetches.

**Saving progress.** Publish fetched titles to the index and write the cache after the AniList pages, and again after each MAL request, so a process death mid-loop keeps what was already fetched. Write the cache atomically: write `tracker_titles.json.tmp`, then rename it over the real file. Catch and log any `IOException`.

## Verification

The local tools sit in `T=/tmp/claude-0/s/479048077514/scratchpad/tools`. Its `cp.txt` holds the test classpath. Run from the repo root.

**Commands:**
- Compile and run the matcher tests -- expected: every test passes, none skipped:

  ```
  $T/kotlinc/bin/kotlinc app/src/main/java/minfus/linked/TitleMatcher.kt app/src/test/java/minfus/linked/TitleMatcherTest.kt -cp "$(cat $T/cp.txt)" -d /tmp/minfus-matcher.jar
  java -jar $T/junit-console.jar execute -cp "/tmp/minfus-matcher.jar:$(cat $T/cp.txt)" --select-class minfus.linked.TitleMatcherTest
  ```

- Rebuild and run the `TitleIndex` harness -- expected: `ALL PASSED`, with new checks for the MAL-login refetch, saving after each fetch, and `start()` called twice. The harness is in the scratchpad (`harness/Harness.kt`, Android and Mihon stand-ins in `stubs/`, jars in `jars/`). Update the stubs to the new signatures (`Lazy<NetworkHelper>`, `isLoggedInFlow`), then compile it with the serialization plugin and run it:

  ```
  $T/kotlinc/bin/kotlinc -Xplugin=$T/kotlinc/lib/kotlinx-serialization-compiler-plugin.jar -Xexplicit-backing-fields -Xcontext-parameters stubs/*.kt harness/Harness.kt <TitleIndex.kt> <TitleMatcher.kt> -cp <jars> -d <out.jar>
  java -cp <out.jar>:<jars>:$T/kotlinc/lib/kotlin-stdlib.jar harness.HarnessKt
  ```

- Check the formatting of the new and changed `.kt` files -- expected: no violations:

  ```
  $T/ktlint --editorconfig=.editorconfig <files>
  ```
- CI (`spotlessCheck`, `testDebugUnitTest`, `assembleRelease`) on a draft PR from `claude/prototipo-reconocimiento` -- expected: green. This can't run here because there is no Android SDK and no JitPack access.

**Manual checks:**
- Every changed Mihon file differs from the baseline only by the planned lines and imports.
- `git diff --stat` touches no `.sq`/`.sqm` files and nothing under `gradle/`.
