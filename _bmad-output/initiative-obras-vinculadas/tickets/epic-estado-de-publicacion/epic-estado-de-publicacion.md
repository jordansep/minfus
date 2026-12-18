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

## Done when

- La ficha muestra el estado de los trackers, y una obra que pasa a hiatus se actualiza sola con la actualización de la biblioteca.
- Si AniList y MyAnimeList no coinciden, la ficha dice qué informa cada uno y la portada no lleva punto.
- La portada lleva el punto de Finalizada solo cuando leíste todos los capítulos según el total del tracker, y el de En hiatus o Cancelada según el tracker.
- Tus listas en los trackers no cambian por el estado de Minfus (INV-5), y la base de Mihon no suma migraciones (INV-2).

## Boundaries

- Non-goal: el estado de la traducción o de la extensión; es el de la obra original.
- Touch point: el pedido de títulos a los trackers — el estado llega en el mismo pedido; owner: epic-reconocer-al-scrollear.

## References

- parent — _bmad-output/initiative-obras-vinculadas/initiative-obras-vinculadas.md, section Capabilities
- brief — _bmad-output/initiative-obras-vinculadas/brief-obras-vinculadas/brief-obras-vinculadas.md, section Solución

## Notes

- Open question: dónde va el punto de estado en la vista de lista. Bloquea la historia 2.
