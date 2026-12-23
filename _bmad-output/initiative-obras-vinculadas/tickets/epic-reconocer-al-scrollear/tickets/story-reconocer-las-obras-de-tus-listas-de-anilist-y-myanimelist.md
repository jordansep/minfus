---
id: 2
type: story
title: "Reconocer las obras de tus listas de AniList y MyAnimeList"
parent: epic-reconocer-al-scrollear
covers: [E01-REQ-14, E01-REQ-15, E01-REQ-16, E01-REQ-17, E01-REQ-18, E01-REQ-19, E01-REQ-20, E01-REQ-21, E01-REQ-22, E01-REQ-23, E01-REQ-24, E01-REQ-25, E01-REQ-26]
okrs: []
invariants: [INV-1, INV-2, INV-4]
context:
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-reconocer-al-scrollear/epic-reconocer-al-scrollear.md
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-reconocer-al-scrollear/tickets/story-reconocer-tus-obras-en-cualquier-extension.md
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-leer-en-la-pagina-vinculada.md
after: [1]
refined: true
hitl: true
risk: medium
---

# Reconocer las obras de tus listas de AniList y MyAnimeList

## Description

Las obras que seguís en AniList o MyAnimeList y todavía no guardaste aparecen marcadas al explorar cualquier extensión, con el logo de su tracker y tu capítulo. Al agregarlas quedan vinculadas a esos trackers y leídas hasta donde vas. Una persona prueba en su celular con el APK del CI.

## Requirements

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

## Invariants & Boundaries

- Binding invariants: `INV-1` (sin pedidos al scrollear), `INV-2` (almacenamiento propio), `INV-4` (nada específico de una extensión).
- Must not change: tocar una obra al explorar sigue abriendo su ficha.
- Must not change: las marcas de las obras de tu biblioteca y de las páginas vinculadas.
- Must not change: elegir la categoría y el aviso de duplicados de Mihon al agregar una obra.
- Must not change: agregar una obra sin marca sigue igual, sin vincularla a ningún tracker.
- Must not change: la base de datos de Mihon no suma tablas ni migraciones.
- Must not change: cada texto nuevo va en castellano y en inglés, y cada ícono lleva una descripción para lectores de pantalla.
- Out: importar tus listas de una vez, otros trackers y el estado de publicación (3.1).

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E01-REQ-14, E01-REQ-16 | Una obra en curso en tu AniList, capítulo 57, que no está en la biblioteca | Aparece con el logo de AniList y 57 en las dos grillas, la lista y la búsqueda global | Test unitario y prueba en el celular |
| E01-REQ-15 | Obras planeada, en curso, releyendo, abandonada, completada y pausada | Se marcan todas menos la pausada | Test unitario |
| E01-REQ-16 | Una planeada sin capítulos leídos | El logo solo, sin capítulo | Test unitario |
| E01-REQ-17, E01-REQ-18 | La misma obra en las dos listas con títulos distintos, AniList en 57 y MyAnimeList en 55 | El ícono de "en seguimiento" con 57 | Test unitario y prueba en el celular |
| E01-REQ-19, E01-REQ-23 | Mantener apretada una obra marcada con 57 | Queda en la biblioteca, vinculada a los trackers donde la seguís y leída hasta el 57 | Test unitario y prueba en el celular |
| E01-REQ-19 | Agregarla desde el botón de biblioteca de su ficha | Lo mismo | Prueba en el celular |
| E01-REQ-19 | Tocar la portada marcada | Se abre la ficha; no se agrega nada | Prueba en el celular |
| E01-REQ-20, INV-1 | Abrir la app y después scrollear una extensión | Los pedidos a los trackers salen al abrir; al scrollear no sale ninguno | Test unitario y revisión del código |
| E01-REQ-20 | Una lista de más obras que las que entran en un pedido | Se marcan también las últimas | Test unitario |
| E01-REQ-21 | El título coincide con una obra de tu biblioteca y con una de tus listas | La marca de tu biblioteca | Test unitario |
| E01-REQ-22 | Un título solo parecido a uno de tus listas | La incógnita; al agregarla pregunta "¿Es «X»?" | Test unitario y prueba en el celular |
| E01-REQ-22 | Responder Sí; responder No | Con Sí queda vinculada a los trackers; con No se agrega sin ninguno | Test unitario y prueba en el celular |
| E01-REQ-15, E01-REQ-16 | Pausada en AniList y en curso en MyAnimeList | El logo de MyAnimeList solo | Test unitario |
| E01-REQ-25 | AniList en 57 y MyAnimeList en 55; agregarla sin leer nada | MyAnimeList sigue en 55 | Test unitario |
| E01-REQ-24 | Vas por el 57 y la página llega al 12 | No marca capítulos y avisa 12 y 57 | Test unitario y prueba en el celular |
| E01-REQ-25 | Agregar una obra abandonada en el 57, con nota | En tu lista de la web sigue abandonada, en 57 y con su nota | Test unitario y prueba en el celular |
| E01-REQ-26 | Abrir la app sin conexión, o con la sesión de MyAnimeList vencida | Se marcan las obras de la última lista guardada | Test unitario y prueba en el celular |
| INV-2 | `./gradlew check` | Pasa, sin migraciones nuevas | CI y `./gradlew check` |

Verify: Una obra que está en tu AniList y no en la biblioteca aparece en una extensión con el logo de AniList y tu capítulo; al mantenerla apretada queda en la biblioteca, vinculada a AniList y con tu progreso.

## References

- parent — _bmad-output/initiative-obras-vinculadas/tickets/epic-reconocer-al-scrollear/epic-reconocer-al-scrollear.md, section Requirements
- sibling — _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-leer-en-la-pagina-vinculada.md, section Requirements
- brief — _bmad-output/initiative-obras-vinculadas/brief-obras-vinculadas/brief-obras-vinculadas.md, section Solución

## Notes

- Decision: 2026-12-22 — una obra de tus listas se agrega manteniendo apretada la portada o con el botón de biblioteca de su ficha; tocar sigue abriéndola. Reemplaza el toque en el cartel del brief, por ser un ícono muy chico (elección del dueño).
- Decision: 2026-12-22 — en la historia 2, la marca de tu biblioteca le gana a la de tus listas; una dudosa lleva la incógnita y se pregunta antes de vincularla; al agregar se marca hasta tu progreso, sin cambiar tus listas; sin respuesta o sin sesión vale la última lista guardada (aprobado por el dueño).
- Decision: 2026-12-22 — si respondés No a "¿Es «X»?", la obra se agrega igual, sin vincularla a los trackers (supuesto confirmado por el dueño).
- Decision: 2026-12-22 — si una obra está pausada en una lista y activa en la otra, se marca solo con el logo de la activa (supuesto confirmado por el dueño).
- Decision: 2026-12-22 — si un tracker va más atrás que el otro, agregar la obra no lo sube; se pone al día cuando leés (supuesto confirmado por el dueño).
- Open question: cómo se ve el ícono de "en seguimiento"; se resuelve en el plan, con los íconos de Mihon.
