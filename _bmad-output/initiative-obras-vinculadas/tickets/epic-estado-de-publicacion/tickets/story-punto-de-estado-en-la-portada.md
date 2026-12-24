---
id: 2
type: story
title: "Punto de estado en la portada"
parent: epic-estado-de-publicacion
covers: [E03-REQ-09, E03-REQ-10, E03-REQ-11, E03-REQ-12, E03-REQ-13, E03-REQ-14]
okrs: []
invariants: [INV-2, INV-5]
context:
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-estado-de-publicacion/epic-estado-de-publicacion.md
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-estado-de-publicacion/tickets/story-estado-de-publicacion-en-la-ficha.md
after: [1]
refined: true
hitl: true
risk: low
---

# Punto de estado en la portada

## Description

En la biblioteca, un punto chico en la portada marca las obras finalizadas que leíste del todo, las que están en hiatus y las canceladas, según AniList y MyAnimeList. Usa el estado que ya guarda la 3.1 y tu capítulo en los trackers, sin pedidos nuevos. Una persona prueba en su celular con el APK del CI.

## Requirements

- **E03-REQ-09 — Punto de En hiatus y de Cancelada:** CUANDO los trackers informan que una obra de tu biblioteca está en hiatus o cancelada, según las mismas reglas de la ficha (E03-REQ-03 a 05 y 07), Minfus deberá mostrar el punto de ese estado en su portada, vayas por el capítulo que vayas.
- **E03-REQ-10 — Punto de Finalizada:** CUANDO los trackers informan que una obra de tu biblioteca terminó y en AniList o en MyAnimeList tu capítulo llega al total que informa ese mismo tracker, Minfus deberá mostrar el punto de Finalizada. Un tracker que no informa el total no cuenta para esto, y los capítulos que tiene la extensión, tampoco. Una obra terminada que estás releyendo en un tracker cuenta como leída.
- **E03-REQ-11 — Sin punto:** SI los trackers informan estados distintos, ninguno informa el estado, la obra no está en tus listas, está en curso o sin publicar, o terminó y no la leíste toda, ENTONCES la portada no deberá llevar punto, diga lo que diga la extensión.
- **E03-REQ-12 — Lugar del punto:** Minfus deberá mostrar el punto en las cuatro vistas de la biblioteca: abajo a la izquierda sobre la portada en la grilla cómoda, en la de solo portadas y en la lista, y arriba del título, a la izquierda, en la grilla compacta.
- **E03-REQ-13 — Punto reconocible:** el punto deberá ser verde para Finalizada, ámbar para En hiatus y rojo para Cancelada, con un borde fino que lo separe de cualquier portada, y el lector de pantalla deberá decir el estado.
- **E03-REQ-14 — Punto al día:** CUANDO cambia tu capítulo en un tracker o llega un estado nuevo con tus listas, Minfus deberá actualizar el punto sin que reinicies la app.

## Invariants & Boundaries

