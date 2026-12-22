---
id: 4
type: story
title: "Unir los duplicados que ya tenés"
parent: epic-vincular-y-leer
covers: [E02-REQ-31, E02-REQ-32, E02-REQ-33, E02-REQ-34, E02-REQ-35, E02-REQ-36, E02-REQ-37, E02-REQ-38, E02-REQ-39, E02-REQ-40, E02-REQ-41, E02-REQ-42, E02-REQ-43, E02-REQ-44, E02-REQ-45, E02-REQ-46, E02-REQ-47]
okrs: []
invariants: [INV-2, INV-3]
context:
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/epic-vincular-y-leer.md
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-vincular-una-obra-reconocida.md
after: [1]
refined: true
hitl: true
risk: high
---

# Unir los duplicados que ya tenés

## Description

Las obras que guardaste dos veces antes de Minfus pasan a ser una sola entrada con varias páginas, como las que se vinculan al explorar. Un aviso en la biblioteca las lista, y vos elegís cuál queda y confirmás cada unión. Una persona prueba en su celular con el APK del CI.

## Requirements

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

## Invariants & Boundaries

- Binding invariants: `INV-2` (almacenamiento propio), `INV-3` (sin duplicados).
- Must not change: Minfus nunca une entradas sin tu confirmación.
- Must not change: buscar duplicados no suma pedidos a las extensiones ni a los trackers.
- Must not change: unir nunca baja el progreso en Minfus ni en los trackers.
- Must not change: la portada propia y los ajustes de lectura de la principal quedan como estaban.
- Must not change: el aviso de duplicados de Mihon al agregar una obra, y migrar o copiar, siguen igual.
- Must not change: la base de datos de Mihon no suma tablas ni migraciones.
- Must not change: el historial y las descargas quedan en la página donde se hicieron, y los trackers de servidores propios (Komga, Kavita, Suwayomi) no pasan a otra página.
- Must not change: unir nunca borra una obra de tus listas en línea.
- Out: ofrecer pares de título solo parecido, unir desde la ficha de la obra y los vínculos en la copia de seguridad (2.5).

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E02-REQ-31, E02-REQ-34 | La misma obra guardada desde AsuraScans (hasta el 60) y MangaKakalot (hasta el 63) | La biblioteca avisa que hay 1 obra repetida; la lista muestra las dos extensiones con 60 y 63 | Prueba en el celular |
| E02-REQ-31 | Ninguna obra repetida, o la última recién unida | No hay aviso | Prueba en el celular |
| E02-REQ-32 | Títulos distintos con el mismo ID de AniList | Se ofrecen como la misma obra | Test unitario |
| E02-REQ-32 | Sin trackers, y el título de una es un título alternativo de la otra | Se ofrecen como la misma obra | Test unitario |
| E02-REQ-32 | Una obra y su secuela, de título solo parecido | No se ofrecen | Test unitario |
| E02-REQ-33 | Mismo título, con IDs de AniList distintos | No se ofrecen | Test unitario |
| E02-REQ-35 | Una llega al 60 y la otra al 63; después, las dos al 63 | Propone la del 63; en el empate, la guardada primero | Test unitario |
| E02-REQ-36, E02-REQ-37 | Elegir AsuraScans y tocar unir | La confirmación dice que queda AsuraScans y que MangaKakalot pasa a vinculada | Prueba en el celular |
| E02-REQ-37 | Cancelar la confirmación | No cambia nada | Prueba en el celular |
| E02-REQ-38 | Confirmar, con una tercera página ya vinculada a la entrada que se va | Queda una entrada, y "También en:" muestra las otras dos páginas | Test unitario y prueba en el celular |
| E02-REQ-38 | Obra guardada tres veces | Queda una entrada con las otras dos páginas vinculadas | Test unitario |
| E02-REQ-39 | Categorías A y B en una, B y C en la otra; notas distintas | La principal queda en A, B y C, con las dos notas | Test unitario y prueba en el celular |
| E02-REQ-39 | Notas iguales, o una vacía | La nota queda una sola vez | Test unitario |
| E02-REQ-40 | Principal leída hasta el 40; la otra hasta el 57 y con MyAnimeList, que la principal no tiene | La principal queda leída hasta el 57 y con MyAnimeList | Test unitario y prueba en el celular |
| E02-REQ-41 | Capítulos descargados en las dos entradas | Siguen descargados, cada uno en su página, y se leen sin conexión | Prueba en el celular |
| E02-REQ-42 | Tocar Deshacer después de unir | Vuelven las dos entradas con sus categorías, notas, leídos, señaladores, trackers, descargas, vínculos, portada propia y fecha de agregado; el aviso las vuelve a ofrecer | Test unitario y prueba en el celular |
| E02-REQ-43 | Responder que no son la misma, cerrar y volver a abrir la app | No se vuelven a ofrecer | Test unitario y prueba en el celular |
| E02-REQ-32 | Títulos que solo difieren en mayúsculas, acentos o signos; títulos iguales de menos de cinco letras | Se ofrecen como la misma obra | Test unitario |
| E02-REQ-33, E02-REQ-43 | A sin trackers coincide con B y con C, que tienen IDs de AniList distintos o que rechazaste como la misma | Ningún grupo junta B con C | Test unitario |
| E02-REQ-34, E02-REQ-35 | Una entrada sin capítulos numerados | La lista dice que no tiene capítulos y nunca se propone como principal si hay otra | Test unitario |
| E02-REQ-38 | Una página rechazada para la entrada que se va | No se marca ni se vincula a la principal | Test unitario |
| E02-REQ-40 | Después de unir, llegar al 80 en la principal y releer el 60 en la otra página | AniList y MyAnimeList siguen en 80 | Test unitario y prueba en el celular |
| E02-REQ-40 | La entrada que se va tenía MyAnimeList | La obra sigue en tu lista de la web | Prueba en el celular |
| E02-REQ-42 | Unir y cerrar la app sin tocar Deshacer | Al volver, la obra sigue unida | Prueba en el celular |
| E02-REQ-44 | Tres entradas; sacar una y unir | Quedan dos entradas, y la que sacaste no se ofrece más con la otra | Test unitario y prueba en el celular |
| E02-REQ-45 | Principal hasta el 12, con tu progreso en el 57 | La confirmación dice 12 y 57; al unir no marca nada | Test unitario y prueba en el celular |
| E02-REQ-46 | Señalador en el 30 de la entrada que se va | El 30 queda señalado en las dos páginas | Test unitario |
| E02-REQ-47 | Falla al guardar los vínculos | Las dos entradas siguen en la biblioteca y Minfus avisa | Test unitario |
| INV-2, INV-3 | Todo el recorrido | Una sola entrada por obra unida; no hay migraciones nuevas | `./gradlew check` y prueba en el celular |

