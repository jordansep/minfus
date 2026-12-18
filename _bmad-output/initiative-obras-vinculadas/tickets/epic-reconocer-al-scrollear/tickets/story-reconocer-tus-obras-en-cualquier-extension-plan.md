---
title: 'Recognise library works in any extension, with icon badges'
type: feature
ticket: '1'
created: '2026-12-18'
status: built
baseline_revision: '07047e268dc0dcf8e295ce186f840ba1ff8fab9b'
route: oneshot
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-reconocer-al-scrollear/tickets/story-reconocer-tus-obras-en-cualquier-extension.md
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-reconocer-al-scrollear/epic-reconocer-al-scrollear.md
  - _bmad-output/initiative-obras-vinculadas/prototype-plan-reconocimiento/prototype-plan-reconocimiento.md
  - _bmad-output/initiative-obras-vinculadas/plan-prototipo-reconocimiento.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E01-REQ-01, E01-REQ-02, E01-REQ-03, E01-REQ-04, E01-REQ-05, E01-REQ-06, E01-REQ-07, E01-REQ-08, E01-REQ-09, E01-REQ-10, E01-REQ-11, E01-REQ-12, E01-REQ-13; INV-1, INV-2, INV-4; OKR-1, OKR-2

**Problem:** The prototype recognises library works on any extension, but its badges are hard-coded Spanish text ("En tu biblioteca · cap. 57", "¿Posible?") built inside the matcher. The story asks for icons with the chapter beside them, a question-mark icon for possible matches, translatable text and screen-reader descriptions.

**Approach:** Keep the prototype's index and matcher, which already meet E01-REQ-01 to 09 and 11 to 13 and INV-1, INV-2 and INV-4. Move all wording out of `TitleMatch` into `RecognizedWorkBadge`, which draws Mihon's icon badges in the cover's badge row:
- firm match: Mihon's in-library icon in the tertiary colour, plus the chapter;
- possible match: the help icon on surfaceVariant.

Each icon gets a content description from string resources.

**Decisions (owner, 2026-12-18):**
- The chapter shows as the bare number beside the icon ("57"). The screen-reader text joins Mihon's translated "In library" and "Chapter %1$s".
- The change is noted both in `CHANGELOG.md`, as AGENTS.md asks, and in the README's "Diferencias con Mihon" list.

</frozen-after-approval>

## Implementation Notes

Oneshot: the index, matcher, cache and four call sites already exist from the prototype. This change rewrites the badge composable, drops the `label` from `TitleMatch`, adjusts the matcher tests, and adds strings and the change note, for about 100 lines over five or six files.

- `TitleMatch` keeps only ids and the chapter. All wording now lives in `RecognizedWorkBadge`.
- The firm badge is two Mihon `Badge`s in the cover's badge row: the `CollectionsBookmark` icon, then the chapter number from Mihon's `formatChapterNumber`, both tertiary. It differs from Mihon's same-extension badge only by colour, as the prototype's did.
- The possible badge is the `Help` icon on surfaceVariant.
- Each badge replaces its semantics with a description. The firm badge reuses the translated `in_library` and `display_mode_chapter` strings. The possible badge uses the new `possible_match` string, which exists in English only.
- The changelog line goes first under `[Unreleased]` → Added. The README line goes under "Diferencias con Mihon".
- `./gradlew check` passes with 0 Kotlin warnings, and lint stays at the main baseline (app: 0 errors, 103 warnings, 1 hint), with no lint entries in `minfus.linked`.

## Review Triage Log

### 2026-12-18 — Review pass (quick)
- verdicts: 3 findings — high 0, medium 0, low 3, false 0, maybe-false 0
- `[low]` `[defer]` `possible_match` has no Spanish translation, so a screen reader reads that one badge in English on a Spanish phone. Real: Weblate only translates Mihon's strings, and AGENTS.md forbids hand-editing locale files, so fixing it means deciding how the fork translates its own strings. Logged in deferred-work.
- `[low]` `[patch]` No unit test pinned the chapter as shown after `label` was removed. Real. Added a test of `formatChapterNumber` (57.0 → "57", 55.5 → "55.5") and renamed the two tests that only check the chapter value. The null branch is a plain early return in the composable.
- `[low]` `[patch]` The changelog entry left out the question-mark badge. Real. The entry now mentions it.

## Verification

**Commands:**
- `ANDROID_HOME=/root/android-sdk ./gradlew :app:testDebugUnitTest --tests 'minfus.linked.*'` -- expected: every matcher test passes.
- `ANDROID_HOME=/root/android-sdk ./gradlew check` -- expected: BUILD SUCCESSFUL, with no new Kotlin `w:` warnings.
- Compare the lint reports with the saved main baseline in `/tmp/claude-0/s/903382559982/scratchpad/lint-base/` -- expected: no new warnings in the files this change touches.

**Manual checks (if no CLI):**
- `git diff --stat` touches no `.sq`/`.sqm` file and nothing under `gradle/` (INV-2).
- On the phone, with the CI APK, check the comfortable grid, compact grid, list and global search. A firm match shows the library icon with the chapter, a possible match shows the question-mark icon, and the badges appear as the list loads (OKR-1, INV-1). The owner does this check.