- Binding invariants: `INV-2` (almacenamiento propio), `INV-5` (no cambia tus listas).
- Must not change: abrir o recorrer la biblioteca no manda ningún pedido a los trackers.
- Must not change: la biblioteca se recorre con la misma fluidez, también con cientos de obras.
- Must not change: el botón «Continuar leyendo», los carteles de arriba (descargados, sin leer, idioma) y la selección de obras siguen en su lugar y responden igual.
- Must not change: una portada sin punto se ve igual que hoy, sin espacio reservado.
- Must not change: el orden, los filtros y las estadísticas de la biblioteca, y lo que muestra la ficha.
- Must not change: cada texto nuevo va en castellano y en inglés.
- Must not change: la base de datos de Mihon no suma tablas ni migraciones.
- Out: el punto al explorar, en la búsqueda global, en el historial y en novedades.
- Out: filtrar u ordenar por este estado, y un ajuste para apagar el punto.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E03-REQ-09 | Los dos trackers la dan en hiatus, o solo uno informa el estado; vas por el capítulo 3 | Punto de En hiatus | Test unitario y prueba en el celular |
| E03-REQ-09 | Cancelada en los dos, sin capítulos leídos; cancelada y leída hasta el total | Punto de Cancelada en los dos casos | Test unitario |
| E03-REQ-09 | En hiatus, y pausada en tu lista | Punto de En hiatus | Test unitario |
| E03-REQ-10 | Terminada, total 100, tu capítulo 100 en el tracker | Punto de Finalizada | Test unitario y prueba en el celular |
| E03-REQ-10 | Terminada en los dos; AniList 100 de 100 y MyAnimeList 80 de 102 | Punto de Finalizada | Test unitario |
| E03-REQ-10 | Terminada en los dos; AniList 100 sin total y MyAnimeList 80 de 100 | Sin punto: tu capítulo de un tracker no se compara con el total del otro | Test unitario |
| E03-REQ-10 | Terminada, y el tracker no informa el total (o informa 0) | Sin punto | Test unitario |
| E03-REQ-10 | Terminada, total 100, tu capítulo 80; leíste los 80 que tiene la extensión | Sin punto | Test unitario |
| E03-REQ-10 | Tu capítulo pasa el total (101 de 100) | Punto de Finalizada | Test unitario |
| E03-REQ-10 | Terminada, releyéndola en el tracker por el capítulo 5 de 100 | Punto de Finalizada | Test unitario |
| E03-REQ-11 | AniList en hiatus y MyAnimeList en curso; AniList terminada, leída hasta el total, y MyAnimeList en curso | Sin punto en los dos casos | Test unitario |
| E03-REQ-11 | En curso y leída hasta el último capítulo; sin publicar | Sin punto | Test unitario |
| E03-REQ-11 | Fuera de tus listas, o sin trackers vinculados; la extensión la da cancelada | Sin punto | Test unitario |
| E03-REQ-12 | Una obra con punto en las cuatro vistas, con «Continuar leyendo» prendido y apagado | El punto en el lugar de cada vista, sin tapar el título ni el botón | Prueba en emulador y en el celular |
| E03-REQ-12 | Grilla compacta con un título de dos líneas, letra grande y el máximo de columnas | Se ven el punto, el título y el botón | Prueba en emulador |
| E03-REQ-13 | Los tres puntos sobre una portada clara, una oscura y una del mismo color; tema claro y oscuro; obra seleccionada | El punto se distingue siempre | Prueba en emulador |
| E03-REQ-13 | Recorrer la biblioteca con el lector de pantalla | Dice «Finalizada», «En hiatus» o «Cancelada» junto con el título | Prueba en emulador |
| E03-REQ-14 | Leer el último capítulo de una obra terminada, con el tracker conectado, y volver a la biblioteca | Punto de Finalizada, sin actualizar la biblioteca ni reiniciar | Test unitario y prueba en el celular |
| E03-REQ-14 | Actualizar la biblioteca cuando una obra pasó de hiatus a en curso | El punto desaparece | Test unitario |
| E03-REQ-09, E03-REQ-14 | Abrir la biblioteca sin conexión | Los puntos del último estado guardado | Prueba en emulador |
| INV-5 | Abrir y recorrer la biblioteca | Ningún pedido a AniList ni a MyAnimeList por el punto | Revisión del código |
| INV-2 | `./gradlew check` | Pasa, sin migraciones nuevas | CI y `./gradlew check` |

Verify: Una obra terminada con todos sus capítulos leídos según el tracker lleva el punto de Finalizada; una en hiatus lleva el suyo; una con los trackers en desacuerdo no lleva punto.

## References

- parent — _bmad-output/initiative-obras-vinculadas/tickets/epic-estado-de-publicacion/epic-estado-de-publicacion.md, section Requirements
- sibling — _bmad-output/initiative-obras-vinculadas/tickets/epic-estado-de-publicacion/tickets/story-estado-de-publicacion-en-la-ficha.md, section Requirements
- brief — _bmad-output/initiative-obras-vinculadas/brief-obras-vinculadas/brief-obras-vinculadas.md, section Solución

## Notes

- Decision: 2026-12-23 — reglas de la historia aprobadas por el dueño; están en las Notes de la épica.
- Decision: 2026-12-23 — una obra terminada que estás releyendo conserva el punto de Finalizada, aunque el tracker vuelva a contar desde el principio, porque ya la leíste toda (supuesto confirmado por el dueño).
- Tu capítulo está en dos lugares: el tracker vinculado a la obra, que cambia apenas leés, y tus listas guardadas, que cambian cuando se vuelven a pedir. Para E03-REQ-14 vale el primero; el de la lista se usa solo para un tracker que la obra no tiene vinculado.
- Los componentes de la portada se comparten con las pantallas de explorar: el punto no tiene que aparecer ahí.
- La historia usa los datos de la 1.2 y la 3.1, que ya están en `main` sin una prueba anotada en el celular del dueño.
