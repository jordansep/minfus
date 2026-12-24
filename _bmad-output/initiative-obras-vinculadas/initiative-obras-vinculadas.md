---
type: initiative
title: "Obras vinculadas entre extensiones"
okrs: [OKR-1, OKR-2]
sources:
  - _bmad-output/initiative-obras-vinculadas/brief-obras-vinculadas/brief-obras-vinculadas.md
  - _bmad-output/initiative-obras-vinculadas/prototype-plan-reconocimiento/prototype-plan-reconocimiento.md
companions: []
risk: medium
---

# Obras vinculadas entre extensiones

## Description

Tu biblioteca deja de estar atada a una sola página: Minfus reconoce tus obras y las de tus listas de AniList y MyAnimeList en cualquier extensión, las vincula sin duplicados, lee entre páginas vinculadas y muestra el estado de publicación de cada obra. Sale del [brief](brief-obras-vinculadas/brief-obras-vinculadas.md) y del [prototipo de reconocimiento](prototype-plan-reconocimiento/prototype-plan-reconocimiento.md).

## Outcome

Al entrar a cualquier extensión, el dueño ve sus obras marcadas en la primera pantalla, con su capítulo, sin esperar ni buscarlas.

## OKRs

| ID | Measure | Baseline | Passable | Good | Excellent | How Measured | Owning Children |
| --- | --- | --- | --- | --- | --- | --- | --- |
| OKR-1 | Obras de tu biblioteca marcadas en la primera pantalla de una extensión | Ninguna: Mihon solo marca las guardadas desde esa misma página | Marcadas al cargar la lista, sin espera extra | — | — | Prueba del dueño en AsuraScans, MangaKakalot, MangaDex y RavenScans | E01 |
| OKR-2 | Aciertos del cartel firme: marcas firmes que son de verdad tu obra | Sin medir | 85% | — | — | Marcas firmes correctas ÷ marcas firmes en las primeras dos o tres pantallas de esas cuatro extensiones | E01 |

## Capabilities

| ID | Capability / Workstream | Owning Children | OKRs Moved |
| --- | --- | --- | --- |
| CAP-1 | Reconocer tus obras y las de tus listas al scrollear, con íconos (puntos 1, 2, 9 y 12 del brief) | E01 | OKR-1, OKR-2 |
| CAP-2 | Vincular la obra reconocida a tu entrada y leer entre páginas vinculadas (puntos 3 a 8) | E02 | — |
| CAP-3 | Estado de publicación de los trackers en la ficha y punto de estado en la portada (puntos 10 y 11) | E03 | — |

## Invariants

- **INV-1 — Sin pedidos al scrollear:** Minfus no deberá enviar pedidos a la extensión ni a los trackers para reconocer obras mientras el usuario scrollea o busca.
- **INV-2 — Almacenamiento propio:** Minfus deberá guardar sus datos fuera de la base de datos de Mihon, sin agregarle tablas ni migraciones.
- **INV-3 — Sin duplicados:** Minfus deberá mantener una sola entrada de biblioteca por obra, aunque esté vinculada a varias páginas.
- **INV-4 — Nada específico de una extensión:** Minfus deberá reconocer obras usando solo el título, la URL y la extensión que da la API común.

## Done when

- En el celular del dueño, al entrar a AsuraScans, MangaKakalot, MangaDex y RavenScans, sus obras de la primera pantalla aparecen marcadas al cargar la lista (OKR-1, INV-1).
- Las marcas firmes aciertan en el 85% o más, sumando esas cuatro extensiones (OKR-2).
- Una obra reconocida se vincula, se lee desde el capítulo de los trackers, recibe capítulos nuevos de sus páginas vinculadas y sobrevive a restaurar una copia de seguridad, sin una segunda entrada (INV-3).
- Las obras de las listas de AniList y MyAnimeList que no están en la biblioteca aparecen marcadas y se agregan ya vinculadas a sus trackers.
- La ficha muestra el estado de publicación de los trackers y la portada lleva el punto de Finalizada, En hiatus o Cancelada.
- `./gradlew check` pasa y la base de datos de Mihon no suma migraciones (INV-2).

## Boundaries

- Non-goal: revisar una extensión entera buscando tus obras; solo se compara lo que aparece en pantalla.
- Non-goal: cambiar cómo se migran o copian obras, que sigue como en Mihon.
- Non-goal: importar de una vez las listas de AniList o MyAnimeList.
- Non-goal: otros trackers, además de AniList y MyAnimeList.

## References

- brief — _bmad-output/initiative-obras-vinculadas/brief-obras-vinculadas/brief-obras-vinculadas.md, section Alcance
- prototype-plan — _bmad-output/initiative-obras-vinculadas/prototype-plan-reconocimiento/prototype-plan-reconocimiento.md, section Decisiones

## Notes

- Decision: 2026-12-18 — iniciativa con tres épicas: reconocer al scrollear (puntos 1, 2, 9 y 12), vincular y leer entre páginas (3 a 8) y estado de publicación (10 y 11). Aprobada por el dueño.
- Decision: 2026-12-18 — el punto 12 (íconos) entra en la primera historia, para no hacer los carteles dos veces. Aprobado por el dueño.
- Decision: 2026-12-18 — se construye en el orden del alcance del brief, sin esperar la prueba del 85% del prototipo: 1.1, 2.1, 2.2, 2.3, 2.4, 2.5, 1.2, 3.1, 3.2. Elegido por el dueño.
- Decision: 2026-12-18 — 1.2 y 3.1 comparten el pedido a los trackers, y 2.3 y 3.1 la actualización de la biblioteca. El orden aprobado las construye una después de otra, así que no llevan `after` entre épicas.
- Assumption: los tickets van en castellano, como el brief, con EARS en castellano (CUANDO, SI… ENTONCES, deberá). El aviso de `spec_lint.py` por la falta de "shall" en inglés no aplica.
- Assumption: uso personal, sin prd-epic, ux-epic ni arch-epic. El brief fija producto y diseño, y las dudas de arquitectura se resuelven en cada historia.
- Open question: ¿AsuraScans y MangaKakalot informan títulos alternativos y el ID de AniList? Si no, el índice depende de AniList y MyAnimeList. Se observa en la prueba de la historia 1.1.
- Open question: pedidos al actualizar la biblioteca con páginas vinculadas, y si conviene limitarlos. Lo cierra E02.
- Open question: numeración de capítulos en páginas que reinician por temporada o numeran distinto, y cómo elegir la más adelantada. Lo cierra E02.
- Open question: copia de seguridad con vínculos que siga abriéndose en Mihon, y una de Mihon en Minfus. Lo cierra E02.
- Decision: 2026-12-23 — en la vista de lista, el punto de estado va sobre la portada, abajo a la izquierda, como en las grillas (aprobado por el dueño).
