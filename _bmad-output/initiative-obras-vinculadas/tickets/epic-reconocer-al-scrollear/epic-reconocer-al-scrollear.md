---
type: epic
title: "Reconocer tus obras al scrollear"
parent: initiative-obras-vinculadas
covers: [CAP-1]
okrs: [OKR-1, OKR-2]
invariants: [INV-1, INV-2, INV-4]
sources:
  - _bmad-output/initiative-obras-vinculadas/initiative-obras-vinculadas.md
  - _bmad-output/initiative-obras-vinculadas/brief-obras-vinculadas/brief-obras-vinculadas.md
  - _bmad-output/initiative-obras-vinculadas/prototype-plan-reconocimiento/prototype-plan-reconocimiento.md
companions: []
after: []
refined: true
risk: medium
---

# Reconocer tus obras al scrollear

## Description

Al scrollear o buscar en cualquier extensión, Minfus compara cada obra en pantalla con un índice local de títulos y marca con un ícono las de tu biblioteca y las de tus listas de AniList y MyAnimeList, con tu capítulo. Cubre los puntos 1, 2, 9 y 12 del [brief](../../brief-obras-vinculadas/brief-obras-vinculadas.md), y parte del código del [prototipo](../../prototype-plan-reconocimiento/prototype-plan-reconocimiento.md).

## Outcome

El dueño ve sus obras marcadas al cargar la primera pantalla de cualquier extensión, y de cada 100 marcas firmes más de 85 son de verdad su obra.

## OKRs

| ID | Measure | Baseline | Passable | Good | Excellent | How Measured | Owning Stories |
| --- | --- | --- | --- | --- | --- | --- | --- |
| OKR-1 | Obras de tu biblioteca marcadas en la primera pantalla de una extensión | Ninguna | Marcadas al cargar la lista, sin espera extra | — | — | Prueba del dueño en cuatro extensiones | S1 |
| OKR-2 | Aciertos del cartel firme | Sin medir | 85% | — | — | Marcas firmes correctas ÷ marcas firmes | S1 |

## Invariants

- **INV-1 — Sin pedidos al scrollear:** heredado de la iniciativa.
- **INV-2 — Almacenamiento propio:** heredado de la iniciativa.
- **INV-4 — Nada específico de una extensión:** heredado de la iniciativa.

## Requirements

- **E01-REQ-01 — Índice de títulos:** Minfus deberá indexar, para cada obra de la biblioteca, su título guardado, los títulos alternativos de su extensión y sus títulos de AniList y MyAnimeList.
- **E01-REQ-02 — Títulos de los trackers:** Minfus deberá incluir los títulos romaji, inglés, original y sinónimos que informa AniList, y los alternativos que informa MyAnimeList.
- **E01-REQ-03 — Un pedido por obra:** Minfus deberá pedir a cada tracker los títulos de cada obra una sola vez y guardarlos en el teléfono.
- **E01-REQ-04 (OKR-1) — Índice antes de abrir:** CUANDO la app arranca, Minfus deberá armar el índice con los títulos guardados, sin esperar pedidos a los trackers.
- **E01-REQ-05 — Índice al día:** CUANDO la biblioteca o sus trackers cambian, Minfus deberá actualizar el índice.
- **E01-REQ-06 — Comparar lo que se ve:** CUANDO una extensión muestra una obra al explorar, buscar o en la búsqueda global, Minfus deberá comparar su título con el índice.
- **E01-REQ-07 — Marca firme:** CUANDO el título coincide con el de una sola obra, ignorando mayúsculas, acentos, signos y espacios, Minfus deberá marcarla con el ícono de biblioteca.
- **E01-REQ-08 (OKR-2) — Firme conservadora:** SI el título coincidente pertenece a más de una obra o tiene menos de 5 caracteres, ENTONCES Minfus deberá marcarla como posible.
- **E01-REQ-09 — Marca posible:** CUANDO el título comparte el 90% de sus palabras con uno indexado, o contiene uno de tres palabras o más, Minfus deberá marcarla posible.
- **E01-REQ-10 — Ícono de posible:** Minfus deberá mostrar la marca posible con un ícono de incógnita.
- **E01-REQ-11 — Tu capítulo:** CUANDO Minfus marca una obra firme, la marca deberá mostrar el capítulo más alto leído entre AniList y MyAnimeList.
- **E01-REQ-12 — Sin capítulo:** SI ningún tracker de la obra tiene capítulos leídos, ENTONCES la marca firme deberá mostrarse sin capítulo.
- **E01-REQ-13 — Tracker caído:** SI un pedido a un tracker falla o no hay sesión, ENTONCES Minfus deberá armar el índice con lo guardado y reintentar al próximo arranque.
- **E01-REQ-14 — Tus listas en el índice:** Minfus deberá sumar al índice los títulos de las obras de tus listas de AniList y MyAnimeList que no están en la biblioteca.
- **E01-REQ-15 — Estados de lista:** Minfus deberá indexar las obras de tus listas planeadas, en curso, releyendo, abandonadas o completadas, y dejar afuera las pausadas.
- **E01-REQ-16 — Logo del tracker:** CUANDO el título coincide con una obra que seguís en un solo tracker, Minfus deberá marcarla con el logo de ese tracker y tu capítulo.
- **E01-REQ-17 — En seguimiento:** CUANDO el título coincide con una obra que seguís en los dos trackers, Minfus deberá marcarla con el ícono de "en seguimiento" y tu capítulo.
- **E01-REQ-18 — La misma obra en los dos:** Minfus deberá reconocer que una obra de AniList y una de MyAnimeList son la misma por el ID de MyAnimeList que informa AniList.
- **E01-REQ-19 — Agregar la obra:** CUANDO mantenés apretada una obra con esa marca, o tocás el botón de biblioteca de su ficha, Minfus deberá agregarla a la biblioteca desde esa extensión, vinculada a los trackers donde la seguís.
- **E01-REQ-20 — Listas al abrir:** CUANDO la app arranca, Minfus deberá pedir tus listas a AniList y MyAnimeList y guardarlas en el teléfono.
- **E01-REQ-21 — Tu biblioteca primero:** SI un título coincide con una obra de tu biblioteca y con una de tus listas, ENTONCES Minfus deberá mostrar la marca de tu biblioteca.
- **E01-REQ-22 — Dudosa de tus listas:** SI un título solo se parece al de una obra de tus listas, es de más de una o tiene menos de 5 caracteres, ENTONCES Minfus deberá mostrar la incógnita y, al agregarla, preguntar "¿Es «X»?" antes de vincularla a los trackers.
- **E01-REQ-23 — Tu progreso al agregar:** CUANDO agregás una obra de tus listas, Minfus deberá marcar leídos sus capítulos hasta el mayor entre AniList y MyAnimeList.
- **E01-REQ-24 — Página que no llega:** SI el capítulo más alto de la página es menor que tu progreso, ENTONCES Minfus no deberá marcar sus capítulos y deberá avisar hasta cuál llega y por cuál vas.
- **E01-REQ-25 — Tus listas no cambian:** CUANDO agregás una obra de tus listas, Minfus no deberá cambiar su estado, su capítulo ni su nota en AniList ni en MyAnimeList.
- **E01-REQ-26 — Lista guardada:** SI un tracker no responde o no hay sesión, ENTONCES Minfus deberá usar la última lista guardada de ese tracker.

