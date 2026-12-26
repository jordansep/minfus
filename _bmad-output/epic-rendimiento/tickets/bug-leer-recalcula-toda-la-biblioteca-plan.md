---
title: 'Leer un capítulo recalcula toda la biblioteca'
type: bugfix
ticket: '1'
created: '2026-12-25'
status: in-review
baseline_revision: '7eb7b508c58aca009e3aa714a0508f9f882742a1'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Cada vez que se guarda el avance de lectura o un capítulo nuevo, el índice de títulos vuelve a ejecutar la consulta de toda la biblioteca, aunque descarta los conteos que esa consulta calcula.

**Approach:** El índice se suscribe a una consulta que lee solo las obras guardadas, sin capítulos ni historial. Lo que reconoce no cambia. Además, los cambios seguidos en la base comparten una sola lectura de la biblioteca, para la pantalla que la muestra.

## Boundaries & Constraints

**Always:** Medir antes de cambiar el comportamiento (BUG-01). Mismas obras y en el mismo orden que hoy: ante un título ambiguo gana la primera. El índice sigue al día sin reiniciar la app.

**Decision (2026-12-25, el dueño):** La medición previa y la posterior se hacen con versiones de prueba firmadas por GitHub, desde un pull request descartable que no se mergea. Sus marcas cuentan la consulta.

**Decision (2026-12-26, el dueño):** Bajar al máximo las consultas repetidas de la biblioteca, también las de su pantalla, con una experiencia fluida. Se itera midiendo en el celular.

