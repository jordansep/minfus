---
type: epic
title: "Vincular y leer entre páginas"
parent: initiative-obras-vinculadas
covers: [CAP-2]
okrs: []
invariants: [INV-2, INV-3]
sources:
  - _bmad-output/initiative-obras-vinculadas/initiative-obras-vinculadas.md
  - _bmad-output/initiative-obras-vinculadas/brief-obras-vinculadas/brief-obras-vinculadas.md
companions: []
after: []
refined: false
risk: high
---

# Vincular y leer entre páginas

## Description

Una obra reconocida queda unida a tu entrada de biblioteca, que ahora conoce varias páginas. Desde ahí leés en cualquiera desde el capítulo de AniList y MyAnimeList, la actualización de la biblioteca trae capítulos de todas, "seguir leyendo" elige la más adelantada, los duplicados que ya tenés se unen y los vínculos viajan en la copia de seguridad. Cubre los puntos 3 a 8 del [brief](../../brief-obras-vinculadas/brief-obras-vinculadas.md).

## Outcome

Cuando la página donde leés se atrasa, el dueño sigue la misma obra en otra página sin buscarla, sin duplicarla y sin perder su progreso.

## Invariants

- **INV-2 — Almacenamiento propio:** heredado de la iniciativa.
- **INV-3 — Sin duplicados:** heredado de la iniciativa.

## Requirements

