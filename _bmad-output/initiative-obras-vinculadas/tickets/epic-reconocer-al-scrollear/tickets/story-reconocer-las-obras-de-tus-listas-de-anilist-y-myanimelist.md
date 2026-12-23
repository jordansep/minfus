---
id: 2
type: story
title: "Reconocer las obras de tus listas de AniList y MyAnimeList"
parent: epic-reconocer-al-scrollear
covers: [E01-REQ-14, E01-REQ-15, E01-REQ-16, E01-REQ-17, E01-REQ-18, E01-REQ-19, E01-REQ-20, E01-REQ-21, E01-REQ-22, E01-REQ-23, E01-REQ-24, E01-REQ-25, E01-REQ-26, E01-REQ-27, E01-REQ-28]
okrs: []
invariants: [INV-1, INV-2, INV-4]
context:
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-reconocer-al-scrollear/epic-reconocer-al-scrollear.md
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-reconocer-al-scrollear/tickets/story-reconocer-tus-obras-en-cualquier-extension.md
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-leer-en-la-pagina-vinculada.md
after: [1]
refined: true
hitl: true
risk: medium
---

# Reconocer las obras de tus listas de AniList y MyAnimeList

## Description

Las obras que seguís en AniList o MyAnimeList y todavía no guardaste aparecen marcadas al explorar cualquier extensión, con el logo de su tracker y tu capítulo. Al agregarlas quedan vinculadas a esos trackers y leídas hasta donde vas. Una persona prueba en su celular con el APK del CI.

## Requirements

- **E01-REQ-14 — Tus listas en el índice:** Minfus deberá sumar al índice los títulos de las obras de tus listas de AniList y MyAnimeList que no están en la biblioteca; una obra está en la biblioteca si una guardada tiene su ID de AniList o de MyAnimeList, directo o por E01-REQ-18, y entonces sus títulos de la lista cuentan como títulos de tu obra.
- **E01-REQ-15 — Estados de lista:** Minfus deberá indexar las obras de tus listas planeadas, en curso, releyendo, abandonadas o completadas, y dejar afuera las pausadas y las novelas.
- **E01-REQ-16 — Logo del tracker:** CUANDO el título coincide con una obra que seguís en un solo tracker, Minfus deberá marcarla con el logo de ese tracker y tu capítulo.
- **E01-REQ-17 — En seguimiento:** CUANDO el título coincide con una obra que seguís en los dos trackers, Minfus deberá marcarla con el ícono de "en seguimiento" y tu capítulo.
- **E01-REQ-18 — La misma obra en los dos:** Minfus deberá reconocer que una obra de AniList y una de MyAnimeList son la misma por el ID de MyAnimeList que informa AniList; si AniList no lo informa, solo si comparten un título y además un autor, o el título original y el año de inicio. Un título igual sin esa confirmación, más de una candidata, o un one-shot y una serie, son obras distintas.
- **E01-REQ-19 — Agregar la obra:** CUANDO mantenés apretada al explorar una extensión una obra con esa marca, o tocás el botón de biblioteca de su ficha o el del historial, Minfus deberá agregarla a la biblioteca desde esa extensión, vinculada a los trackers donde la seguís; una lista donde está pausada no se vincula ni cuenta para tu capítulo.
- **E01-REQ-20 — Listas al abrir:** CUANDO la app arranca o iniciás sesión en un tracker, Minfus deberá pedir a AniList y MyAnimeList tus listas completas, con las obras privadas, las de listas personalizadas y las de contenido adulto, y guardarlas en el teléfono; las de otra cuenta se descartan.
- **E01-REQ-21 — Tu biblioteca primero:** SI un título coincide con una obra de tu biblioteca y con una de tus listas, ENTONCES Minfus deberá mostrar la marca de tu biblioteca, salvo que esa sea dudosa y la de tus listas firme, o que hayas rechazado la página para tu obra.
- **E01-REQ-22 — Dudosa de tus listas:** SI un título solo se parece al de una obra de tus listas, es de más de una o tiene menos de 5 caracteres, ENTONCES Minfus deberá mostrar la incógnita y, al agregarla, preguntar "¿Es «X»?" antes de vincularla a los trackers; cerrar la pregunta sin responder no la agrega.
- **E01-REQ-23 — Tu progreso al agregar:** CUANDO agregás una obra de tus listas, Minfus deberá marcar leídos sus capítulos hasta el mayor entre AniList y MyAnimeList, leído en ese momento o, si no responden, el de la lista guardada.
- **E01-REQ-24 — Página que no llega:** SI el capítulo más alto de la página es menor que tu progreso, ENTONCES Minfus no deberá marcar sus capítulos y deberá avisar hasta cuál llega y por cuál vas.
- **E01-REQ-25 — Tus listas no cambian:** CUANDO agregás una obra de tus listas, Minfus no deberá escribir nada en AniList ni en MyAnimeList: ni estado, capítulo, nota, fechas ni si es privada, ni volver a crear una entrada que ya no está.
- **E01-REQ-26 — Lista guardada:** SI un tracker no responde, responde a medias o no hay sesión, ENTONCES Minfus deberá usar la última lista completa guardada de ese tracker.
- **E01-REQ-27 — Página que no responde:** SI la página no responde al agregar la obra, ENTONCES Minfus deberá agregarla y vincularla igual, y marcar sus capítulos la primera vez que los reciba.
- **E01-REQ-28 — Confirmar al agregar:** CUANDO agregás una obra con marca firme de tus listas, Minfus deberá comparar con tu lista lo que informa la página: su ID en el tracker y, si no lo da, sus autores y sus otros títulos. SI el ID es otro, o informa autores u otros títulos y ninguno coincide, ENTONCES deberá preguntar "¿Es «X»?" antes de vincularla.

