---
title: "Obras vinculadas entre extensiones"
template: brief
label: "Product Brief"
version: 1.12.0
status: final
created: "2026-12-18"
updated: "2026-12-18"
sources:
  - data/src/main/sqldelight/tachiyomi/data/manga.sq
  - app/src/main/java/eu/kanade/tachiyomi/ui/browse/source/browse/BrowseSourceViewModel.kt
  - app/src/main/java/mihon/domain/migration/usecases/MigrateMangaUseCase.kt
  - source-api/src/main/kotlin/eu/kanade/tachiyomi/source/model/SManga.kt
  - app/src/main/java/eu/kanade/domain/track/interactor/SyncChapterProgressWithTrack.kt
  - https://github.com/jobobby04/TachiyomiSY (README)
  - https://github.com/komikku-app/komikku (README)
---

# Obras vinculadas entre extensiones

## Resumen

En Minfus, tu biblioteca deja de estar atada a una sola página. Cuando la extensión donde leés se atrasa y entrás a otra, tus obras aparecen marcadas mientras scrolleás, con el capítulo en el que ibas. No hay que buscarlas una por una ni migrarlas.

Para lograrlo, Minfus guarda en el teléfono todos los nombres conocidos de cada obra: el tuyo, los de la extensión y los de AniList y MyAnimeList. Con eso compara solo lo que ya está en pantalla, sin pedidos extra a la página. La obra reconocida se vincula a tu entrada, sin duplicados, y tu progreso sale de AniList y MyAnimeList, no de la página. Desde ahí, la biblioteca también busca capítulos nuevos en las páginas vinculadas y "seguir leyendo" te lleva a la que va más adelantada. Si ya tenés alguna obra guardada dos veces, Minfus te ofrece unirlas. Y las obras que seguís en AniList o MyAnimeList pero todavía no agregaste a Minfus también aparecen marcadas, listas para sumarlas a la biblioteca con un toque. Además, cada obra muestra si está en curso, en hiatus o terminada según AniList y MyAnimeList, y un punto discreto en la portada te avisa cuáles terminaste del todo, cuáles están en pausa y cuáles se cancelaron.

Ni Mihon ni sus forks hacen esto: todos piden unir o migrar a mano. La versión 1 está lograda si, al entrar a una extensión, tus obras de la primera pantalla ya vienen marcadas sin esperar.

## Problema

En Mihon, la biblioteca y el seguimiento están atados a una página, no a la obra. Cada obra guardada es una entrada de una extensión puntual: la misma obra en AsuraScans y en MangaKakalot son dos entradas distintas para la app.

Eso duele cuando la página donde leés se atrasa. Si Asura no tiene los capítulos nuevos y entrás a MangaKakalot, ninguna de tus 80 obras aparece como "en biblioteca" ni con tu progreso de AniList o MyAnimeList. Hay que buscarlas y abrirlas una por una.

Lo que Mihon ofrece hoy no lo resuelve:

- **El aviso de duplicados** solo salta al *agregar* una obra, comparando el título o el ID del tracker ([manga.sq](../../../data/src/main/sqldelight/tachiyomi/data/manga.sq)). Mirar una extensión no dispara nada.
- **La migración masiva** busca tus obras en otra página y copia capítulos leídos, categorías y seguimiento ([MigrateMangaUseCase.kt](../../../app/src/main/java/mihon/domain/migration/usecases/MigrateMangaUseCase.kt)). Pero es manual, y "Copiar" duplica la obra mientras que "Migrar" la saca de la página original.

## Solución

Minfus reconoce tus obras mientras scrolleás cualquier extensión y las vincula a la entrada que ya tenés, sin crear duplicados.

