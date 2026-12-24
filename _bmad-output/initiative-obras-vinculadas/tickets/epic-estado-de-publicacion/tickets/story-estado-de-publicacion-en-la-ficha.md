---
id: 1
type: story
title: "Estado de publicación en la ficha"
parent: epic-estado-de-publicacion
covers: [E03-REQ-01, E03-REQ-02, E03-REQ-03, E03-REQ-04, E03-REQ-05, E03-REQ-06, E03-REQ-07, E03-REQ-08]
okrs: []
invariants: [INV-2, INV-5]
context:
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-estado-de-publicacion/epic-estado-de-publicacion.md
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-reconocer-al-scrollear/tickets/story-reconocer-las-obras-de-tus-listas-de-anilist-y-myanimelist.md
after: ["1.2"]
refined: true
hitl: true
risk: low
---

# Estado de publicación en la ficha

## Description

La ficha de una obra muestra si la original está en curso, en hiatus, terminada, cancelada o sin publicar según AniList y MyAnimeList, y qué dice cada uno si no coinciden. El estado llega con tus listas y se pone al día con cada actualización de la biblioteca. Una persona prueba en su celular con el APK del CI.

## Requirements

- **E03-REQ-01 — Estado de los trackers en la ficha:** CUANDO AniList o MyAnimeList informa el estado de publicación de una obra, Minfus deberá mostrarlo en su ficha, en el lugar del estado de la extensión: En curso, En hiatus, Terminada, Cancelada o Próximamente.
- **E03-REQ-02 — Trackers en desacuerdo:** SI AniList y MyAnimeList informan estados distintos, ENTONCES la ficha deberá mostrar en ese lugar qué informa cada uno, con el nombre del tracker.
- **E03-REQ-03 — Un solo tracker:** SI solo uno de los dos informa el estado, ENTONCES la ficha deberá mostrar ese estado, sin aviso.
- **E03-REQ-04 — Sin dato de los trackers:** SI la obra no está en ninguna de tus listas, o ningún tracker informa su estado, ENTONCES la ficha deberá mostrar el estado de la extensión, aunque la obra tenga un tracker vinculado. Una obra guardada está en tus listas por el ID de su tracker vinculado, directo o por E01-REQ-18, nunca solo por su título.
- **E03-REQ-05 — Qué obras:** Minfus deberá mostrar el estado de los trackers en la ficha de las obras de tu biblioteca, de sus páginas vinculadas y de las obras de tus listas con marca firme. El estado de una lista cuenta aunque la obra esté pausada en ella, y si tu obra está vinculada a un tracker, de ese tracker vale el de la obra vinculada.
- **E03-REQ-06 — Estado al día:** CUANDO se actualiza la biblioteca, a mano o sola con la app cerrada, además de al abrir la app y al iniciar sesión, Minfus deberá volver a pedir tus listas completas y actualizar el estado de todas sus obras, también el de las que la actualización saltea.
- **E03-REQ-07 — Último estado guardado:** SI un tracker no responde, responde a medias o no hay sesión, ENTONCES Minfus deberá usar el último estado guardado de ese tracker, y la actualización de la biblioteca deberá seguir igual.
- **E03-REQ-08 — Página de otra obra:** SI una página tiene la marca firme de una obra de tus listas, pero lo que informa no coincide con ella según E01-REQ-28, ENTONCES la ficha deberá mostrar el estado de la extensión.

## Invariants & Boundaries

