---
title: "Prototipo: reconocer tus obras al scrollear cualquier extensión"
template: prototype-plan
version: 1.3.0
status: draft
created: "2026-12-18"
updated: "2026-12-18"
sources:
  - ../brief-obras-vinculadas/brief-obras-vinculadas.md
---

# Prototipo: reconocer tus obras al scrollear cualquier extensión

Prototipo de la épica [Obras vinculadas entre extensiones](../epic-obras-vinculadas.md), a partir del [brief](../brief-obras-vinculadas/brief-obras-vinculadas.md). Sirve para aprender si la idea funciona. No hace falta que este código sea el que quede en la app.

## Pedido y objetivo

**Qué se construye.** Los puntos 1 y 2 del alcance del brief, y nada más:

1. **Índice local de títulos** de cada obra de la biblioteca. Junta el título con el que la guardaste, los títulos alternativos que informó su extensión, y los títulos de AniList y MyAnimeList (romaji, inglés, original y sinónimos).
2. **Cartel al scrollear o buscar en cualquier extensión.** Cada obra que aparece en pantalla se compara con el índice.
   - Si coincide exacto, lleva el cartel "En tu biblioteca", con tu capítulo según el tracker.
   - Si se parece, lleva el cartel "¿Posible?".
   - No se vincula nada, no se toca el progreso y no hay copia de seguridad.

**La pregunta que tiene que responder.** El título con el que una extensión muestra una obra en su lista, ¿coincide con alguno de los nombres que ya tenemos guardados de esa obra? Y eso, ¿pasa en extensiones distintas, no solo en AsuraScans y MangaKakalot?

**Se observa sin decidir.** ¿Las páginas numeran los capítulos igual que AniList? Se compara a mano en algunas obras marcadas, porque el prototipo no toca el progreso.

**El resultado que hace abandonar la idea** (decidido antes de construir): el cartel "En tu biblioteca" marca mal aunque sea una obra, es decir, una que no es la tuya. Un "¿Posible?" equivocado no cuenta, porque se confirma al abrir la obra.

## Tiempo

Una sesión de construcción y una tarde de prueba con tus extensiones. Si el tiempo se acaba, se prueba con lo que haya y se decide igual.

## Dónde se construye

