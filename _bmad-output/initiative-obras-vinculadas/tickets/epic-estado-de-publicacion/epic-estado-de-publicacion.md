---
type: epic
title: "Estado de publicación"
parent: initiative-obras-vinculadas
covers: [CAP-3]
okrs: []
invariants: [INV-2]
sources:
  - _bmad-output/initiative-obras-vinculadas/initiative-obras-vinculadas.md
  - _bmad-output/initiative-obras-vinculadas/brief-obras-vinculadas/brief-obras-vinculadas.md
companions: []
after: []
refined: false
risk: low
---

# Estado de publicación

## Description

La ficha de cada obra muestra si la obra original está en curso, en hiatus, terminada o cancelada según AniList y MyAnimeList, y avisa si no coinciden. Un punto chico en la portada marca las obras finalizadas que leíste del todo, las que están en hiatus y las canceladas. Cubre los puntos 10 y 11 del [brief](../../brief-obras-vinculadas/brief-obras-vinculadas.md).

## Outcome

El dueño sabe de un vistazo cuáles de sus obras terminó del todo, cuáles están en pausa y cuáles se cancelaron, sin depender de lo que informa la extensión.

## Invariants

- **INV-2 — Almacenamiento propio:** heredado de la iniciativa.
- **INV-5 — Estado propio:** el estado de Minfus no deberá cambiar tus listas en AniList ni en MyAnimeList.

## Requirements

- **E03-REQ-01 — Estado de los trackers en la ficha:** CUANDO AniList o MyAnimeList informa el estado de publicación de una obra, Minfus deberá mostrarlo en su ficha, en el lugar del estado de la extensión: En curso, En hiatus, Terminada, Cancelada o Próximamente.
- **E03-REQ-02 — Trackers en desacuerdo:** SI AniList y MyAnimeList informan estados distintos, ENTONCES la ficha deberá mostrar en ese lugar qué informa cada uno, con el nombre del tracker.
- **E03-REQ-03 — Un solo tracker:** SI solo uno de los dos informa el estado, ENTONCES la ficha deberá mostrar ese estado, sin aviso.
- **E03-REQ-04 — Sin dato de los trackers:** SI la obra no está en ninguna de tus listas, o ningún tracker informa su estado, ENTONCES la ficha deberá mostrar el estado de la extensión, aunque la obra tenga un tracker vinculado. Una obra guardada está en tus listas por el ID de su tracker vinculado, directo o por E01-REQ-18, nunca solo por su título.
- **E03-REQ-05 — Qué obras:** Minfus deberá mostrar el estado de los trackers en la ficha de las obras de tu biblioteca, de sus páginas vinculadas y de las obras de tus listas con marca firme. El estado de una lista cuenta aunque la obra esté pausada en ella, y si tu obra está vinculada a un tracker, de ese tracker vale el de la obra vinculada.
- **E03-REQ-06 — Estado al día:** CUANDO se actualiza la biblioteca, a mano o sola con la app cerrada, además de al abrir la app y al iniciar sesión, Minfus deberá volver a pedir tus listas completas y actualizar el estado de todas sus obras, también el de las que la actualización saltea.
- **E03-REQ-07 — Último estado guardado:** SI un tracker no responde, responde a medias o no hay sesión, ENTONCES Minfus deberá usar el último estado guardado de ese tracker, y la actualización de la biblioteca deberá seguir igual.
- **E03-REQ-08 — Página de otra obra:** SI una página tiene la marca firme de una obra de tus listas, pero lo que informa no coincide con ella según E01-REQ-28, ENTONCES la ficha deberá mostrar el estado de la extensión.
- **E03-REQ-09 — Punto de En hiatus y de Cancelada:** CUANDO los trackers informan que una obra de tu biblioteca está en hiatus o cancelada, según las mismas reglas de la ficha (E03-REQ-03 a 05 y 07), Minfus deberá mostrar el punto de ese estado en su portada, vayas por el capítulo que vayas.
- **E03-REQ-10 — Punto de Finalizada:** CUANDO los trackers informan que una obra de tu biblioteca terminó y en AniList o en MyAnimeList tu capítulo llega al total que informa ese mismo tracker, Minfus deberá mostrar el punto de Finalizada. Un tracker que no informa el total no cuenta para esto, y los capítulos que tiene la extensión, tampoco. Una obra terminada que estás releyendo en un tracker cuenta como leída.
- **E03-REQ-11 — Sin punto:** SI los trackers informan estados distintos, ninguno informa el estado, la obra no está en tus listas, está en curso o sin publicar, o terminó y no la leíste toda, ENTONCES la portada no deberá llevar punto, diga lo que diga la extensión.
- **E03-REQ-12 — Lugar del punto:** Minfus deberá mostrar el punto en las cuatro vistas de la biblioteca: abajo a la izquierda sobre la portada en la grilla cómoda, en la de solo portadas y en la lista, y arriba del título, a la izquierda, en la grilla compacta.
- **E03-REQ-13 — Punto reconocible:** el punto deberá ser verde para Finalizada, ámbar para En hiatus y rojo para Cancelada, con un borde fino que lo separe de cualquier portada, y el lector de pantalla deberá decir el estado.
- **E03-REQ-14 — Punto al día:** CUANDO cambia tu capítulo en un tracker o llega un estado nuevo con tus listas, Minfus deberá actualizar el punto sin que reinicies la app.

