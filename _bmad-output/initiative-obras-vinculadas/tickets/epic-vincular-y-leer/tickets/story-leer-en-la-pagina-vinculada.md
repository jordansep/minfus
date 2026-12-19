---
id: 2
type: story
title: "Leer en la página vinculada"
parent: epic-vincular-y-leer
covers: [E02-REQ-20, E02-REQ-21, E02-REQ-22, E02-REQ-23, E02-REQ-24, E02-REQ-25, E02-REQ-26, E02-REQ-27, E02-REQ-28, E02-REQ-29, E02-REQ-30, E02-REQ-31, E02-REQ-32]
okrs: []
invariants: [INV-2, INV-3]
context:
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/epic-vincular-y-leer.md
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-vincular-una-obra-reconocida.md
after: [1]
refined: false
hitl: true
risk: high
---

# Leer en la página vinculada

## Description

Cuando abrís tu obra en una página vinculada, sus capítulos ya están leídos hasta donde vas en AniList y MyAnimeList, y seguís desde ahí. Lo que leés en esa página marca tu página principal y sube los dos trackers. El dueño prueba en su celular con el APK del CI, en una obra que sigue en los dos trackers.

## Requirements

- **E02-REQ-20 — Marcar al abrir:** CUANDO abrís una página vinculada, Minfus deberá marcar leídos sus capítulos hasta tu capítulo de AniList y MyAnimeList.
- **E02-REQ-21 — Vale el mayor:** SI AniList y MyAnimeList no coinciden, ENTONCES Minfus deberá marcar hasta el mayor de los dos.
- **E02-REQ-22 — Lo guardado:** CUANDO abrís una página vinculada, Minfus deberá tomar tu capítulo de lo que ya tiene guardado de AniList y MyAnimeList.
- **E02-REQ-23 — Sin pedidos al abrir:** CUANDO abrís una página vinculada, Minfus no deberá enviar pedidos a AniList ni a MyAnimeList.
- **E02-REQ-24 — Sin progreso:** SI tu obra no tiene capítulos leídos en AniList ni en MyAnimeList, ENTONCES Minfus no deberá marcar capítulos al abrir la página vinculada.
- **E02-REQ-25 — Capítulos sin número:** SI un capítulo de la página vinculada no tiene número, ENTONCES Minfus no deberá marcarlo al abrirla.
- **E02-REQ-26 — Numeración distinta:** SI un mismo grupo repite un número de capítulo en la página vinculada, ENTONCES Minfus no deberá marcar capítulos al abrirla.
- **E02-REQ-27 — Aviso de numeración:** SI Minfus no marca capítulos por un número repetido, ENTONCES deberá avisar "Esta página numera los capítulos distinto, así que no se marcaron leídos".
- **E02-REQ-28 — Leer marca tu página:** CUANDO terminás un capítulo en una página vinculada, Minfus deberá marcar leídos los capítulos de tu página principal hasta ese número.
- **E02-REQ-29 — Marcar a mano:** CUANDO marcás leído a mano un capítulo en una página vinculada, Minfus deberá marcar leídos los capítulos de tu página principal hasta ese número.
- **E02-REQ-30 — Trackers al leer:** MIENTRAS "Actualizar progreso al terminar un capítulo" está activado, CUANDO terminás un capítulo en una página vinculada, Minfus deberá subir los trackers a ese número.
- **E02-REQ-31 — Trackers al marcar a mano:** CUANDO marcás leído a mano un capítulo en una página vinculada, Minfus deberá actualizar los trackers como indica "Actualizar el progreso al marcarlo como leído".
- **E02-REQ-32 — Sin bajar:** SI el capítulo no supera tu progreso en un tracker, ENTONCES Minfus no deberá cambiar ese tracker.
- **Textos en dos idiomas:** el aviso nuevo deberá estar en inglés y en castellano en los textos propios de Minfus.

## Invariants & Boundaries

