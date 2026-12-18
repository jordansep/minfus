---
type: epic
title: "Vincular y leer entre páginas"
parent: initiative-obras-vinculadas
covers: [CAP-2]
okrs: []
invariants: [INV-2, INV-3]
sources:
  - _bmad-output/initiative-obras-vinculadas/initiative-obras-vinculadas.md
  - _bmad-output/initiative-obras-vinculadas/brief-obras-vinculadas/brief-obras-vinculadas.md
companions: []
after: []
refined: false
risk: high
---

# Vincular y leer entre páginas

## Description

Una obra reconocida queda unida a tu entrada de biblioteca, que ahora conoce varias páginas. Desde ahí leés en cualquiera desde el capítulo de AniList y MyAnimeList, la actualización de la biblioteca trae capítulos de todas, "seguir leyendo" elige la más adelantada, los duplicados que ya tenés se unen y los vínculos viajan en la copia de seguridad. Cubre los puntos 3 a 8 del [brief](../../brief-obras-vinculadas/brief-obras-vinculadas.md).

## Outcome

Cuando la página donde leés se atrasa, el dueño sigue la misma obra en otra página sin buscarla, sin duplicarla y sin perder su progreso.

## Invariants

- **INV-2 — Almacenamiento propio:** heredado de la iniciativa.
- **INV-3 — Sin duplicados:** heredado de la iniciativa.

## Done when

- Una obra guardada desde AsuraScans y reconocida en MangaKakalot queda vinculada, y la biblioteca sigue mostrando una sola entrada (INV-3).
- Al abrirla en MangaKakalot, los capítulos hasta el mayor de AniList y MyAnimeList ya están leídos, y lo que leés ahí actualiza tu entrada y los dos trackers.
- La actualización de la biblioteca avisa los capítulos nuevos de las páginas vinculadas, y "seguir leyendo" abre la más adelantada.
- Dos entradas de la misma obra se unen en una, con las categorías y notas de las dos y cada descarga en su página.
- Los vínculos sobreviven a crear y restaurar una copia de seguridad, y la base de Mihon no suma migraciones (INV-2).

## Boundaries

- Non-goal: cambiar cómo se migran o copian obras, que sigue como en Mihon.
- Non-goal: otros trackers, además de AniList y MyAnimeList.

## References

- parent — _bmad-output/initiative-obras-vinculadas/initiative-obras-vinculadas.md, section Capabilities
- brief — _bmad-output/initiative-obras-vinculadas/brief-obras-vinculadas/brief-obras-vinculadas.md, section Alcance

## Notes

- Open question: pedidos al actualizar la biblioteca con páginas vinculadas, y si conviene limitarlos, por ejemplo solo cuando la principal no trae capítulos nuevos. Bloquea la historia 3.
- Open question: numeración de capítulos en páginas que reinician por temporada o numeran distinto, y cómo elegir la más adelantada en ese caso. Bloquea las historias 2 y 3.
- Open question: copia de seguridad con vínculos que siga abriéndose en Mihon, y una de Mihon en Minfus. Bloquea la historia 5.