```mermaid
flowchart LR
  B[Tus obras en biblioteca] --> I[Índice local de títulos]
  A[Títulos de AniList y MyAnimeList] --> I
  L[Tus listas de AniList y MyAnimeList] --> I
  S[Obras visibles al scrollear una extensión] --> C{¿Coincide con el índice?}
  I --> C
  C -- exacto, en tu biblioteca --> F[Cartel: en tu biblioteca, con tu progreso]
  C -- exacto, solo en tus trackers --> T[Cartel: en tu AniList, en tu MyAnimeList o en seguimiento; se agrega con un toque]
  C -- parecido --> P[Cartel: posible, se confirma al abrir]
  C -- no --> N[Nada cambia]
```

- **Índice de títulos.** Minfus junta, para cada obra de la biblioteca, el título con el que la guardaste, los títulos alternativos que informó su extensión y los títulos de AniList y MyAnimeList (romaji, inglés, original y sinónimos). A cada tracker se le pide una vez y queda guardado en el teléfono.
- **Reconocer al scrollear.** Cada obra que la extensión muestra se compara contra ese índice local. Solo las que están en pantalla, sin ningún pedido extra a la página.
- **Carteles.** Coincidencia exacta (sin importar mayúsculas ni signos): "en tu biblioteca" con tu progreso. Parecida: "posible", que se confirma al abrir la obra, con el ID de AniList o MyAnimeList si la extensión lo informa.

  Para no sobrecargar la portada, los carteles son íconos. Los firmes llevan un ícono para cada tipo, con tu capítulo al lado: uno para "en tu biblioteca", los logos de AniList y MyAnimeList para "en tu AniList" y "en tu MyAnimeList" (Mihon ya los tiene), y uno para "en seguimiento". El "posible" es un ícono de incógnita.
- **Vincular, sin duplicados.** La obra reconocida queda unida a tu entrada de biblioteca. Sigue siendo una sola obra, que ahora conoce dos páginas. Los vínculos se guardan en el celular, en un almacenamiento propio de Minfus, separado de la base de datos de Mihon, para no chocar con sus cambios en cada actualización.
- **Progreso desde los trackers.** El capítulo en el que vas sale de AniList y MyAnimeList, no de otra página. Al abrir la obra en la página nueva, Minfus marca leídos los capítulos hasta ese número y seguís desde ahí. Lo que leas actualiza tu entrada y los dos trackers. Si AniList y MyAnimeList no coinciden, vale el mayor y Minfus actualiza el otro.

  Mihon ya hace esto, pero solo con los servidores propios (Komga, Kavita, Suwayomi): marca leídos hasta el número del tracker y se queda con el mayor entre el tracker y la app ([SyncChapterProgressWithTrack.kt](../../../app/src/main/java/eu/kanade/domain/track/interactor/SyncChapterProgressWithTrack.kt)). Minfus lo extiende a AniList y MyAnimeList para las obras vinculadas.
- **Tus listas de AniList y MyAnimeList, aunque la obra no esté en Minfus.** El índice también suma los títulos de las obras de tus listas que todavía no tenés en la biblioteca. Si una aparece al scrollear, lleva un ícono con tu capítulo:
  - el logo de AniList o el de MyAnimeList, si la seguís en una sola de las dos;
  - el ícono de "en seguimiento", si la seguís en las dos. Minfus sabe que es la misma obra porque AniList informa el ID de MyAnimeList de cada obra.

  Se marcan las obras que en tus listas están como planeadas, en curso, abandonadas o completadas. "Releyendo", que solo tiene AniList, cuenta como en curso. Las que están en pausa, no.

  Al tocar el cartel, la obra se agrega a la biblioteca desde esa extensión, ya vinculada a los trackers donde la seguís y con tu progreso. Las listas se piden al abrir la app y quedan guardadas, así que no suman pedidos a la página.