- Binding invariants: `INV-2` (almacenamiento propio), `INV-3` (sin duplicados).
- Must not change: leer, marcar y el seguimiento de las páginas que no están vinculadas, ni la sincronización de Mihon con sus servidores propios (Komga, Kavita, Suwayomi).
- Must not change: al abrir la página vinculada, tu página principal y los trackers quedan como estaban.
- Must not change: leer en una página vinculada no la agrega a la biblioteca.
- Out: capítulos nuevos de las páginas vinculadas, "seguir leyendo" y cómo elegir la más adelantada cuando numeran distinto, que son la historia 2.3.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E02-REQ-20, E02-REQ-21, E02-REQ-22 | AniList en el 57, MyAnimeList en el 55; abrir la página vinculada | Capítulos hasta el 57 leídos; el botón sigue desde el siguiente | Test unitario y prueba en el celular |
| E02-REQ-23 | Abrir la página vinculada | AniList y MyAnimeList siguen en 57 y 55 | Test unitario y prueba en el celular |
| E02-REQ-24 | Obra sin progreso en los trackers | Ningún capítulo marcado | Test unitario |
| E02-REQ-25 | Página con un capítulo "Extra" sin número | Ese capítulo queda sin leer | Test unitario |
| E02-REQ-26, E02-REQ-27 | Un mismo grupo tiene dos capítulos 1, por temporadas | Ningún capítulo marcado; aparece el aviso de numeración | Test unitario y prueba en el celular |
| E02-REQ-26 | Dos grupos distintos suben el capítulo 30 | Marca hasta tu capítulo, sin aviso | Test unitario |
| E02-REQ-28, E02-REQ-30 | Terminar el 58 en la página vinculada, con el ajuste activado | Tu página principal marca hasta el 58 que tenga; los dos trackers pasan al 58 | Prueba en el celular |
| E02-REQ-30 | Lo mismo, con el ajuste desactivado | Tu página principal se marca; los trackers no cambian | Prueba en el celular |
| E02-REQ-29, E02-REQ-31 | Marcar a mano el 59, con el ajuste en "preguntar" | Tu página principal marca hasta el 59; Minfus pregunta antes de actualizar los trackers | Prueba en el celular |
| E02-REQ-32 | Releer el 40 en la página vinculada | Los trackers siguen en su capítulo | Test unitario |
| INV-3 | Leer y marcar en la página vinculada | La biblioteca no suma entradas | Prueba en el celular |

Verify: Con AniList en el 57 y MyAnimeList en el 55, al abrir la página vinculada los capítulos hasta el 57 están leídos. Al terminar el 58 ahí, tu página principal lo marca si lo tiene y los dos trackers pasan al 58.

## References

- parent — _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/epic-vincular-y-leer.md, section Requirements
- sibling — _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-vincular-una-obra-reconocida.md, section Requirements
- brief — _bmad-output/initiative-obras-vinculadas/brief-obras-vinculadas/brief-obras-vinculadas.md, section Solución (Progreso desde los trackers)

## Notes

- Decision: 2026-12-19 — al abrir, tu capítulo sale de lo que Minfus tiene guardado de AniList y MyAnimeList, sin pedirlo de nuevo (elección del dueño).
- Decision: 2026-12-19 — si un mismo grupo repite un número de capítulo, Minfus no marca nada y avisa "Esta página numera los capítulos distinto, así que no se marcaron leídos". El mismo capítulo de dos grupos distintos no cuenta (elecciones del dueño).
- Decision: 2026-12-19 — leer en la página vinculada marca tu página principal hasta ese número (elección del dueño).
- Decision: 2026-12-19 — los trackers siguen los ajustes de seguimiento, como en tu obra (elección del dueño).
- Decision: 2026-12-19 — si AniList y MyAnimeList no coinciden, el más atrasado se pone al día cuando terminás el capítulo siguiente, no al abrir (elección del dueño).
- Decision: 2026-12-19 — los capítulos sin grupo cuentan como un mismo grupo, así se detecta una página sin grupos que reinicia por temporada (confirmado por el dueño).
- Decision: 2026-12-19 — marcar leído a mano en la página vinculada también marca tu página principal (E02-REQ-29, confirmado por el dueño).
- Check beyond criteria (risk high): mirar AniList y MyAnimeList en la web antes y después del recorrido; ningún tracker baja de capítulo.
