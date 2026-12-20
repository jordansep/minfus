---
id: 2
type: story
title: "Leer en la página vinculada"
parent: epic-vincular-y-leer
covers: [E02-REQ-20, E02-REQ-21, E02-REQ-22, E02-REQ-23, E02-REQ-24]
okrs: []
invariants: [INV-2, INV-3]
context:
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/epic-vincular-y-leer.md
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-vincular-una-obra-reconocida.md
after: [1]
refined: true
hitl: true
risk: high
---

# Leer en la página vinculada

## Description

Al abrir una página vinculada, sus capítulos hasta tu progreso ya están leídos. Tu progreso es el mayor entre AniList, MyAnimeList y tu entrada de biblioteca. Lo que leés ahí sube los dos trackers y marca tu entrada, así que seguís en otra página sin perder el lugar. Una persona prueba en su celular con el APK del CI.

## Requirements

- **E02-REQ-20 — Tu progreso al abrir:** CUANDO abrís una página vinculada, Minfus deberá marcar leídos sus capítulos hasta tu progreso, el mayor entre AniList, MyAnimeList y tu entrada.
- **E02-REQ-21 — Progreso desparejo:** SI AniList, MyAnimeList y tu entrada marcan capítulos distintos, ENTONCES Minfus deberá subir los trackers que van atrás hasta tu progreso.
- **E02-REQ-22 — Leer en la vinculada:** CUANDO leés un capítulo en una página vinculada, Minfus deberá subir tu progreso en AniList y MyAnimeList y marcar leídos en tu entrada los capítulos hasta ese número.
- **E02-REQ-23 — Numeración distinta:** SI el capítulo más alto de una página vinculada es menor que tu progreso, ENTONCES Minfus no deberá marcar sus capítulos y deberá avisar hasta qué capítulo llega la página y por cuál vas.
- **E02-REQ-24 — Tracker sin respuesta:** SI un tracker no responde al abrir una página vinculada, ENTONCES Minfus deberá usar el último progreso guardado de ese tracker.
- **Textos en dos idiomas:** el aviso de numeración distinta deberá estar en inglés y en castellano en los textos propios de Minfus.

## Invariants & Boundaries

- Binding invariants: `INV-2` (almacenamiento propio), `INV-3` (sin duplicados).
- Must not change: los capítulos ya leídos siguen leídos, y el progreso de un tracker nunca baja, aunque releas uno anterior.
- Must not change: en modo incógnito, la página vinculada no guarda nada, como en Mihon: ni marca sus capítulos al abrirla, ni marca tu entrada o los trackers al leer.
- Must not change: con la actualización automática de trackers apagada, Minfus no escribe en los trackers, ni al abrir ni al leer; sí marca la página y tu entrada.
- Must not change: leer en tu propia entrada y en las páginas que no están vinculadas funciona como en Mihon.
- Must not change: no se suman pedidos al scrollear ni al buscar (INV-1); el pedido a los trackers es al abrir la página vinculada.
- Must not change: la base de datos de Mihon; no suma tablas ni migraciones, y la página vinculada no pasa a la biblioteca ni recibe trackers propios.
- Out: avisar capítulos nuevos de las páginas vinculadas y que "seguir leyendo" elija la más adelantada, que es la historia 2.3.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E02-REQ-20, E02-REQ-21 | AniList en el 57 y MyAnimeList en el 55; abrir la página vinculada | Capítulos hasta el 57 leídos; MyAnimeList pasa al 57 | Test unitario y prueba en el celular |
| E02-REQ-20 | Tu entrada sin trackers, leída hasta el 30; abrir la página vinculada | Capítulos hasta el 30 leídos | Test unitario y prueba en el celular |
| E02-REQ-20, E02-REQ-21 | Tu entrada leída hasta el 60 y los dos trackers en el 57 | Capítulos hasta el 60 leídos; AniList y MyAnimeList pasan al 60 | Test unitario y prueba en el celular |
| E02-REQ-20 | Leer el 59 en tu entrada y volver a abrir la página vinculada | Ahora también el 59 está leído | Prueba en el celular |
| E02-REQ-22 | Leer el 58 en la página vinculada | AniList, MyAnimeList y tu entrada quedan en el 58; en tu entrada, los capítulos hasta el 58 están leídos | Prueba en el celular |
| E02-REQ-23 | Página vinculada que llega hasta el 50, con tu progreso en el 57 | Ningún capítulo se marca; aviso con el 50 y el 57 | Test unitario y prueba en el celular |
| E02-REQ-24 | Con la red andando y un tracker que no responde, abrir la página vinculada | Se marca hasta el último progreso guardado, sin error | Test unitario y prueba en el celular |
| Boundaries | Releer el 40 en la página vinculada | Los trackers siguen en el 58 y nada se desmarca | Prueba en el celular |
| Boundaries | Modo incógnito en esa extensión; abrir la página vinculada y leer el 59 | No se marca nada ni cambian tu entrada ni los trackers | Prueba en el celular |
| Boundaries | Actualización automática de trackers apagada; abrir con trackers desparejos y leer | La página y tu entrada se marcan; los trackers no cambian | Prueba en el celular |
| INV-2, INV-3 | Todo el recorrido | La biblioteca sigue con una sola entrada; no hay migraciones nuevas | `./gradlew check` y prueba en el celular |

Verify: Con AniList en el 57 y MyAnimeList en el 55, al abrir la página vinculada los capítulos hasta el 57 están leídos; leer el 58 lo sube en tu entrada y en los dos trackers.

## References

- parent — _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/epic-vincular-y-leer.md, section Requirements
- sibling — _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-vincular-una-obra-reconocida.md, section Requirements
- brief — _bmad-output/initiative-obras-vinculadas/brief-obras-vinculadas/brief-obras-vinculadas.md, section Solución (Progreso desde los trackers)

## Notes

- Decision: 2026-12-20 — el progreso es el mayor entre AniList, MyAnimeList y tu entrada, y sin trackers vale el de tu entrada; se marca cada vez que abrís la página vinculada; leer ahí también marca tu entrada (elecciones del dueño).
- Decision: 2026-12-20 — si el capítulo más alto de la página es menor que tu progreso, no se marca nada y se avisa. Una página que solo está atrasada también cae ahí, porque el número no la distingue de una que reinicia por temporada (elección del dueño).
- Decision: 2026-12-20 — si un tracker no responde, se usa su último progreso guardado (E02-REQ-24); los capítulos sin número reconocido no se marcan ni cuentan para el capítulo más alto de la página, como en Mihon (supuestos confirmados por el dueño).
- Decision: 2026-12-20 — en incógnito no se guarda nada; con la actualización automática apagada no se escribe en los trackers; si tu entrada va más adelante, los trackers suben hasta ella (respuestas del dueño al control de la historia).
- Open question: dónde se muestra el aviso de E02-REQ-23 y si sale cada vez que abrís la página; se resuelve al construirla, siguiendo los avisos de 2.1.
- Check beyond criteria (risk high): antes y después del recorrido, comparar en la web de AniList y de MyAnimeList el capítulo de la obra; solo tiene que haber subido, nunca bajado.