- **Estado de publicación desde los trackers.** La ficha de la obra muestra si está en curso, en hiatus, terminada o cancelada según AniList y MyAnimeList, no según la extensión, que muchas veces no lo informa o lo tiene viejo. El estado llega en el mismo pedido que los títulos y se vuelve a pedir con cada actualización de la biblioteca, así una obra que pasa a hiatus o termina se actualiza sola. Es el estado de la obra original, no el de la traducción.

  Si AniList y MyAnimeList no coinciden, la ficha muestra un aviso con lo que dice cada uno, por ejemplo "AniList la da en hiatus y MyAnimeList, en curso". El aviso se ve solo al entrar a la obra, no en la portada, que no lleva punto hasta que los dos coincidan.

  Mihon ya lee ese estado, pero solo lo muestra al buscar la obra en el tracker para vincularla, y no lo guarda ([TrackerSearch.kt](../../../app/src/main/java/eu/kanade/presentation/track/TrackerSearch.kt)).
- **Un punto de estado en la portada.** Minfus le da a cada obra un estado propio, que se ve como un punto chico abajo a la izquierda de la portada: visible, pero sin tapar nada. Va a la izquierda porque abajo a la derecha Mihon pone el botón "Continuar leyendo". En la grilla compacta, donde el título va sobre la portada, el punto va al lado del título.
  - **Finalizada:** la obra original terminó y leíste todos sus capítulos. "Todos" se cuenta con el total de capítulos del tracker, que Mihon ya guarda, y no con los que tiene la extensión. Así, una traducción atrasada no marca la obra antes de tiempo. Si el tracker no informa el total, no se marca.
  - **En hiatus:** el tracker informa que la obra está en hiatus, vayas por el capítulo que vayas.
  - **Cancelada:** el tracker informa que la obra se canceló o se discontinuó.

  Es un estado de Minfus: no cambia tus listas en los trackers. Mihon ya pasa la obra a "Completado" en el tracker cuando leés el último capítulo.

## Qué lo hace distinto

- **Contra Mihon:** Mihon solo avisa al agregar, y unir dos páginas exige migrar a mano, duplicando o reemplazando. Minfus reconoce sin que hagas nada y no duplica.
- **Contra TachiyomiSY y Komikku:** según sus README, permiten *unir* entradas de varias páginas, pero a mano. Ninguno reconoce la obra mientras scrolleás.
- **Contra "hacerlo a mano":** con 80 obras, encontrar tus obras en una página nueva pasa de buscarlas una por una a verlas marcadas al pasar.
- **No castiga a la página:** al comparar solo lo que ya está en pantalla, no hay búsquedas extra que puedan disparar bloqueos.

## Para quién es

El dueño de Minfus: lee unas 80 obras, las sigue en AniList y MyAnimeList, y salta de extensión cuando la suya se atrasa. Lo ideal para él: abrir MangaKakalot, ver de entrada cuáles de sus obras están ahí y en qué capítulo iba, y seguir leyendo sin buscar nada.

## Criterios de éxito

- **Marcadas sin esperar:** al entrar a una extensión, las obras de tu biblioteca que aparecen en la primera pantalla ya vienen marcadas en el mismo momento en que carga la lista, sin una espera extra.

Eso fija dos condiciones de diseño: el índice de títulos tiene que estar armado *antes* de abrir la extensión, y la comparación tiene que ser local, sin pedidos a la página ni a los trackers mientras scrolleás.

## Alcance

**La versión 1 incluye:**

