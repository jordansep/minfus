---
id: 1
type: story
title: "Reconocer tus obras en cualquier extensión"
parent: epic-reconocer-al-scrollear
covers: [E01-REQ-01, E01-REQ-02, E01-REQ-03, E01-REQ-04, E01-REQ-05, E01-REQ-06, E01-REQ-07, E01-REQ-08, E01-REQ-09, E01-REQ-10, E01-REQ-11, E01-REQ-12, E01-REQ-13]
okrs: [OKR-1, OKR-2]
invariants: [INV-1, INV-2, INV-4]
context:
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-reconocer-al-scrollear/epic-reconocer-al-scrollear.md
  - _bmad-output/initiative-obras-vinculadas/prototype-plan-reconocimiento/prototype-plan-reconocimiento.md
  - _bmad-output/initiative-obras-vinculadas/plan-prototipo-reconocimiento.md
after: []
refined: true
hitl: true
risk: medium
---

# Reconocer tus obras en cualquier extensión

## Description

Al explorar, buscar o en la búsqueda global de cualquier extensión, tus obras guardadas desde otra página aparecen con el ícono de biblioteca y tu capítulo, o con el ícono de incógnita si la coincidencia es dudosa. Pasa el prototipo a la versión real: sin textos fijos en castellano, con los carteles como íconos (punto 12 del brief) y con el índice en el almacenamiento propio de Minfus. Una persona prueba en su celular con el APK del CI.

## Requirements

- **E01-REQ-01 — Índice de títulos:** Minfus deberá indexar el título guardado, los alternativos de la extensión y los de AniList y MyAnimeList de cada obra.
- **E01-REQ-02 — Títulos de los trackers:** el índice deberá incluir romaji, inglés, original y sinónimos de AniList, y los alternativos de MyAnimeList.
- **E01-REQ-03 — Un pedido por obra:** Minfus deberá pedir los títulos de cada obra a cada tracker una vez y guardarlos en el teléfono.
- **E01-REQ-04 (OKR-1) — Índice antes de abrir:** CUANDO la app arranca, Minfus deberá armar el índice con los títulos guardados, sin esperar a los trackers.
- **E01-REQ-05 — Índice al día:** CUANDO la biblioteca o sus trackers cambian, Minfus deberá actualizar el índice.
- **E01-REQ-06 — Comparar lo que se ve:** CUANDO una extensión muestra una obra al explorar, buscar o en la búsqueda global, Minfus deberá comparar su título con el índice.
- **E01-REQ-07 — Marca firme:** CUANDO el título coincide con el de una sola obra, ignorando mayúsculas, acentos, signos y espacios, Minfus deberá mostrar el ícono de biblioteca.
- **E01-REQ-08 (OKR-2) — Firme conservadora:** SI el título coincidente es de más de una obra o tiene menos de 5 caracteres, ENTONCES Minfus deberá marcarla posible.
- **E01-REQ-09 — Marca posible:** CUANDO el título comparte el 90% de sus palabras con uno indexado, o contiene uno de tres palabras o más, Minfus deberá marcarla posible.
- **E01-REQ-10 — Ícono de posible:** Minfus deberá mostrar la marca posible con un ícono de incógnita.
- **E01-REQ-11 — Tu capítulo:** CUANDO Minfus marca una obra firme, la marca deberá mostrar el capítulo más alto leído entre AniList y MyAnimeList.
- **E01-REQ-12 — Sin capítulo:** SI ningún tracker de la obra tiene capítulos leídos, ENTONCES la marca firme deberá mostrarse sin capítulo.
- **E01-REQ-13 — Tracker caído:** SI un pedido a un tracker falla o no hay sesión, ENTONCES Minfus deberá armar el índice con lo guardado y reintentar al próximo arranque.
- **Textos traducibles:** cada texto nuevo deberá salir de los recursos de idioma de la app, sin textos fijos en el código.
- **Descripción para lectores de pantalla:** cada ícono de marca deberá tener una descripción que un lector de pantalla pueda leer.

## Invariants & Boundaries

- Binding invariants: `INV-1` (sin pedidos al scrollear), `INV-2` (almacenamiento propio), `INV-4` (nada específico de una extensión).
- Must not change: el cartel de Mihon para las obras guardadas desde esa misma extensión, ni la opción de ocultarlas.
- Must not change: la base de datos de Mihon; no suma tablas ni migraciones.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E01-REQ-07 | "Solo Leveling!" contra una obra con el alternativo "solo leveling" | Marca firme de esa obra | Test unitario |
| E01-REQ-07 | "Lúcifer: El Regreso" contra "lucifer el regreso" | Marca firme | Test unitario |
| E01-REQ-08 | Dos obras comparten "the hero"; "ORV" de una sola obra | Posible en los dos casos, nunca firme | Test unitario |
| E01-REQ-09 | Mismas palabras en otro orden; "The Beginning After the End Official" contra "the beginning after the end" | Posible | Test unitario |
| E01-REQ-09 | "Solo Leveling Ragnarok" contra "solo leveling" (dos palabras); "Unrelated", "" y "!!!" | Sin marca | Test unitario |
| E01-REQ-11, E01-REQ-12 | AniList en 57 y MyAnimeList en 55.5; obra sin capítulos leídos | Capítulo 57; sin capítulo | Test unitario |
| E01-REQ-07, E01-REQ-10 | Obra firme y obra posible en la grilla, la grilla compacta, la lista y la búsqueda global | Ícono de biblioteca con el capítulo; ícono de incógnita | Prueba en el celular |
| E01-REQ-04 (OKR-1), INV-1 | Abrir una extensión después de arrancar la app | Las marcas aparecen con la lista, sin espera ni tirones | Prueba en el celular |
| E01-REQ-13 | Sin conexión o sin sesión en MyAnimeList | Marcas con los títulos guardados; al iniciar sesión se suman los que faltaban | Prueba en el celular |
| Textos traducibles | Celular en castellano y en inglés | Ningún texto de Minfus queda fijo en un idioma | Prueba en el celular y revisión del código |
| INV-2 | `./gradlew check` | Pasa, sin migraciones nuevas | CI y `./gradlew check` |

Verify: con la biblioteca restaurada y sesión en AniList y MyAnimeList, la primera pantalla de MangaKakalot muestra tus obras de AsuraScans con el ícono de biblioteca y tu capítulo apenas carga la lista.

## References

- parent — _bmad-output/initiative-obras-vinculadas/tickets/epic-reconocer-al-scrollear/epic-reconocer-al-scrollear.md, section Requirements
- prototype-plan — _bmad-output/initiative-obras-vinculadas/prototype-plan-reconocimiento/prototype-plan-reconocimiento.md, section Cómo se ve
- plan — _bmad-output/initiative-obras-vinculadas/plan-prototipo-reconocimiento.md, section I/O & Edge-Case Matrix

## Notes

- Assumption: el ícono de biblioteca es el mismo que Mihon usa para las obras de esa misma página, en otro color y con el capítulo al lado, como el cartel del prototipo.
- Assumption: el ícono de incógnita es el de ayuda de Mihon (un signo de pregunta en un círculo).
- Assumption: el capítulo se muestra con el texto de capítulo abreviado que Mihon ya tiene traducido; si no hay uno que sirva, se suma uno nuevo en inglés y queda sin traducir hasta Weblate.
- Assumption: una obra guardada dos veces en la biblioteca solo da "posible" hasta que E02 una los duplicados (hallazgo bajo de la segunda revisión del prototipo).