- **Repo:** [minfus](https://github.com/jordansep/minfus), en la rama nueva `claude/prototipo-reconocimiento`.
- **Base de la rama:** `claude/brief-obras-vinculadas`, así el plan y BMad viajan con el código.
- Si el arreglo del CI (rama `claude/ci-private-repo`, PR #2) todavía no está en `main`, se trae a esta rama. Sin ese arreglo, el CI se frena en Dependency Review antes de compilar.

## Plataforma y tecnología

- **App:** Android, Kotlin y Jetpack Compose, dentro del código de Mihon que ya tiene el fork.
- **Sin Android SDK en este entorno.** El entorno de construcción no tiene SDK y no llega a `dl.google.com`, así que acá no se puede compilar ni correr `./gradlew check`.
- **Qué compila y prueba:** el CI de GitHub ([build.yml](../../../.github/workflows/build.yml)). Corre con cada PR, revisa el formato, corre los tests y deja el APK `app-arm64-v8a-release.apk` como artefacto para instalar en tu celular.
  - El último build de `main` pasó, así que el fork con el cambio de marca compila.
- **Cómo se construye:** se abre un PR en borrador desde la rama del prototipo y se lee el resultado del CI hasta que pase.

## Lo que ya es cierto en el código

Verificado leyendo el código:

- **Cómo carga la lista una extensión.** La lista llega en páginas de 25 ([BrowseSourceViewModel.kt](../../../app/src/main/java/eu/kanade/tachiyomi/ui/browse/source/browse/BrowseSourceViewModel.kt), `mangaPagerFlowFlow`). Cada obra se cruza con la base local por URL y extensión, así que solo reconoce la misma obra de la misma página.
- **El cartel actual.** Es `InLibraryBadge` ([BrowseBadges.kt](../../../app/src/main/java/eu/kanade/presentation/browse/components/BrowseBadges.kt)) y se dibuja en cuatro lugares:
  - [BrowseSourceCompactGrid.kt](../../../app/src/main/java/eu/kanade/presentation/browse/components/BrowseSourceCompactGrid.kt)
  - [BrowseSourceComfortableGrid.kt](../../../app/src/main/java/eu/kanade/presentation/browse/components/BrowseSourceComfortableGrid.kt)
  - [BrowseSourceList.kt](../../../app/src/main/java/eu/kanade/presentation/browse/components/BrowseSourceList.kt)
  - la búsqueda global, en [GlobalSearchCardRow.kt](../../../app/src/main/java/eu/kanade/presentation/browse/components/GlobalSearchCardRow.kt)
- **Solo se dibuja lo que está en pantalla.** Las grillas de Compose crean los elementos visibles, así que comparar al dibujar ya cumple con "solo lo visible".
- **Títulos alternativos de la extensión.** Se guardan en la columna `remote_alt_titles` de la tabla `manga` ([manga.sq](../../../data/src/main/sqldelight/tachiyomi/data/manga.sq)). Vienen de tachiyomix 1.7, y muchas extensiones todavía no los informan.
- **Títulos de los trackers.** La tabla `manga_track` ([manga_track.sq](../../../data/src/main/sqldelight/tachiyomi/data/manga_track.sq)) guarda el ID remoto, el capítulo leído y **un solo** título por tracker.
  - AniList guarda solo `userPreferred` ([AnilistUtils.kt](../../../app/src/main/java/eu/kanade/tachiyomi/data/track/anilist/AnilistUtils.kt)).
  - A MyAnimeList no se le piden los títulos alternativos ([MyAnimeListApi.kt](../../../app/src/main/java/eu/kanade/tachiyomi/data/track/myanimelist/MyAnimeListApi.kt)).
  - Los demás títulos hay que pedirlos aparte por ID.
- **Última migración de la base de Mihon:** `22.sqm`. El prototipo no agrega ninguna.

## Opciones a comparar
<!-- settled out: se prueba una sola forma de reconocer; los dos carteles ya muestran qué tan bien anda lo exacto frente a lo parecido -->

## Cómo se ve

- **Cartel firme:** "En tu biblioteca · cap. 57". Mismo lugar y forma que el cartel actual, con otro color, para distinguirlo de "está en tu biblioteca desde esta misma página".
- **Cartel posible:** "¿Posible?", con un estilo más suave (contorno o color tenue).
- **Lo que vas a recorrer:** la lista popular, la de recientes y la búsqueda de cada extensión, en grilla y en lista. [ASSUMPTION: la búsqueda global entra si es el mismo cambio de una línea; si no, queda afuera.]

## Prueba

- **Antes de probar:** instalar el APK del CI. Minfus es una app aparte de Mihon, así que hay que restaurar en Minfus una copia de seguridad de Mihon (las ~80 obras con sus trackers) e iniciar sesión en AniList y MyAnimeList.
  - Al iniciar sesión, Android puede preguntar con qué app abrir el regreso: elegí Minfus.
- **Extensiones:** AsuraScans, MangaKakalot, MangaDex y RavenScans. Son las de la prueba; el código no sabe nada de ninguna en particular.
- **Qué anotás en cada extensión, en las primeras dos o tres pantallas:**
  - cuántas obras tuyas ves;
  - cuántas quedaron marcadas, firmes y "¿Posible?";
  - cualquier marca firme equivocada, con el nombre de la obra (una sola alcanza para abandonar la idea);
  - si notás alguna espera o tirón al scrollear.
- **Capítulos:** abrir unas cinco obras marcadas y comparar su último capítulo con AniList. Solo se anota.
- **Quién prueba:** vos, en tu celular.

## Decisiones

- **Nada específico de una extensión.** Solo se usa lo que da la API común de todas: título, URL y extensión. Así funciona entre cualquiera.
- **No hay migraciones ni tablas nuevas en la base de Mihon.** Los títulos de los trackers se guardan en un archivo propio de Minfus en el celular, para no chocar con Mihon en cada actualización.
- **El índice se arma antes de abrir la extensión.** Se construye en memoria al iniciar la app y cuando cambia la biblioteca.
  - Comparar es buscar en ese índice, sin pedidos a la página ni a los trackers mientras scrolleás.
  - Si el índice todavía no está listo, simplemente no hay cartel.
- **El cartel firme no puede equivocarse,** porque una sola marca firme mal hace abandonar la idea. Ante cualquier duda, sale "¿Posible?".
  - Firme solo con coincidencia exacta, ignorando mayúsculas, acentos, signos y espacios repetidos.
  - Firme solo si ese título pertenece a una única obra de tu biblioteca. Si dos obras comparten un título, sale "¿Posible?".
  - [ASSUMPTION: los títulos muy cortos o siglas, de menos de 5 caracteres (como "ORV"), solo dan "¿Posible?".]
- [ASSUMPTION: "¿Posible?" sale cuando los títulos comparten casi todas las palabras (90% o más), o cuando uno contiene al otro y tiene tres palabras o más.]
- **A cada tracker se le pide una sola vez por obra, y queda guardado.**
  - AniList permite pedir hasta 50 obras por consulta, así que tus 80 obras son 2 consultas.
  - MyAnimeList es un pedido por obra, con tu sesión.
- **Se toca lo mínimo de Mihon.** El código nuevo va en su propio paquete. De Mihon solo cambian las llamadas al cartel y el registro del índice.
  - [ASSUMPTION: la opción "ocultar las que ya están en la biblioteca" no cambia y sigue mirando solo la misma página.]

## Construcción

Esto es un prototipo. Con tu visto bueno, se construye de forma autónoma con `bmad-build-auto`, parando lo menos posible.

**Puede simular o saltear:**
- Textos escritos directamente en castellano, sin traducciones.
- Sin pantalla de ajustes.
- El índice se rearma en cada inicio.
- Sin tests nuevos, salvo uno de cómo se normalizan y comparan los títulos. Ese test cubre las reglas del cartel firme: títulos compartidos y siglas cortas.

**No puede saltear:**
- Que el CI pase completo: formato, tests y build.
- Que no haya migraciones en la base de Mihon.

**Revisión:** [ASSUMPTION: `quick`, porque puede terminar siendo la base de la versión real].

## Resultado
<!-- settled out: el prototipo todavía no se corrió; se escribe con una actualización después de probarlo -->