Verify: Con la misma obra guardada desde AsuraScans y MangaKakalot, aceptar la oferta deja una sola entrada con las dos páginas, las categorías de las dos, las notas juntas y las descargas intactas.

## References

- parent — _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/epic-vincular-y-leer.md, section Requirements
- sibling — _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-vincular-una-obra-reconocida.md, section Requirements
- brief — _bmad-output/initiative-obras-vinculadas/brief-obras-vinculadas/brief-obras-vinculadas.md, section Alcance (punto 7)

## Notes

- Decision: 2026-12-22 — en la historia 4, los duplicados se ofrecen en un aviso de la biblioteca que abre la lista; solo los seguros, por ID de tracker o título igual; la principal viene elegida y se puede cambiar; se confirma antes de unir y se puede deshacer desde el aviso (elecciones del dueño).
- Decision: 2026-12-22 — dos entradas con IDs distintos en el mismo tracker son obras distintas, aunque compartan un título (supuesto confirmado por el dueño).
- Decision: 2026-12-22 — "la que tiene más capítulos" es la de capítulo numerado más alto, como la más adelantada de la historia 3; si empatan, la que guardaste primero (supuesto confirmado por el dueño).
- Decision: 2026-12-22 — la principal hereda el mayor progreso y los trackers que le falten; el brief solo nombraba descargas, categorías y notas (supuesto confirmado por el dueño).
- Decision: 2026-12-22 — "No son la misma" descarta esas entradas para siempre (supuesto confirmado por el dueño).
- Decision: 2026-12-22 — Deshacer dura lo que dura el aviso; después, las páginas se separan desvinculándolas, como en la historia 1 (supuesto confirmado por el dueño).
- Decision: 2026-12-22 — tras el control de la historia 4: en un grupo de tres o más se puede dejar una entrada afuera; una principal que no llega a tu progreso no se marca y la confirmación avisa; los señaladores se copian a la principal (elecciones del dueño). E02-REQ-44 a 47 y las precisiones de 32, 33, 38, 40, 42 y 43 salen de ese control.
- Decision: 2026-12-22 — la unión queda hecha al confirmar; Deshacer revierte solo la última (precisión de la decisión sobre Deshacer).
- Open question: diseño del aviso y de la lista; se resuelve en el plan, con los componentes de Mihon.
- Check beyond criteria (risk high): crear una copia de seguridad antes de la primera unión y contar obras, categorías y capítulos descargados antes y después; solo baja la cantidad de obras, en una por cada entrada unida.