1. **Índice de títulos** de cada obra de la biblioteca: tu título, los alternativos de la extensión y los de AniList y MyAnimeList, guardados en el teléfono.
2. **Reconocer al scrollear o buscar** en cualquier extensión, con cartel firme o "posible".
3. **Vincular sin duplicados:** la obra reconocida se une a tu entrada. Las "posibles" se confirman antes de unirse.
4. **Leer en la página vinculada** desde el capítulo que marcan AniList y MyAnimeList. Lo que leas actualiza tu entrada y los dos trackers.
5. **Capítulos nuevos en las páginas vinculadas:** la actualización de la biblioteca también revisa las páginas vinculadas y te avisa ("hay 3 más en MangaKakalot").
6. **"Seguir leyendo" elige la página más adelantada** entre las vinculadas.
7. **Unir los duplicados que ya tenés:** si la biblioteca ya tiene la misma obra guardada desde dos páginas, Minfus lo detecta y te ofrece unirlas en una sola entrada vinculada. Queda como principal la que tiene más capítulos. Lo de la otra entrada no se pierde: sus descargas se quedan con la página donde se descargaron, y las categorías y notas pasan a ser de la obra, no de cada página, así que quedan las de las dos entradas. Si las dos tienen notas, se juntan. Mihon ya encuentra esos pares por título o por ID de tracker ([manga.sq](../../../data/src/main/sqldelight/tachiyomi/data/manga.sq)).
8. **Vínculos en la copia de seguridad:** la copia de seguridad incluye los vínculos, así que sobreviven a un cambio de celular o una reinstalación.
9. **Tus listas de AniList y MyAnimeList al scrollear:** las obras de tus listas que no están en la biblioteca también se marcan, siempre con tu capítulo: con el logo de AniList o de MyAnimeList si están en una sola, y con el ícono de "en seguimiento" si están en las dos. Se marcan las planeadas, en curso ("releyendo" incluido), abandonadas y completadas; las que están en pausa, no. Con un toque se agregan desde esa extensión, ya vinculadas a esos trackers y con tu progreso. Usa el mismo índice y la misma comparación que el punto 2, así que se construye después de la prueba del prototipo.
10. **Estado de publicación en la obra:** la ficha muestra el estado que informan AniList y MyAnimeList (en curso, en hiatus, terminada o cancelada), y se actualiza con cada actualización de la biblioteca. Si no coinciden, la ficha avisa qué dice cada uno, y la portada no lleva punto hasta que coincidan.
11. **Punto de estado en la portada:** un punto chico abajo a la izquierda (en la grilla compacta, al lado del título) marca las obras "Finalizada" (la original terminó y leíste todos sus capítulos, según el total del tracker), "En hiatus" y "Cancelada".
12. **Íconos en lugar de texto en los carteles:** biblioteca, AniList, MyAnimeList y "en seguimiento" se muestran como íconos, con tu capítulo al lado, y "posible" como un ícono de incógnita.

**Queda afuera:**

- Revisar una extensión entera buscando tus obras. Solo se compara lo que aparece en pantalla.
- Migrar o copiar obras, que ya existe en Mihon y sigue igual.
- Importar tus listas de AniList o MyAnimeList de una vez. Habría que buscar cada obra en una extensión, un pedido por obra, y eso puede disparar bloqueos. Las obras de tus listas se agregan a medida que aparecen al scrollear.
- Otros trackers, además de AniList y MyAnimeList.

## Preguntas abiertas

- **Títulos alternativos de las extensiones:** ¿AsuraScans y MangaKakalot informan títulos alternativos y el ID de AniList (campos nuevos de tachiyomix 1.7, [SManga.kt](../../../source-api/src/main/kotlin/eu/kanade/tachiyomi/source/model/SManga.kt))? Si no, el índice depende sobre todo de AniList y MyAnimeList.
- **Pedidos al actualizar la biblioteca:** revisar las páginas vinculadas suma pedidos por cada vínculo durante la actualización. Hay que ver si conviene limitarlo, por ejemplo solo cuando la página principal no trae capítulos nuevos.
- **Numeración de capítulos:** tomar el progreso de los trackers evita comparar una página contra otra, pero cada página igual tiene que numerar como AniList y MyAnimeList. Falta definir qué pasa con las páginas que reinician la numeración por temporada o usan otra, y cómo elegir "la más adelantada" en ese caso.
- **El punto en la vista de lista:** en las grillas ya está definido (abajo a la izquierda, o al lado del título en la compacta). Falta definir dónde va en la vista de lista ([CommonMangaItem.kt](../../../app/src/main/java/eu/kanade/presentation/library/components/CommonMangaItem.kt)).
- **Copia de seguridad compatible con Mihon:** sumar los vínculos a la copia sin que deje de abrirse en Mihon, ni una copia de Mihon en Minfus ([BackupOptions.kt](../../../app/src/main/java/eu/kanade/tachiyomi/data/backup/create/BackupOptions.kt)). Lo define la arquitectura.