- Binding invariants: `INV-2` (almacenamiento propio), `INV-5` (no cambia tus listas).
- Must not change: al scrollear o buscar no sale ningún pedido a los trackers (`INV-1` de la iniciativa).
- Must not change: qué obras saltea Mihon al actualizar, y los filtros, las estadísticas y las copias de seguridad, que siguen usando el estado de la extensión.
- Must not change: las marcas de las obras de tus listas; una obra sin guardar y pausada en todas tus listas sigue sin marca. Las listas guardadas antes de esta versión, sin estado, siguen sirviendo.
- Must not change: una página con marca dudosa, o que rechazaste para tu obra y no lleva la marca firme de otra de tus listas, muestra el estado de la extensión.
- Must not change: cada texto nuevo va en castellano y en inglés.
- Must not change: la base de datos de Mihon no suma tablas ni migraciones.
- Out: el punto de estado en la portada (3.2) y otros trackers.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E03-REQ-01 | Los dos trackers la dan en hiatus y la extensión, en publicación | «En hiatus», una sola vez, con el ícono que Mihon usa para ese estado y sin el estado de la extensión | Test unitario y prueba en el celular |
| E03-REQ-01 | Cada estado que informa AniList y cada uno que informa MyAnimeList | En curso, En hiatus, Terminada, Cancelada o Próximamente, igual para los dos | Test unitario, y prueba en el celular con una obra en hiatus y una cancelada en MyAnimeList |
| E03-REQ-02 | AniList en hiatus y MyAnimeList en curso | «AniList: En hiatus · MyAnimeList: En curso», con un ícono neutro de aviso, completo en una pantalla angosta y con letra grande | Test unitario y prueba en el celular |
| E03-REQ-02, E03-REQ-05 | Tu obra vinculada a los dos trackers, que las listas no reconocen como la misma; estados distintos | Lo que informa cada uno | Test unitario |
| E03-REQ-03 | La obra está solo en tu lista de MyAnimeList; o uno de los dos no informa el estado de esa obra, o informa uno desconocido | El estado del otro, sin nombre de tracker; el resto de la lista se guarda igual | Test unitario |
| E03-REQ-04 | Obra vinculada a AniList que sacaste de tu lista | El estado de la extensión | Test unitario y prueba en el celular |
| E03-REQ-04 | Obra guardada sin trackers vinculados; otra igual, cuyo título está en tus listas | El estado de la extensión en los dos casos | Test unitario |
| E03-REQ-05 | La ficha de una página vinculada a tu obra | El mismo estado que la ficha de tu obra | Test unitario y prueba en el celular |
| E03-REQ-05 | Una obra de tus listas con marca firme que no guardaste; una pausada en tu lista que está en tu biblioteca | El estado de los trackers en los dos casos | Test unitario |
| E03-REQ-02, E03-REQ-05 | Sin guardar, pausada en AniList (en hiatus) y activa en MyAnimeList (en curso) | Lo que informa cada uno | Test unitario |
| E03-REQ-05 | Una página con marca dudosa; una que rechazaste y no coincide con otra obra de tus listas | El estado de la extensión | Test unitario |
| E03-REQ-05 | Una página que rechazaste para tu obra y tiene la marca firme de otra de tus listas | El estado de esa otra obra | Test unitario |
| E03-REQ-06 | Una obra pasa de en curso a hiatus en el tracker; actualizar la biblioteca sin reiniciar la app | La ficha pasa a «En hiatus» | Test unitario |
| E03-REQ-06 | Lo mismo con una obra que la actualización saltea por sus filtros; o si saltea todas | La ficha pasa a «En hiatus» | Test unitario |
| E03-REQ-06, E03-REQ-07 | Actualización automática sin haber abierto la app; AniList responde y MyAnimeList falla | Al abrir la app, el estado nuevo de AniList y el último de MyAnimeList; siguen las marcas de las dos listas | Test unitario |
| E03-REQ-07 | Un tracker falla, o falla la segunda parte de su lista, durante la actualización | Sigue el último estado de ese tracker y los capítulos nuevos llegan igual | Test unitario |
| E03-REQ-07 | Abrir la ficha sin conexión; cerrar la sesión de un tracker | El último estado guardado | Test unitario y prueba en el celular |
| E03-REQ-07 | Listas guardadas por la versión anterior, sin conexión | Las marcas siguen; la ficha muestra el estado de la extensión | Test unitario |
| E03-REQ-08 | Marca firme de una obra de tus listas; la página informa otro ID, u otro autor y ningún otro título que coincida | El estado de la extensión | Test unitario |
| E03-REQ-08 | Marca firme; la página no informa ID, autores ni otros títulos | El estado de los trackers | Test unitario |
| INV-1 | Scrollear una extensión y abrir fichas | Ningún pedido a los trackers por el estado | Revisión del código |
| INV-5 | Abrir fichas y actualizar la biblioteca | Ningún pedido de escritura a AniList ni a MyAnimeList por el estado | Test unitario |
| INV-2 | `./gradlew check` | Pasa, sin migraciones nuevas | CI y `./gradlew check` |

Verify: Una obra que AniList da en hiatus muestra "En hiatus" en la ficha; si MyAnimeList la da en curso, la ficha dice qué informa cada uno.

## References

- parent — _bmad-output/initiative-obras-vinculadas/tickets/epic-estado-de-publicacion/epic-estado-de-publicacion.md, section Requirements
- sibling — _bmad-output/initiative-obras-vinculadas/tickets/epic-reconocer-al-scrollear/tickets/story-reconocer-las-obras-de-tus-listas-de-anilist-y-myanimelist.md, section Requirements
- brief — _bmad-output/initiative-obras-vinculadas/brief-obras-vinculadas/brief-obras-vinculadas.md, section Solución

## Notes

- Decision: 2026-12-23 — reglas de la historia aprobadas por el dueño; están en las Notes de la épica.
- Decision: 2026-12-23 — se construye sobre las listas que trae la 1.2, que ya está en `main` a la espera de la prueba del dueño.
- Decision: 2026-12-23 — los textos son los del brief («En hiatus», «Terminada»). El estado que viene de la extensión conserva los de Mihon («En pausa», «Publicación finalizada») (supuesto confirmado por el dueño).
- Decision: 2026-12-23 — control de contexto fresco. Una página que informa otro ID u otro autor, y una obra guardada que solo comparte el título con una de tus listas, muestran el estado de la extensión (elección del dueño).
- Hoy las listas guardadas solo se leen al abrir la app, y guardar una reescribe el archivo entero: la actualización con la app cerrada tiene que leerlas antes, o borra la del tracker que falle.
- Open question: qué valores manda MyAnimeList para hiatus y cancelada; no se confirmó en su documentación. Se comprueba con obras reales en la prueba del celular.