## Story Coverage Matrix

| Story | Chunky Vertical Slice | Requirements Covered | Binding Invariants | OKRs Moved |
| --- | --- | --- | --- | --- |
| **S1** | Reconocer tus obras de la biblioteca en cualquier extensión, con ícono de biblioteca o de incógnita | E01-REQ-01 a E01-REQ-13 | INV-1, INV-2, INV-4 | OKR-1, OKR-2 |
| **S2** | Reconocer las obras de tus listas de AniList y MyAnimeList y agregarlas ya vinculadas a sus trackers | E01-REQ-14 a E01-REQ-26 | INV-1, INV-2, INV-4 | — |

## Done when

- En AsuraScans, MangaKakalot, MangaDex y RavenScans, las obras de tu biblioteca de la primera pantalla aparecen marcadas al cargar la lista (OKR-1, INV-1).
- Las marcas firmes aciertan en el 85% o más en esas cuatro extensiones (OKR-2).
- Una obra de tus listas que no está en la biblioteca aparece con el logo de su tracker o el ícono de "en seguimiento", y se agrega ya vinculada a sus trackers, manteniéndola apretada o desde su ficha.
- `./gradlew check` pasa y la base de datos de Mihon no suma migraciones (INV-2).

## Boundaries

- Non-goal: vincular la obra reconocida a tu entrada; lo hace E02.
- Non-goal: cambiar el cartel de Mihon para las obras guardadas desde esa misma extensión.
- Non-goal: la opción de ocultar las que ya están en la biblioteca, que sigue mirando solo la misma página.
- Touch point: el pedido de títulos a los trackers — E03 suma ahí el estado de publicación; owner: epic-reconocer-al-scrollear.

## References

- parent — _bmad-output/initiative-obras-vinculadas/initiative-obras-vinculadas.md, section Capabilities
- brief — _bmad-output/initiative-obras-vinculadas/brief-obras-vinculadas/brief-obras-vinculadas.md, section Solución
- prototype-plan — _bmad-output/initiative-obras-vinculadas/prototype-plan-reconocimiento/prototype-plan-reconocimiento.md, section Decisiones

## Notes

- Assumption: los umbrales de la marca posible (90% de palabras, o contener con tres o más) vienen de un supuesto del prototipo; la prueba de campo puede ajustarlos.
- Assumption: el cartel de Mihon para las obras guardadas desde esa misma extensión no cambia; los íconos son solo de las marcas de Minfus.
- Decision: 2026-12-22 — una obra de tus listas se agrega manteniendo apretada la portada o con el botón de biblioteca de su ficha; tocar sigue abriéndola. Reemplaza el toque en el cartel del brief, por ser un ícono muy chico (elección del dueño).
- Decision: 2026-12-22 — en la historia 2, la marca de tu biblioteca le gana a la de tus listas; una dudosa lleva la incógnita y se pregunta antes de vincularla; al agregar se marca hasta tu progreso, sin cambiar tus listas; sin respuesta o sin sesión vale la última lista guardada (aprobado por el dueño).
