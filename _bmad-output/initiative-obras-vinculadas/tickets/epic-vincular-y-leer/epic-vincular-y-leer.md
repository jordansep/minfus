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

## Requirements

- **E02-REQ-01 — Vincular la firme:** CUANDO abrís una página con marca firme, Minfus deberá vincularla a tu obra.
- **E02-REQ-02 — Aviso con deshacer:** CUANDO Minfus vincula una página por su cuenta, deberá mostrar el aviso "Vinculada a tu obra" con la opción de deshacer.
- **E02-REQ-03 — Confirmar la posible:** CUANDO abrís una página con marca posible, Minfus deberá preguntar "¿Es tu obra «X»?" con las opciones Sí y No.
- **E02-REQ-04 — Sí:** CUANDO respondés Sí, Minfus deberá vincular la página a esa obra.
- **E02-REQ-05 — No:** CUANDO respondés No, Minfus deberá dejar de preguntar por esa página y de marcarla con esa obra.
- **E02-REQ-06 — Deshacer o desvincular:** CUANDO deshacés el aviso o desvinculás una página, Minfus deberá dejar de vincularla y de marcarla con esa obra, como con No.
- **E02-REQ-07 — También en:** CUANDO abrís tu obra, Minfus deberá mostrar "También en:" con la extensión de cada página vinculada.
- **E02-REQ-08 — Abrir desde También en:** CUANDO tocás una extensión en "También en:", Minfus deberá abrir esa página.
- **E02-REQ-09 — Vinculada a:** CUANDO abrís una página vinculada, Minfus deberá mostrar "Vinculada a tu obra «X»".
- **E02-REQ-10 — Desvincular desde las dos:** Minfus deberá permitir desvincular una página desde tu obra y desde la página vinculada.
- **E02-REQ-11 — Ya en tu biblioteca:** CUANDO abrís una página vinculada, el botón de biblioteca deberá mostrar que la obra ya está en tu biblioteca.
- **E02-REQ-12 — Abrir tu obra:** CUANDO tocás el botón de biblioteca de una página vinculada, Minfus deberá abrir tu obra en vez de agregar la página.
- **E02-REQ-13 — Mantener apretada al explorar:** CUANDO mantenés apretada una página vinculada al explorar, Minfus deberá abrir tu obra en vez de agregarla.
- **E02-REQ-14 — Marca de la vinculada:** CUANDO una página está vinculada, Minfus deberá marcarla al explorar con el ícono de biblioteca y tu capítulo.
- **E02-REQ-15 — Tu propia página:** SI abrís la página guardada en tu biblioteca, ENTONCES Minfus no deberá vincularla ni preguntar.
- **E02-REQ-16 — Obra fuera de la biblioteca:** SI tu obra ya no está en la biblioteca, ENTONCES Minfus deberá dejar de tratar sus páginas como vinculadas.
- **E02-REQ-17 — Descargar en la vinculada:** CUANDO descargás un capítulo en una página vinculada, Minfus no deberá ofrecer agregarla a la biblioteca.
- **E02-REQ-18 — Historial sin agregar:** CUANDO el historial muestra una página vinculada, Minfus no deberá mostrar su botón de agregar a la biblioteca.
- **E02-REQ-19 — Confirmar desvincular:** CUANDO pedís desvincular una página, Minfus deberá pedir confirmación antes de desvincularla.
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
- **E02-REQ-33 — Aviso una sola vez:** SI Minfus ya avisó por los números repetidos de una página, ENTONCES no deberá volver a avisarlo al abrirla.

## Story Coverage Matrix

| Story | Chunky Vertical Slice | Requirements Covered | Binding Invariants | OKRs Moved |
| --- | --- | --- | --- | --- |
| **S1** | Vincular una obra reconocida al abrirla, verla y deshacerla desde las dos fichas | E02-REQ-01 a E02-REQ-19 | INV-2, INV-3 | — |
| **S2** | Leer en la página vinculada desde tu capítulo de los trackers, y que lo leído marque tu página y suba los trackers | E02-REQ-20 a E02-REQ-33 | INV-2, INV-3 | — |
| **S3–S5** | Se detallan al llegar a cada historia | — | INV-2, INV-3 | — |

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

- Decision: 2026-12-18 — la épica se detalla historia por historia; las líneas de las historias 2 a 5 se suman al llegar a cada una, porque sus preguntas abiertas siguen sin cerrar.
- Decision: 2026-12-18 — el dueño confirmó los supuestos de la historia 1 (E02-REQ-06, 08, 13, 14 y 16), y sumó E02-REQ-17 a 19 tras la revisión; ver su Notes.
- Open question: pedidos al actualizar la biblioteca con páginas vinculadas, y si conviene limitarlos, por ejemplo solo cuando la principal no trae capítulos nuevos. Bloquea la historia 3.
- Decision: 2026-12-19 — para la historia 2, si un mismo grupo repite un número de capítulo en la página vinculada, Minfus no marca nada y avisa; solo la primera vez que abrís esa página; ver su Notes (respuestas del dueño).
- Open question: cómo elegir la página más adelantada cuando las páginas vinculadas numeran distinto. Bloquea la historia 3.
- Open question: copia de seguridad con vínculos que siga abriéndose en Mihon, y una de Mihon en Minfus. Bloquea la historia 5.