## Invariants & Boundaries

- Binding invariants: `INV-1` (sin pedidos al scrollear), `INV-2` (almacenamiento propio), `INV-4` (nada específico de una extensión).
- Must not change: tocar una obra al explorar sigue abriendo su ficha.
- Must not change: las marcas de las obras de tu biblioteca y de las páginas vinculadas.
- Must not change: elegir la categoría y el aviso de duplicados de Mihon al agregar una obra.
- Must not change: agregar una obra sin marca sigue igual, sin vincularla a ningún tracker.
- Must not change: mantener apretada una obra en la búsqueda global o al migrar abre su ficha.
- Must not change: marcar leídos no borra descargas ni cuenta capítulos sin número, como en la 2.2.
- Must not change: la portada oscurecida es solo de las obras de tu biblioteca y sus páginas vinculadas; la de una obra de tus listas no se oscurece.
- En incógnito, agregar una obra de tus listas funciona igual, porque lo pediste vos.
- Must not change: la base de datos de Mihon no suma tablas ni migraciones.
- Must not change: cada texto nuevo va en castellano y en inglés, y cada ícono lleva una descripción para lectores de pantalla.
- Out: importar tus listas de una vez, otros trackers y el estado de publicación (3.1).

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E01-REQ-14, E01-REQ-16 | Una obra en curso en tu AniList, capítulo 57, que no está en la biblioteca | Aparece con el logo de AniList y 57 en las dos grillas, la lista y la búsqueda global | Test unitario y prueba en el celular |
| E01-REQ-15 | Obras planeada, en curso, releyendo, abandonada, completada y pausada | Se marcan todas menos la pausada | Test unitario |
| E01-REQ-16 | Una planeada sin capítulos leídos | El logo solo, sin capítulo | Test unitario |
| E01-REQ-17, E01-REQ-18 | La misma obra en las dos listas con títulos distintos, AniList en 57 y MyAnimeList en 55 | El ícono de "en seguimiento" con 57 | Test unitario y prueba en el celular |
| E01-REQ-19, E01-REQ-23 | Mantener apretada una obra marcada con 57 | Queda en la biblioteca, vinculada a los trackers donde la seguís y leída hasta el 57 | Test unitario y prueba en el celular |
| E01-REQ-19 | Agregarla desde el botón de biblioteca de su ficha | Lo mismo | Prueba en el celular |
| E01-REQ-19 | Tocar la portada marcada | Se abre la ficha; no se agrega nada | Prueba en el celular |
| E01-REQ-20, INV-1 | Abrir la app y después scrollear una extensión | Los pedidos a los trackers salen al abrir; al scrollear no sale ninguno | Test unitario y revisión del código |
| E01-REQ-20 | Una lista de más obras que las que entran en un pedido | Se marcan también las últimas | Test unitario |
| E01-REQ-21 | El título coincide con una obra de tu biblioteca y con una de tus listas | La marca de tu biblioteca | Test unitario |
| E01-REQ-22 | Un título solo parecido a uno de tus listas | La incógnita; al agregarla pregunta "¿Es «X»?" | Test unitario y prueba en el celular |
| E01-REQ-22 | Responder Sí; responder No | Con Sí queda vinculada a los trackers; con No se agrega sin ninguno | Test unitario y prueba en el celular |
| E01-REQ-15, E01-REQ-16 | Pausada en AniList y en curso en MyAnimeList | El logo de MyAnimeList solo | Test unitario |
| E01-REQ-25 | AniList en 57 y MyAnimeList en 55; agregarla sin leer nada | MyAnimeList sigue en 55 | Test unitario |
| E01-REQ-24 | Vas por el 57 y la página llega al 12 | No marca capítulos y avisa 12 y 57 | Test unitario y prueba en el celular |
| E01-REQ-25 | Agregar una obra abandonada en el 57, con nota | En tu lista de la web sigue abandonada, en 57 y con su nota | Test unitario y prueba en el celular |
| E01-REQ-26 | Abrir la app sin conexión, o con la sesión de MyAnimeList vencida | Se marcan las obras de la última lista guardada | Test unitario y prueba en el celular |
| E01-REQ-14 | Guardada solo con MyAnimeList y también en tu AniList; la página usa el título de AniList | La marca de tu biblioteca | Test unitario |
| E01-REQ-15 | Una novela y el manhwa del mismo nombre en tu lista | La marca firme del manhwa, con su capítulo | Test unitario |
| E01-REQ-18 | Sin ID de MyAnimeList en AniList: un título igual y un autor en común; un título original igual y el mismo año | "En seguimiento" en los dos casos | Test unitario |
| E01-REQ-18, E01-REQ-22 | Sin ese ID: el mismo título con otro autor y otro año; un one-shot y su serie | La incógnita: son obras distintas | Test unitario |
| E01-REQ-18 | Sin ese ID: la misma obra con otro nombre principal en cada tracker, un sinónimo igual y un autor en común | "En seguimiento" con cualquiera de sus nombres | Test unitario |
| E01-REQ-19 | AniList pausada en 80 y MyAnimeList en curso en 55; agregarla | Vinculada solo a MyAnimeList y leída hasta el 55 | Test unitario |
| E01-REQ-19 | Agregarla desde el corazón del historial | Lo mismo que desde la ficha | Prueba en el celular |
| E01-REQ-19, E01-REQ-22 | Cancelar la categoría, el aviso de duplicados o la pregunta "¿Es «X»?" | No se agrega, no se vincula y no se marca nada | Prueba en el celular |
| E01-REQ-19 | Sacarla de la biblioteca y volver a agregarla | Vuelve la marca del tracker; al agregarla se vincula con el capítulo actual | Prueba en el celular |
| E01-REQ-20 | Una obra privada, una solo en una lista personalizada, una en dos listas y una de contenido adulto | Se marcan todas, cada una como una sola obra | Test unitario y prueba en el celular |
| E01-REQ-20 | Iniciar sesión con la app abierta; cambiar de cuenta | Aparecen las marcas de la cuenta nueva y ninguna de la anterior | Prueba en el celular |
| E01-REQ-21 | El título es igual a uno de tus listas y contiene el de una obra de tu biblioteca | La marca de tus listas; al abrirla no pregunta por la otra | Test unitario |
| E01-REQ-21 | Una página que rechazaste para tu obra y coincide con una de tus listas | La marca de tus listas | Test unitario |
| E01-REQ-23 | La lista guardada dice 57 y en la web vas por el 60 | Leída hasta el 60 | Test unitario |
| E01-REQ-25 | Abandonada en 57, privada y con fecha incompleta; leer del 1 al 3 desde su ficha y después agregarla | No sale ningún pedido de escritura; en la web sigue igual en todo | Test unitario y prueba en el celular |
| E01-REQ-26 | Falla la segunda parte de una lista | Sigue la lista guardada completa | Test unitario |
| E01-REQ-27 | Agregarla con la página sin responder y abrirla cuando ya responde | Queda agregada y vinculada; al llegar los capítulos se marcan hasta tu progreso | Test unitario y prueba en el celular |
| E01-REQ-28 | Marca firme; la página informa el ID de tu lista, un autor en común, u otro título que también es de tu obra | Se vincula sin preguntar en los tres casos | Test unitario |
| E01-REQ-28 | Marca firme; la página informa otro ID, aunque el autor coincida | Pregunta "¿Es «X»?" | Test unitario |
| E01-REQ-28 | Marca firme; la página informa otro autor y ningún otro título que coincida | Pregunta; con No se agrega sin vincularla | Test unitario y prueba en el celular |
| E01-REQ-28 | Marca firme; la página no informa ID, autores ni otros títulos, o no responde | Se vincula sin preguntar | Test unitario |
| INV-2 | `./gradlew check` | Pasa, sin migraciones nuevas | CI y `./gradlew check` |

