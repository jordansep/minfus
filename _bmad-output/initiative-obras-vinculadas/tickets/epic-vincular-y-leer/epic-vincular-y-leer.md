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
- **E02-REQ-20 — Tu progreso al abrir:** CUANDO abrís una página vinculada, Minfus deberá marcar leídos sus capítulos hasta tu progreso, el mayor entre AniList, MyAnimeList y tu entrada.
- **E02-REQ-21 — Progreso desparejo:** SI AniList, MyAnimeList y tu entrada marcan capítulos distintos, ENTONCES Minfus deberá subir los trackers que van atrás hasta tu progreso.
- **E02-REQ-22 — Leer en la vinculada:** CUANDO leés un capítulo en una página vinculada, Minfus deberá subir tu progreso en AniList y MyAnimeList y marcar leídos en tu entrada los capítulos hasta ese número.
- **E02-REQ-23 — Numeración distinta:** SI el capítulo más alto de una página vinculada es menor que tu progreso, ENTONCES Minfus no deberá marcar sus capítulos y deberá avisar hasta qué capítulo llega la página y por cuál vas.
- **E02-REQ-24 — Tracker sin respuesta:** SI un tracker no responde al abrir una página vinculada, ENTONCES Minfus deberá usar el último progreso guardado de ese tracker.
- **E02-REQ-25 — Revisar las vinculadas:** CUANDO se actualiza la biblioteca, Minfus deberá traer también los capítulos de las páginas vinculadas de cada obra que actualiza, con los mismos filtros que esa obra.
- **E02-REQ-26 — Cuántos más:** CUANDO una página vinculada tiene capítulos numerados por encima del más alto de tu página, la ficha de tu obra deberá mostrar cuántos tiene de más junto a esa página en "También en:".
- **E02-REQ-27 — La más adelantada:** CUANDO tocás seguir leyendo en la biblioteca, en la ficha de tu obra o en el historial, Minfus deberá abrir el primer capítulo sin leer después de tu progreso en la página de capítulo numerado más alto, entre la tuya y las vinculadas.
- **E02-REQ-28 — Página que no llega:** SI el capítulo más alto de una página vinculada es menor que tu progreso, ENTONCES Minfus no deberá elegirla como la más adelantada.
- **E02-REQ-29 — Empate:** SI tu página llega al mismo capítulo que la más adelantada de las vinculadas, ENTONCES Minfus deberá abrir tu página.
- **E02-REQ-30 — Botón por una vinculada:** CUANDO solo una página vinculada tiene capítulos sin leer después de tu progreso, la biblioteca deberá mostrar el botón de seguir leyendo de tu obra.

## Story Coverage Matrix

| Story | Chunky Vertical Slice | Requirements Covered | Binding Invariants | OKRs Moved |
| --- | --- | --- | --- | --- |
| **S1** | Vincular una obra reconocida al abrirla, verla y deshacerla desde las dos fichas | E02-REQ-01 a E02-REQ-19 | INV-2, INV-3 | — |
| **S2** | Abrir una página vinculada con tu progreso marcado y que lo que leés ahí suba tu entrada y los trackers | E02-REQ-20 a E02-REQ-24 | INV-2, INV-3 | — |
| **S3** | La actualización trae los capítulos de las páginas vinculadas, la ficha dice cuántos de más tiene cada una y seguir leyendo abre la más adelantada | E02-REQ-25 a E02-REQ-30 | INV-2, INV-3 | — |
| **S4–S5** | Se detallan al llegar a cada historia | — | INV-2, INV-3 | — |

## Done when

- Una obra guardada desde AsuraScans y reconocida en MangaKakalot queda vinculada, y la biblioteca sigue mostrando una sola entrada (INV-3).
- Al abrirla en MangaKakalot, los capítulos hasta el mayor de AniList y MyAnimeList ya están leídos, y lo que leés ahí actualiza tu entrada y los dos trackers.
- La actualización de la biblioteca trae los capítulos de las páginas vinculadas, la ficha de tu obra dice cuántos de más tiene cada una, y "seguir leyendo" abre la más adelantada.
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
- Decision: 2026-12-20 — en la historia 2, el progreso es el mayor entre AniList, MyAnimeList y tu entrada; se marca cada vez que abrís la página vinculada; leer ahí también marca tu entrada; y si la página llega a un capítulo menor que tu progreso, no se marca nada y se avisa (elecciones del dueño). En incógnito no se guarda nada, con la actualización automática apagada no se escribe en los trackers, y si tu entrada va más adelante los trackers suben hasta ella (respuestas del dueño del mismo día).
- Decision: 2026-12-20 — en la historia 3, la actualización revisa siempre las páginas vinculadas con los filtros de Mihon; el aviso de capítulos de más va solo en la ficha; la más adelantada es la de capítulo más alto, sin las que no llegan a tu progreso y con tu página en un empate; la eligen los botones de seguir leyendo de la biblioteca, la ficha y el historial (elecciones del dueño).
- Open question: copia de seguridad con vínculos que siga abriéndose en Mihon, y una de Mihon en Minfus. Bloquea la historia 5.
