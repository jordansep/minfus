---
id: 3
type: story
title: "Capítulos nuevos y seguir leyendo en las páginas vinculadas"
parent: epic-vincular-y-leer
covers: [E02-REQ-25, E02-REQ-26, E02-REQ-27, E02-REQ-28, E02-REQ-29, E02-REQ-30]
okrs: []
invariants: [INV-2, INV-3]
context:
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/epic-vincular-y-leer.md
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-leer-en-la-pagina-vinculada.md
after: [2]
refined: true
hitl: true
risk: medium
---

# Capítulos nuevos y seguir leyendo en las páginas vinculadas

## Description

Cuando la página donde leés se atrasa, no tenés que ir a buscar a las otras: la actualización de la biblioteca trae los capítulos de las páginas vinculadas, la ficha de tu obra dice cuántos de más tiene cada una y "seguir leyendo" abre la que va más adelante. Una persona prueba en su celular con el APK del CI.

## Requirements

- **E02-REQ-25 — Revisar las vinculadas:** CUANDO se actualiza la biblioteca, Minfus deberá traer también los capítulos de las páginas vinculadas de cada obra que actualiza, con los mismos filtros que esa obra.
- **E02-REQ-26 — Cuántos más:** CUANDO una página vinculada tiene capítulos numerados por encima del más alto de tu página, la ficha de tu obra deberá mostrar cuántos tiene de más junto a esa página en "También en:".
- **E02-REQ-27 — La más adelantada:** CUANDO tocás seguir leyendo en la biblioteca, en la ficha de tu obra o en el historial, Minfus deberá abrir el primer capítulo sin leer después de tu progreso en la página de capítulo numerado más alto, entre la tuya y las vinculadas.
- **E02-REQ-28 — Página que no llega:** SI el capítulo más alto de una página vinculada es menor que tu progreso, ENTONCES Minfus no deberá elegirla como la más adelantada.
- **E02-REQ-29 — Empate:** SI tu página llega al mismo capítulo que la más adelantada de las vinculadas, ENTONCES Minfus deberá abrir tu página.
- **E02-REQ-30 — Botón por una vinculada:** CUANDO solo una página vinculada tiene capítulos sin leer después de tu progreso, la biblioteca deberá mostrar el botón de seguir leyendo de tu obra.

## Invariants & Boundaries

- Binding invariants: `INV-2` (almacenamiento propio), `INV-3` (sin duplicados).
- Must not change: no se suman pedidos al scrollear ni al buscar (INV-1); los pedidos nuevos son los de la actualización de la biblioteca.
- Must not change: la notificación de capítulos nuevos, Novedades y el widget siguen como en Mihon, solo con tu página.
- Must not change: el contador de no leídos de la biblioteca sigue contando solo los capítulos de tu página.
- Must not change: una obra que los filtros de la actualización dejan afuera tampoco revisa sus páginas vinculadas.
- Must not change: obras sin páginas vinculadas se actualizan y siguen leyendo como en Mihon.
- Must not change: la página vinculada no pasa a la biblioteca, y la base de datos de Mihon no suma tablas ni migraciones.
- Out: unir duplicados (2.4) y los vínculos en la copia de seguridad (2.5).

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E02-REQ-25 | AsuraScans llega al 60, MangaKakalot vinculada al 63; actualizar la biblioteca | MangaKakalot trae sus capítulos hasta el 63 | Prueba en el celular |
| E02-REQ-25 | La obra queda afuera por un filtro de la actualización (por ejemplo, solo en curso) | Ni la obra ni su vinculada se revisan | Prueba en el celular |
| E02-REQ-26 | Después de esa actualización, abrir tu obra | "También en:" muestra MangaKakalot +3 | Test unitario y prueba en el celular |
| E02-REQ-26 | La vinculada llega al mismo capítulo que tu página, o a uno menor | "También en:" muestra la página sin número | Test unitario |
| E02-REQ-27, E02-REQ-30 | Leíste hasta el 60 en AsuraScans; tocar seguir leyendo en la biblioteca | El botón aparece y abre el 61 de MangaKakalot | Test unitario y prueba en el celular |
| E02-REQ-27 | Lo mismo desde el botón de la ficha y desde seguir leyendo del historial | Abre el 61 de MangaKakalot | Prueba en el celular |
| E02-REQ-28 | Vinculada que reinicia por temporada y llega al 12, con tu progreso en el 60 | Nunca se elige | Test unitario |
| E02-REQ-29 | AsuraScans y MangaKakalot llegan los dos al 63 | Abre AsuraScans | Test unitario |
| Boundaries | Obra sin páginas vinculadas | Actualizar y seguir leyendo funcionan como en Mihon | Prueba en el celular |
| INV-2, INV-3 | Todo el recorrido | La biblioteca sigue con una sola entrada; no hay migraciones nuevas | `./gradlew check` y prueba en el celular |

Verify: Si AsuraScans se atrasa y MangaKakalot trae 3 capítulos más, la actualización los trae, la ficha muestra "MangaKakalot +3" y "seguir leyendo" abre MangaKakalot en el capítulo siguiente a tu progreso.

## References

- parent — _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/epic-vincular-y-leer.md, section Requirements
- sibling — _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-leer-en-la-pagina-vinculada.md, section Requirements
- brief — _bmad-output/initiative-obras-vinculadas/brief-obras-vinculadas/brief-obras-vinculadas.md, section Alcance (puntos 5 y 6)

## Notes

- Decision: 2026-12-20 — la actualización revisa siempre las páginas vinculadas, con los filtros de Mihon; el aviso de capítulos de más va solo en la ficha; la más adelantada es la de capítulo numerado más alto, sin las que no llegan a tu progreso y con tu página en un empate; la eligen los botones de seguir leyendo de la biblioteca, la ficha y el historial (elecciones del dueño).
- Decision: 2026-12-20 — los capítulos de más de una vinculada se cuentan sobre el capítulo numerado más alto de tu página, y el contador de no leídos sigue contando solo tu página; el botón de seguir leyendo de la biblioteca aparece también cuando solo una página vinculada tiene capítulos sin leer después de tu progreso (supuestos confirmados por el dueño).
- Decision: 2026-12-20 — el "+N" va en el chip de esa página en "También en:" de la historia 2.1, como "MangaKakalot +3" (lugar elegido por el dueño: junto a esa página).
- Check beyond criteria (risk medium): contar los pedidos de una actualización con y sin páginas vinculadas; tiene que sumar uno por página vinculada de las obras que se actualizan, no más.