- **E02-REQ-01 — Vincular la firme:** CUANDO abrís una página con marca firme, Minfus deberá vincularla a tu obra.
- **E02-REQ-02 — Aviso con deshacer:** CUANDO Minfus vincula una página por su cuenta, deberá mostrar el aviso "Vinculada a tu obra" con la opción de deshacer.
- **E02-REQ-03 — Confirmar la posible:** CUANDO abrís una página con marca posible, Minfus deberá preguntar "¿Es tu obra «X»?" con las opciones Sí y No.
- **E02-REQ-04 — Sí:** CUANDO respondés Sí, Minfus deberá vincular la página a esa obra.
- **E02-REQ-05 — No:** CUANDO respondés No, Minfus deberá dejar de preguntar por esa página y de marcarla con esa obra.
- **E02-REQ-06 — Deshacer o desvincular:** CUANDO deshacés el aviso o desvinculás una página, Minfus deberá dejar de vincularla y de marcarla con esa obra, como con No.
- **E02-REQ-07 — También en:** CUANDO abrís tu obra, Minfus deberá mostrar "También en:" con la extensión de cada página vinculada.
- **E02-REQ-08 — Abrir desde También en:** CUANDO tocás una extensión en "También en:", Minfus deberá abrir esa página.
- **E02-REQ-09 — Vinculada a:** CUANDO abrís una página vinculada, Minfus deberá mostrar "Vinculada a tu obra «X»".
- **E02-REQ-10 — Desvincular desde las dos:** Minfus deberá permitir desvincular una página desde tu obra y desde la página vinculada.
- **E02-REQ-11 — Ya en tu biblioteca:** CUANDO abrís una página vinculada, el botón de biblioteca deberá mostrar que la obra ya está en tu biblioteca.
- **E02-REQ-12 — Abrir tu obra:** CUANDO tocás el botón de biblioteca de una página vinculada, Minfus deberá abrir tu obra en vez de agregar la página.
- **E02-REQ-13 — Mantener apretada al explorar:** CUANDO mantenés apretada una página vinculada al explorar, Minfus deberá abrir tu obra en vez de agregarla.
- **E02-REQ-14 — Marca de la vinculada:** CUANDO una página está vinculada, Minfus deberá marcarla al explorar con el ícono de biblioteca y tu capítulo, y oscurecer su portada como la de una obra guardada.
- **E02-REQ-15 — Tu propia página:** SI abrís la página guardada en tu biblioteca, ENTONCES Minfus no deberá vincularla ni preguntar.
- **E02-REQ-16 — Obra fuera de la biblioteca:** SI tu obra ya no está en la biblioteca, ENTONCES Minfus deberá dejar de tratar sus páginas como vinculadas.
- **E02-REQ-17 — Descargar en la vinculada:** CUANDO descargás un capítulo en una página vinculada, Minfus no deberá ofrecer agregarla a la biblioteca.
- **E02-REQ-18 — Historial sin agregar:** CUANDO el historial muestra una página vinculada, Minfus no deberá mostrar su botón de agregar a la biblioteca.
- **E02-REQ-19 — Confirmar desvincular:** CUANDO pedís desvincular una página, Minfus deberá pedir confirmación antes de desvincularla.
- **E02-REQ-20 — Tu progreso al abrir:** CUANDO abrís una página vinculada, Minfus deberá marcar leídos sus capítulos hasta tu progreso, el mayor entre AniList, MyAnimeList y tu entrada.
- **E02-REQ-21 — Progreso desparejo:** SI AniList, MyAnimeList y tu entrada marcan capítulos distintos, ENTONCES Minfus deberá subir los trackers que van atrás hasta tu progreso.
- **E02-REQ-22 — Leer en la vinculada:** CUANDO leés un capítulo en una página vinculada, Minfus deberá subir tu progreso en AniList y MyAnimeList y marcar leídos en tu entrada los capítulos hasta ese número.
- **E02-REQ-23 — Numeración distinta:** SI el capítulo más alto de una página vinculada es menor que tu progreso, ENTONCES Minfus no deberá marcar sus capítulos y deberá avisar hasta qué capítulo llega la página y por cuál vas.
- **E02-REQ-24 — Tracker sin respuesta:** SI un tracker no responde al abrir una página vinculada, ENTONCES Minfus deberá usar el último progreso guardado de ese tracker.
- **E02-REQ-25 — Revisar las vinculadas:** CUANDO se actualiza la biblioteca, Minfus deberá traer también los capítulos de las páginas vinculadas de cada obra que actualiza, con los mismos filtros que esa obra.
- **E02-REQ-26 — Cuántos más:** CUANDO una página vinculada tiene capítulos numerados por encima del más alto de tu página, la ficha de tu obra deberá mostrar cuántos tiene de más junto a esa página en "También en:".
- **E02-REQ-27 — La más adelantada:** CUANDO tocás seguir leyendo en la biblioteca, en la ficha de tu obra o en el historial, Minfus deberá abrir el primer capítulo sin leer después de tu progreso en la página de capítulo numerado más alto, entre la tuya y las vinculadas.
- **E02-REQ-28 — Página que no llega:** SI el capítulo más alto de una página vinculada es menor que tu progreso, ENTONCES Minfus no deberá elegirla como la más adelantada.
- **E02-REQ-29 — Empate:** SI tu página llega al mismo capítulo que la más adelantada de las vinculadas, ENTONCES Minfus deberá abrir tu página.
- **E02-REQ-30 — Botón por una vinculada:** CUANDO solo una página vinculada tiene capítulos sin leer después de tu progreso, la biblioteca deberá mostrar el botón de seguir leyendo de tu obra.
- **E02-REQ-31 — Aviso de duplicados:** MIENTRAS tu biblioteca tenga una obra guardada más de una vez, la biblioteca deberá mostrar un aviso con cuántas obras están repetidas.
- **E02-REQ-32 — Qué es un duplicado:** Minfus deberá tratar como la misma obra las entradas que comparten el ID de AniList o de MyAnimeList, o un título igual entre todos los conocidos de cada una, sin contar mayúsculas, acentos ni signos.
- **E02-REQ-33 — IDs que se contradicen:** SI dos entradas tienen IDs distintos en el mismo tracker, ENTONCES Minfus no deberá ofrecer unirlas, tampoco a través de una tercera.
- **E02-REQ-34 — Lista de duplicados:** CUANDO tocás el aviso, Minfus deberá mostrar cada obra repetida con la extensión y el capítulo más alto de cada una de sus entradas.
- **E02-REQ-35 — Principal propuesta:** Minfus deberá proponer como principal la entrada de capítulo numerado más alto y, si empatan, la que guardaste primero.
- **E02-REQ-36 — Cambiar la principal:** CUANDO elegís otra entrada antes de unir, Minfus deberá usar esa como principal.
- **E02-REQ-37 — Confirmar:** CUANDO pedís unir, Minfus deberá pedir confirmación diciendo qué entrada queda y cuáles pasan a páginas vinculadas.
- **E02-REQ-38 — Una sola entrada:** CUANDO confirmás, Minfus deberá dejar en la biblioteca solo la principal, con las demás entradas y las páginas que ellas tenían vinculadas como páginas vinculadas suyas; las páginas rechazadas para ellas siguen rechazadas para la principal.
- **E02-REQ-39 — Categorías y notas:** CUANDO confirmás, la principal deberá quedar con las categorías de todas las entradas y con sus notas juntas, sin repetir las iguales.
- **E02-REQ-40 — Progreso y trackers:** CUANDO confirmás, la principal deberá quedar leída hasta tu progreso, el mayor entre AniList, MyAnimeList y las entradas unidas, y con el AniList y el MyAnimeList que solo tenía otra de ellas; las demás entradas quedan sin trackers propios en Minfus.
- **E02-REQ-41 — Descargas:** CUANDO confirmás, Minfus deberá conservar las descargas de cada entrada en la página donde se descargaron.
- **E02-REQ-42 — Deshacer:** CUANDO tocás Deshacer en el aviso que sigue a la unión, Minfus deberá devolver todas las entradas como estaban antes de unir y volver a ofrecerlas.
- **E02-REQ-43 — No es la misma:** CUANDO respondés que no son la misma obra, o ya habías rechazado una como página de la otra, Minfus no deberá volver a ofrecer unir esas entradas, tampoco a través de una tercera.
- **E02-REQ-44 — Dejar una afuera:** CUANDO una obra está guardada tres veces o más y sacás una entrada antes de unir, Minfus deberá unir solo las otras y tratar la que sacaste como respondida que no es la misma.
- **E02-REQ-45 — Principal que no llega:** SI el capítulo más alto de la principal es menor que tu progreso, ENTONCES Minfus no deberá marcar sus capítulos y la confirmación deberá decir hasta qué capítulo llega y por cuál vas.
- **E02-REQ-46 — Señaladores:** CUANDO confirmás, Minfus deberá copiar a la principal los señaladores de los capítulos del mismo número, y conservarlos también en su página.
- **E02-REQ-47 — Unión incompleta:** SI la unión no se completa, ENTONCES ninguna entrada deberá salir de la biblioteca sin quedar vinculada, y Minfus deberá avisar.
- **E02-REQ-48 — Guardar los vínculos:** CUANDO se crea una copia de seguridad que incluye la biblioteca, manual o automática, Minfus deberá guardar en ella las páginas vinculadas y las rechazadas.
- **E02-REQ-49 — Restaurar los vínculos:** CUANDO restaurás la biblioteca de una copia con vínculos, Minfus deberá dejar tus obras con sus páginas vinculadas y rechazadas, aunque la extensión de una página no esté instalada.
- **E02-REQ-50 — Sumar a los que hay:** CUANDO restaurás una copia en un celular que ya tiene vínculos, Minfus deberá agregar los de la copia sin borrar ninguno de los que hay.
- **E02-REQ-51 — Choque:** SI la copia y el celular vinculan una página a obras distintas, o uno la vincula a una obra y el otro la rechaza para ella, ENTONCES Minfus deberá dejar lo que dice el celular, salvo que su vínculo sea a una obra que ya no está en la biblioteca y el de la copia a una que sí.
- **E02-REQ-52 — Copia de Minfus en Mihon:** Minfus deberá crear copias que Mihon abra y restaure completas, salvo los vínculos.
- **E02-REQ-53 — Copia sin vínculos:** CUANDO restaurás una copia sin vínculos, de Mihon o de una versión anterior de Minfus, Minfus deberá restaurarla como hasta ahora y dejar los vínculos del celular como están.
- **E02-REQ-54 — Vínculos que no se guardan:** SI los vínculos de la copia no se pueden guardar en el celular, ENTONCES Minfus deberá restaurar el resto e informarlo entre los errores de la restauración.

