---
title: 'Leer un capítulo recalcula toda la biblioteca'
type: bugfix
ticket: '1'
created: '2026-12-25'
status: in-progress
baseline_revision: '7eb7b508c58aca009e3aa714a0508f9f882742a1'
route: full
route_source: auto
risk: medium
review: ''
review_source: ''
lenses_ran: []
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
- [ ] Medición previa -- con la versión de prueba de la rama `claude/medir-indice-de-titulos`; los resultados van a `Implementation Notes` -- BUG-01 y BUG-08
- [ ] `MangaRepository.kt`, `MangaRepositoryImpl.kt` -- agregar `getFavoritesAsFlow()` -- lectura que avisa cambios solo de las obras
- [ ] `GetFavorites.kt` -- agregar `subscribe()` -- la interfaz llega a los datos por el interactor
- [ ] `TitleIndex.kt` -- usar `GetFavorites` en lugar de `GetLibraryManga` -- BUG-02 y BUG-03
- [ ] `QueryExtension.kt` -- `subscribeToListEvery`: espacia las lecturas y conserva la última -- pedido del dueño
- [ ] `LibraryQueriesTest.kt`, `TitleIndexTest.kt` -- cuentan consultas con una base simulada y cubren la matriz -- BUG-07
- [ ] `CHANGELOG.md` -- una entrada en palabras simples
- [ ] Medición posterior -- mismos recorridos y mismo estado de compilación -- BUG-06

**Acceptance Criteria:**
- Given las pruebas nuevas, when corren contra el código anterior, then fallan; con el arreglo, pasan.
- Given una biblioteca con obras repetidas o de título parecido, when se compara el índice anterior con el nuevo, then marcas, vínculos y duplicados son iguales.
- Given el mismo celular y estado de compilación, when se repiten los dos recorridos, then el procesador no supera la medición previa.

## Implementation Notes

## Plan Change Log

## Review Triage Log

## Design Notes

En una base sintética en la PC (SQLite 3.50.4), `library` y `getFavorites` devolvieron las obras en el mismo orden.

## Verification

**Commands:**
- `./gradlew check` -- expected: termina sin errores ni avisos nuevos

**Manual checks:**
- Agregar una obra y buscarla en otra extensión: la marca aparece sin reiniciar la app.