**Never:** Cambiar el esquema, agregar migraciones o tocar `libraryView.sq` (es el issue #26). Dejar marcas de medición en el código que se publica. Desinstalar la app del celular.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Leer | Se escribe en `chapter` o `history` | El índice no ejecuta ninguna consulta | No error expected |
| Actualizar | Se escribe en `chapter` y `manga` | El índice corre la consulta liviana; la pantalla junta los cambios seguidos en una lectura, y la última nunca se pierde | No error expected |
| Cambio aislado con la biblioteca a la vista | Una escritura después de un rato quieta | La pantalla se actualiza al instante | No error expected |
| Agregar o quitar una obra | Cambia `user_favorite_at` | El índice la suma o la saca | No error expected |
| Cambian títulos o trackers | Se escribe en `manga` o `manga_track` | El índice refleja el cambio | No error expected |

</frozen-after-approval>

## Code Map

- `app/src/main/java/minfus/linked/TitleIndex.kt` -- `start` se suscribe a `GetLibraryManga`; `toTrackedWorks` solo usa `libraryManga.manga` y su id. Es el único cambio de comportamiento.
- `domain/src/main/java/tachiyomi/domain/manga/interactor/GetFavorites.kt` -- tiene `await()` y `subscribe(sourceId)`; falta `subscribe()` para todas las obras.
- `domain/src/main/java/tachiyomi/domain/manga/repository/MangaRepository.kt` -- interfaz; `getFavorites()` no avisa cambios.
- `data/src/main/java/tachiyomi/data/manga/MangaRepositoryImpl.kt` -- reusar la consulta `getFavorites` con `subscribeToList()`, como `getFavoritesBySourceId`.
- `data/src/main/sqldelight/tachiyomi/data/manga.sq` -- `getFavorites` ya lee solo `manga`. No se toca. Ningún disparador escribe en `manga` al guardar capítulos.
- `app/src/main/java/minfus/linked/TitleMatcher.kt` -- `find` devuelve la primera obra: por eso importa el orden. No se toca.
- `scripts/perf/medir.py` -- X-07 lee 20 avances (3 vueltas; el ticket pide 5) y X-13 actualiza la biblioteca (1 vuelta).

## Tasks & Acceptance

**Execution:**
- [x] Medición previa -- con la versión de prueba de la rama `claude/medir-indice-de-titulos`; los resultados van a `Implementation Notes` -- BUG-01 y BUG-08
- [x] `MangaRepository.kt`, `MangaRepositoryImpl.kt` -- agregar `getFavoritesAsFlow()` -- lectura que avisa cambios solo de las obras
- [x] `GetFavorites.kt` -- agregar `subscribe()` -- la interfaz llega a los datos por el interactor
- [x] `TitleIndex.kt` -- usar `GetFavorites` en lugar de `GetLibraryManga` -- BUG-02 y BUG-03
- [x] `QueryExtension.kt` -- `subscribeToListEvery`: espacia las lecturas y conserva la última -- pedido del dueño
- [x] `LibraryQueriesTest.kt`, `TitleIndexTest.kt` -- cuentan consultas con una base simulada y cubren la matriz -- BUG-07
- [x] `CHANGELOG.md` -- una entrada en palabras simples
- [x] Medición posterior -- mismos recorridos y mismo estado de compilación -- BUG-06

**Acceptance Criteria:**
- Given las pruebas nuevas, when corren contra el código anterior, then fallan; con el arreglo, pasan.
- Given una biblioteca con obras repetidas o de título parecido, when se compara el índice anterior con el nuevo, then marcas, vínculos y duplicados son iguales.
- Given el mismo celular y estado de compilación, when se repiten los dos recorridos, then el procesador no supera la medición previa.

## Implementation Notes

Mediciones del 2026-12-26: moto g72 con Android 13, 131 obras, versiones de prueba del PR #44 precompiladas (`speed-profile`). «Consultas» son las lecturas completas de la biblioteca.

**Medición previa (BUG-01)**, mediana de 5 vueltas. Los conteos fueron iguales en las cinco.

| Recorrido | Consultas | Del índice | Procesador |
| --- | --- | --- | --- |
| Leer 20 páginas, 75 s | 3 | 3 | 15,3 s |
| Actualizar una categoría de 9 obras, 9 s | 10 | 5 | 3,3 s |

**Medición posterior (BUG-06)**, mediana de 5 vueltas:

| Variante | Consultas | Procesador | Cuadros tarde |
| --- | --- | --- | --- |
| Actualizar, como antes | 10 | 3,27 s | 2,2 % |
| Actualizar, índice arreglado | 5 | 2,83 s | 4,2 % |
| Con espera de 0,5 s (elegida) | 3 | 2,50 s | 4,3 % |
| Con espera de 1 s | 2 | 2,56 s | 4,4 % |
| Con espera de 2 s | 2 | 2,31 s | 4,4 % |
| Leer 20 páginas, arreglado | 0 | 14,8 s | 0 % |

La medición previa de la actualización dio 4,4 % de cuadros tarde: con unos 45 cuadros por vuelta, uno o dos cambian el porcentaje.

**Actualización de toda la biblioteca**, 2 vueltas por variante. La primera de «como antes» trajo capítulos nuevos (69 consultas, 26,3 s) y no se compara.

| Variante | Consultas | Procesador |
| --- | --- | --- |
| Como antes | 41 | 10,7 s |
| Espera de 0,5 s | 14 y 10 | 7,5 y 7,0 s |
| Espera de 1 s | 10 y 10 | 7,8 y 7,4 s |

- La lectura se midió con el interruptor en 1 s. La espera no influye: ahí la consulta no corre.
- `GetLibraryManga.subscribe` reintenta y registra los errores de lectura; `GetFavorites.subscribe` no. Se dejó así: esa protección es para los conteos nulos de la vista, y la consulta de trackers que el índice combina tampoco la tiene.
- Aparte: en la actualización chica corren unas 280 lecturas de una sola obra, que vienen de seguir las páginas vinculadas (`LinkedChapters`, `LinkStore`). Son livianas y no se midió cuánto pesan. No se tocaron.

## Plan Change Log

## Review Triage Log

**2026-12-26, revisión rápida por un agente sin contexto.** 0 high, 2 medium, 4 low, 0 false, 0 maybe-false.

| Hallazgo | Veredicto | Qué se hizo |
| --- | --- | --- |
| La novedad del `CHANGELOG` no traía cifras | low | Corregida, con las cifras y el celular |
| La novedad nombraba la lectura, donde la mejora no se nota | low | Quitada |
| Sin evidencia de que el orden de las obras sea el mismo (BUG-05) | medium | Comparadas las dos consultas con el esquema real en 60 bases sintéticas (SQLite 3.50.4): mismas filas y mismo orden. Con estadísticas de `ANALYZE`, que la app nunca genera, 6 de 60 cambian el orden, todas con 3 obras. El orden de antes tampoco estaba garantizado. No se comparó obra por obra en el celular |
| Falta agregar una obra y ver su marca en el celular (BUG-04), y ver un cambio aislado en la pantalla | medium | Probado el 2026-12-26 con la versión del PR #44 y la espera de 0,5 s: la marca apareció en otra extensión sin reiniciar, y la biblioteca se releyó 0,25 s después del toque. Una vez cada prueba |
| Las pruebas nuevas no compilan contra el código anterior (BUG-07) | low | Se repuso el comportamiento viejo en `MangaRepositoryImpl`: fallaron «saving chapters…» y «changes in a row…». Las otras dos describen lo que ya andaba |
| Ninguna prueba une el índice con la base que cuenta consultas | low | La prueba suma los trackers, la otra lectura del índice. `:app` no tiene SQLDelight para probarlos juntos |

## Design Notes

En una base sintética en la PC (SQLite 3.50.4), `library` y `getFavorites` devolvieron las obras en el mismo orden.

## Verification

**Commands:**
- `./gradlew check` -- expected: termina sin errores ni avisos nuevos

**Manual checks:**
- Agregar una obra y buscarla en otra extensión: la marca aparece sin reiniciar la app.