## Story Coverage Matrix

| Story | Chunky Vertical Slice | Requirements Covered | Binding Invariants | OKRs Moved |
| --- | --- | --- | --- | --- |
| **S1** | Vincular una obra reconocida al abrirla, verla y deshacerla desde las dos fichas | E02-REQ-01 a E02-REQ-19 | INV-2, INV-3 | — |
| **S2** | Abrir una página vinculada con tu progreso marcado y que lo que leés ahí suba tu entrada y los trackers | E02-REQ-20 a E02-REQ-24 | INV-2, INV-3 | — |
| **S3** | La actualización trae los capítulos de las páginas vinculadas, la ficha dice cuántos de más tiene cada una y seguir leyendo abre la más adelantada | E02-REQ-25 a E02-REQ-30 | INV-2, INV-3 | — |
| **S4** | El aviso de la biblioteca lista las obras repetidas y cada una se une en una sola entrada vinculada, con deshacer | E02-REQ-31 a E02-REQ-47 | INV-2, INV-3 | — |
| **S5** | La copia de seguridad lleva los vínculos y al restaurarla se suman a los del celular, y sigue abriéndose en Mihon | E02-REQ-48 a E02-REQ-54 | INV-2, INV-3 | — |

## Done when

- Una obra guardada desde AsuraScans y reconocida en MangaKakalot queda vinculada, y la biblioteca sigue mostrando una sola entrada (INV-3).
- Al abrirla en MangaKakalot, los capítulos hasta el mayor de AniList y MyAnimeList ya están leídos, y lo que leés ahí actualiza tu entrada y los dos trackers.
- La actualización de la biblioteca trae los capítulos de las páginas vinculadas, la ficha de tu obra dice cuántos de más tiene cada una, y "seguir leyendo" abre la más adelantada.
- Dos entradas de la misma obra se unen en una, con las categorías y notas de las dos y cada descarga en su página.
- Los vínculos sobreviven a crear y restaurar una copia de seguridad, y la base de Mihon no suma migraciones (INV-2).

