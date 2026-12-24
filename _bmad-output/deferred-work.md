- source_plan: `_bmad-output/initiative-obras-vinculadas/tickets/epic-reconocer-al-scrollear/tickets/story-reconocer-tus-obras-en-cualquier-extension-plan.md`
  summary: Minfus's own strings, starting with `possible_match`, have no Spanish translation, so screen readers read them in English on a Spanish phone.
  evidence: Weblate only translates Mihon's strings and AGENTS.md forbids hand-editing translated locale files; the fork needs a decision on how its own strings get translated.
- source_plan: `_bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-vinculos-en-la-copia-de-seguridad-plan.md`
  summary: The duplicate works notice doesn't look at links, so two linked works that are both in the library, with different titles and no tracker in common, aren't offered to merge.
  evidence: `duplicateGroups` groups by tracker id or equal title only; restoring a backup made before linking or merging can bring such a pair back. The owner accepted it in story 2.5 and wants it done later.

- source_plan: `_bmad-output/backlog/story-actualizar-minfus-ya-precompilada-plan.md`
  summary: After updating itself, Minfus may reopen on the update screen, offering the version already installed.
  evidence: Unverified, medium if true. Nothing removes `NewUpdateRoute` from a restored back stack or compares its version with the installed one. Tapping the notification after an update on the phone settles it.
