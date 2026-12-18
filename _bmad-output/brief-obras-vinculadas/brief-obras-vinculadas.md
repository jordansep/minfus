---
title: "Obras vinculadas entre extensiones"
template: brief
label: "Product Brief"
version: 1.4.0
status: draft
created: "2026-12-18"
updated: "2026-12-18"
sources:
  - data/src/main/sqldelight/tachiyomi/data/manga.sq
  - app/src/main/java/eu/kanade/tachiyomi/ui/browse/source/browse/BrowseSourceViewModel.kt
  - app/src/main/java/mihon/domain/migration/usecases/MigrateMangaUseCase.kt
  - source-api/src/main/kotlin/eu/kanade/tachiyomi/source/model/SManga.kt
  - https://github.com/jobobby04/TachiyomiSY (README)
  - https://github.com/komikku-app/komikku (README)
---

# Obras vinculadas entre extensiones

## Resumen
<!-- open -->

## Problema

En Mihon, la biblioteca y el seguimiento están atados a una página, no a la obra. Cada obra guardada es una entrada de una extensión puntual: la misma obra en AsuraScans y en MangaKakalot son dos entradas distintas para la app.

Eso duele cuando la página donde leés se atrasa. Si Asura no tiene los capítulos nuevos y entrás a MangaKakalot, ninguna de tus 80 obras aparece como "en biblioteca" ni con tu progreso de AniList. Hay que buscarlas y abrirlas una por una.

Lo que Mihon ofrece hoy no lo resuelve:

- **El aviso de duplicados** solo salta al *agregar* una obra, comparando el título o el ID del tracker ([manga.sq](../../data/src/main/sqldelight/tachiyomi/data/manga.sq)). Mirar una extensión no dispara nada.
- **La migración masiva** busca tus obras en otra página y copia capítulos leídos, categorías y seguimiento ([MigrateMangaUseCase.kt](../../app/src/main/java/mihon/domain/migration/usecases/MigrateMangaUseCase.kt)). Pero es manual, y "Copiar" duplica la obra mientras que "Migrar" la saca de la página original.

## Solución

Minfus reconoce tus obras mientras scrolleás cualquier extensión y las vincula a la entrada que ya tenés, sin crear duplicados.

```mermaid
flowchart LR
  B[Tus obras en biblioteca] --> I[Índice local de títulos]
  A[Títulos de AniList] --> I
  S[Obras visibles al scrollear una extensión] --> C{¿Coincide con el índice?}
  I --> C
  C -- exacto --> F[Cartel: en tu biblioteca, con tu progreso]
  C -- parecido --> P[Cartel: posible, se confirma al abrir]
  C -- no --> N[Nada cambia]
```

- **Índice de títulos.** Minfus junta, para cada obra de la biblioteca, el título con el que la guardaste, los títulos alternativos que informó su extensión y los títulos de AniList (romaji, inglés, original y sinónimos). A AniList se le pide todo en una consulta y queda guardado en el teléfono.
- **Reconocer al scrollear.** Cada obra que la extensión muestra se compara contra ese índice local. Solo las que están en pantalla, sin ningún pedido extra a la página.
- **Carteles.** Coincidencia exacta (sin importar mayúsculas ni signos): "en tu biblioteca" con tu progreso. Parecida: "posible", que se confirma al abrir la obra, con el ID de AniList si la extensión lo informa.
- **Vincular, sin duplicados.** La obra reconocida queda unida a tu entrada de biblioteca. Sigue siendo una sola obra, que ahora conoce dos páginas.
- **Al abrirla en la página nueva** seguís desde donde ibas, y lo que leas actualiza tu entrada y AniList. [ASSUMPTION: el progreso se cruza por número de capítulo entre las dos páginas.]

## Qué lo hace distinto

- **Contra Mihon:** Mihon solo avisa al agregar, y unir dos páginas exige migrar a mano, duplicando o reemplazando. Minfus reconoce sin que hagas nada y no duplica.
- **Contra TachiyomiSY y Komikku:** según sus README, permiten *unir* entradas de varias páginas, pero a mano. Ninguno reconoce la obra mientras scrolleás.
- **Contra "hacerlo a mano":** con 80 obras, encontrar tus obras en una página nueva pasa de buscarlas una por una a verlas marcadas al pasar.
- **No castiga a la página:** al comparar solo lo que ya está en pantalla, no hay búsquedas extra que puedan disparar bloqueos.

## Para quién es

El dueño de Minfus: lee unas 80 obras, las sigue en AniList y salta de extensión cuando la suya se atrasa. Lo ideal para él: abrir MangaKakalot, ver de entrada cuáles de sus obras están ahí y en qué capítulo iba, y seguir leyendo sin buscar nada.

## Criterios de éxito
<!-- open -->

## Alcance
<!-- open -->

## Visión
<!-- open -->

## Preguntas abiertas

- **Títulos alternativos de las extensiones:** ¿AsuraScans y MangaKakalot informan títulos alternativos y el ID de AniList (campos nuevos de tachiyomix 1.7, [SManga.kt](../../source-api/src/main/kotlin/eu/kanade/tachiyomi/source/model/SManga.kt))? Si no, el índice depende sobre todo de AniList.
- **Dónde guardar los vínculos:** fuera de la base de datos de Mihon, para no chocar con sus cambios de base en cada actualización. [ASSUMPTION: un almacenamiento propio de Minfus alcanza; lo decide la arquitectura.]