## Boundaries

- Non-goal: cambiar cómo se migran o copian obras, que sigue como en Mihon.
- Non-goal: otros trackers, además de AniList y MyAnimeList.

## References

- parent — _bmad-output/initiative-obras-vinculadas/initiative-obras-vinculadas.md, section Capabilities
- brief — _bmad-output/initiative-obras-vinculadas/brief-obras-vinculadas/brief-obras-vinculadas.md, section Alcance

## Notes

- Decision: 2026-12-18 — la épica se detalla historia por historia; las líneas de las historias 2 a 5 se suman al llegar a cada una, porque sus preguntas abiertas siguen sin cerrar.
- Decision: 2026-12-18 — el dueño confirmó los supuestos de la historia 1 (E02-REQ-06, 08, 13, 14 y 16), y sumó E02-REQ-17 a 19 tras la revisión; ver su Notes.
- Decision: 2026-12-20 — en la historia 2, el progreso es el mayor entre AniList, MyAnimeList y tu entrada; se marca cada vez que abrís la página vinculada; leer ahí también marca tu entrada; y si la página llega a un capítulo menor que tu progreso, no se marca nada y se avisa (elecciones del dueño). En incógnito no se guarda nada, con la actualización automática apagada no se escribe en los trackers, y si tu entrada va más adelante los trackers suben hasta ella (respuestas del dueño del mismo día).
- Decision: 2026-12-20 — en la historia 3, la actualización revisa siempre las páginas vinculadas con los filtros de Mihon; el aviso de capítulos de más va solo en la ficha; la más adelantada es la de capítulo más alto, sin las que no llegan a tu progreso y con tu página en un empate; la eligen los botones de seguir leyendo de la biblioteca, la ficha y el historial (elecciones del dueño).
- Decision: 2026-12-22 — en la historia 4, los duplicados se ofrecen en un aviso de la biblioteca que abre la lista; solo los seguros, por ID de tracker o título igual; la principal viene elegida y se puede cambiar; se confirma antes de unir y se puede deshacer desde el aviso (elecciones del dueño).
- Decision: 2026-12-22 — tras el control de la historia 4: en un grupo de tres o más se puede dejar una entrada afuera; una principal que no llega a tu progreso no se marca y la confirmación avisa; los señaladores se copian a la principal (elecciones del dueño). E02-REQ-44 a 47 y las precisiones de 32, 33, 38, 40, 42 y 43 salen de ese control.
- Decision: 2026-12-22 — en la historia 5, la copia lleva las páginas vinculadas y las rechazadas, junto con la biblioteca y sin una casilla aparte; al restaurar se suman a las del celular y, si chocan, vale lo del celular (elecciones del dueño).
- Decision: 2026-12-22 — tras el control de la historia 5: si el vínculo del celular es a una obra que ya no está en la biblioteca, vale el de la copia; y una obra que la restauración repite sin título ni tracker en común se acepta, con la mejora del aviso de duplicados anotada en `_bmad-output/deferred-work.md` (elecciones del dueño).
- Decision: 2026-12-22 — al explorar, la portada de una página vinculada a una obra de tu biblioteca se oscurece como la de una obra guardada; precisa E02-REQ-14 (elección del dueño).
- Decision: 2026-12-22 — los vínculos viajan dentro del mismo archivo de copia: el lector de copias de Mihon saltea los datos que no conoce, y una copia de Mihon no trae vínculos. Leído en el código; falta probarlo con la app de Mihon, en la historia 5.