Verify: Una obra que está en tu AniList y no en la biblioteca aparece en una extensión con el logo de AniList y tu capítulo; al mantenerla apretada queda en la biblioteca, vinculada a AniList y con tu progreso.

## References

- parent — _bmad-output/initiative-obras-vinculadas/tickets/epic-reconocer-al-scrollear/epic-reconocer-al-scrollear.md, section Requirements
- sibling — _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-leer-en-la-pagina-vinculada.md, section Requirements
- brief — _bmad-output/initiative-obras-vinculadas/brief-obras-vinculadas/brief-obras-vinculadas.md, section Solución

## Notes

- Decision: 2026-12-22 — una obra de tus listas se agrega manteniendo apretada la portada o con el botón de biblioteca de su ficha; tocar sigue abriéndola. Reemplaza el toque en el cartel del brief, por ser un ícono muy chico (elección del dueño).
- Decision: 2026-12-22 — en la historia 2, la marca de tu biblioteca le gana a la de tus listas; una dudosa lleva la incógnita y se pregunta antes de vincularla; al agregar se marca hasta tu progreso, sin cambiar tus listas; sin respuesta o sin sesión vale la última lista guardada (aprobado por el dueño).
- Decision: 2026-12-22 — si respondés No a "¿Es «X»?", la obra se agrega igual, sin vincularla a los trackers (supuesto confirmado por el dueño).
- Decision: 2026-12-22 — si una obra está pausada en una lista y activa en la otra, se marca solo con el logo de la activa (supuesto confirmado por el dueño).
- Decision: 2026-12-22 — si un tracker va más atrás que el otro, agregar la obra no lo sube; se pone al día cuando leés (supuesto confirmado por el dueño).
- Decision: 2026-12-23 — control de contexto fresco. Si la página no responde, la obra se agrega igual y se marca después; una lista pausada no se vincula ni cuenta; el corazón del historial agrega como la ficha y la búsqueda global sigue abriéndola; las novelas quedan afuera; una firme de tus listas le gana a una dudosa de tu biblioteca; las listas se piden también al iniciar sesión (elección del dueño).
- Decision: 2026-12-23 — un título igual no alcanza para decir que dos obras son la misma, porque obras distintas comparten nombre y una misma obra cambia de nombre según el país o el distribuidor (elección del dueño). Se comparan todos los nombres conocidos.
- Assumption: la confirmación que pide E01-REQ-18 sin ID es un autor en común, o el título original y el año de inicio.
- Decision: 2026-12-23 — al agregar una marca firme se compara el autor y otro dato útil, y si no coinciden se pregunta (elección del dueño). Los otros datos son el ID del tracker, que decide solo, y los otros títulos de la página.
- Open question: cómo se ve el ícono de "en seguimiento"; se resuelve en el plan, con los íconos de Mihon.