## Story Coverage Matrix

| Story | Chunky Vertical Slice | Requirements Covered | Binding Invariants | OKRs Moved |
| --- | --- | --- | --- | --- |
| **S1** | La ficha muestra el estado que informan tus trackers y se pone al día con la biblioteca | E03-REQ-01 a E03-REQ-08 | INV-2, INV-5 | — |
| **S2** | La biblioteca marca con un punto las obras finalizadas que leíste del todo, las que están en hiatus y las canceladas | E03-REQ-09 a E03-REQ-14 | INV-2, INV-5 | — |

## Done when

- La ficha muestra el estado de los trackers, y una obra que pasa a hiatus se actualiza sola con la actualización de la biblioteca.
- Si AniList y MyAnimeList no coinciden, la ficha dice qué informa cada uno y la portada no lleva punto.
- La portada lleva el punto de Finalizada solo cuando leíste todos los capítulos según el total del tracker, y el de En hiatus o Cancelada según el tracker.
- Tus listas en los trackers no cambian por el estado de Minfus (INV-5), y la base de Mihon no suma migraciones (INV-2).

## Boundaries

- Non-goal: el estado de la traducción o de la extensión; es el de la obra original.
- Non-goal: que el estado de los trackers cambie qué obras saltea Mihon al actualizar, o sus filtros y estadísticas.
- Touch point: el pedido de tus listas a los trackers — el estado llega en ese pedido; owner: epic-reconocer-al-scrollear.

## References

- parent — _bmad-output/initiative-obras-vinculadas/initiative-obras-vinculadas.md, section Capabilities
- brief — _bmad-output/initiative-obras-vinculadas/brief-obras-vinculadas/brief-obras-vinculadas.md, section Solución

## Notes

- Decision: 2026-12-23 — en la historia 2, en la vista de lista el punto va sobre la portada, abajo a la izquierda; se ve solo en la biblioteca; alcanza con completar el total de un tracker, porque los dos pueden numerar distinto; una obra fuera de tus listas no lleva punto (aprobado por el dueño).
- Decision: 2026-12-24 — en la grilla compacta el punto va siempre arriba del título, a la izquierda, y no al lado como decía el brief: al lado no entraba con el botón «Continuar leyendo» en portadas angostas, y cambiaba de lugar de una obra a otra (elección del dueño).
- Decision: 2026-12-23 — la épica se detalla historia por historia; las líneas de la historia 2 se suman al llegar a ella.
- Decision: 2026-12-23 — el estado llega con tus listas completas y no con los títulos, como decía el brief: los títulos se piden una sola vez y, en MyAnimeList, obra por obra. Una obra que no está en tus listas muestra el estado de la extensión (aprobado por el dueño).
- Decision: 2026-12-23 — en la historia 1, el estado reemplaza al de la extensión en su renglón; con un solo tracker vale ese; sin respuesta vale el último guardado; se ve también en las páginas vinculadas y en las obras de tus listas con marca firme; una sin publicar dice Próximamente (aprobado por el dueño).
- Decision: 2026-12-23 — tras el control de la historia 1: una página que informa otro ID u otro autor, y una obra guardada que solo comparte el título con una de tus listas, muestran el estado de la extensión (elección del dueño). E03-REQ-08 y las precisiones de 04, 05 y 06 salen de ese control.
