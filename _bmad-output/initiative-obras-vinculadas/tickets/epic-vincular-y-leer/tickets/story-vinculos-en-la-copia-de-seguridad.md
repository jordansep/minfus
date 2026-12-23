---
id: 5
type: story
title: "Vínculos en la copia de seguridad"
parent: epic-vincular-y-leer
covers: [E02-REQ-48, E02-REQ-49, E02-REQ-50, E02-REQ-51, E02-REQ-52, E02-REQ-53, E02-REQ-54]
okrs: []
invariants: [INV-2, INV-3]
context:
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/epic-vincular-y-leer.md
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-vincular-una-obra-reconocida.md
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-unir-los-duplicados-que-ya-tenes.md
after: [1]
refined: true
hitl: true
risk: medium
---

# Vínculos en la copia de seguridad

## Description

Los vínculos entre tus obras y sus páginas viajan en la copia de seguridad, así que cambiar de celular o reinstalar no te obliga a vincular todo de nuevo. La copia sigue sirviendo en Mihon. Una persona prueba en su celular con el APK del CI, y también con Mihon.

## Requirements

- **E02-REQ-48 — Guardar los vínculos:** CUANDO se crea una copia de seguridad que incluye la biblioteca, manual o automática, Minfus deberá guardar en ella las páginas vinculadas y las rechazadas.
- **E02-REQ-49 — Restaurar los vínculos:** CUANDO restaurás la biblioteca de una copia con vínculos, Minfus deberá dejar tus obras con sus páginas vinculadas y rechazadas, aunque la extensión de una página no esté instalada.
- **E02-REQ-50 — Sumar a los que hay:** CUANDO restaurás una copia en un celular que ya tiene vínculos, Minfus deberá agregar los de la copia sin borrar ninguno de los que hay.
- **E02-REQ-51 — Choque:** SI la copia y el celular vinculan una página a obras distintas, o uno la vincula a una obra y el otro la rechaza para ella, ENTONCES Minfus deberá dejar lo que dice el celular, salvo que su vínculo sea a una obra que ya no está en la biblioteca y el de la copia a una que sí.
- **E02-REQ-52 — Copia de Minfus en Mihon:** Minfus deberá crear copias que Mihon abra y restaure completas, salvo los vínculos.
- **E02-REQ-53 — Copia sin vínculos:** CUANDO restaurás una copia sin vínculos, de Mihon o de una versión anterior de Minfus, Minfus deberá restaurarla como hasta ahora y dejar los vínculos del celular como están.
- **E02-REQ-54 — Vínculos que no se guardan:** SI los vínculos de la copia no se pueden guardar en el celular, ENTONCES Minfus deberá restaurar el resto e informarlo entre los errores de la restauración.

## Invariants & Boundaries

- Binding invariants: `INV-2` (almacenamiento propio), `INV-3` (sin duplicados).
- Must not change: la base de datos de Mihon no suma tablas ni migraciones.
- Must not change: lo que Mihon ya guarda y restaura, y las opciones de las pantallas de crear y restaurar.
- Must not change: crear o restaurar una copia no suma pedidos a las extensiones ni a los trackers.
- Must not change: restaurar los vínculos no agrega páginas vinculadas a la biblioteca.
- Out: una casilla propia para los vínculos, y restaurar los vínculos sin la biblioteca.
- Out: unir por su cuenta obras que una copia anterior a la unión vuelve a repetir; el aviso de duplicados (2.4) ofrece las que comparten título o ID de tracker.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E02-REQ-48, E02-REQ-49 | Crear una copia con obras vinculadas, reinstalar Minfus y restaurarla | Cada obra muestra en "También en:" las mismas páginas que antes | Prueba en el celular |
| E02-REQ-48 | Una copia automática | Lleva los mismos vínculos que una manual, también si se crea sin haber abierto Minfus | Test unitario |
| E02-REQ-48 | Crear una copia sin la biblioteca | No lleva vínculos | Test unitario |
| E02-REQ-49 | Una página rechazada antes de crear la copia | Después de reinstalar y restaurar, no se marca, no se vincula ni se pregunta por ella | Test unitario y prueba en el celular |
| E02-REQ-49 | Una página vinculada en la que no leíste ningún capítulo | Queda vinculada, y al tocarla en "También en:" se abre | Prueba en el celular |
| E02-REQ-49 | La extensión de una página vinculada no está instalada al restaurar | El vínculo se restaura y "También en:" muestra el nombre de la extensión, no un número; al instalarla, la página se abre desde "También en:" | Prueba en el celular |
| E02-REQ-48, E02-REQ-49 | Dos obras de la biblioteca respondidas como "No es la misma" | Después de reinstalar y restaurar, el aviso de duplicados no las ofrece | Test unitario |
| E02-REQ-49 | La obra de un vínculo no se pudo restaurar, o no está en la copia | El vínculo se guarda sin efecto y vuelve a funcionar cuando la obra entra a la biblioteca | Test unitario |
| E02-REQ-49 | Restaurar sin la biblioteca | Los vínculos del celular no cambian | Test unitario |
| E02-REQ-50 | El celular tiene la página A vinculada, y la copia, la página B | Quedan vinculadas A y B | Test unitario |
| E02-REQ-50 | Restaurar dos veces la misma copia | Ningún vínculo aparece repetido | Test unitario |
| E02-REQ-51 | La página está vinculada a la obra X en el celular y a la obra Y en la copia | Sigue vinculada a X | Test unitario |
| E02-REQ-51 | La página está rechazada para la obra X en el celular y vinculada a X en la copia | Sigue rechazada | Test unitario y prueba en el celular |
| E02-REQ-51 | La página está vinculada a la obra X en el celular y rechazada para X en la copia | Sigue vinculada a X | Test unitario |
| E02-REQ-51 | El celular rechazó juntar A con B, y la copia trae A vinculada a B, o B vinculada a A | Siguen sin vincularse | Test unitario |
| E02-REQ-51 | La página está rechazada para la obra X en el celular y vinculada a la obra Y en la copia | Queda vinculada a Y y rechazada para X | Test unitario |
| E02-REQ-51 | En el celular está vinculada a X, que ya no está en la biblioteca; en la copia, a Y, que sí está | Queda vinculada a Y | Test unitario y prueba en el celular |
| E02-REQ-50, INV-3 | Al sumar quedan vínculos en cadena (A a B, B a C) o cruzados (A a B, B a A) | Cada obra de la biblioteca se ve como obra y ninguna página lleva a una obra que no está | Test unitario |
| E02-REQ-52 | Abrir en Mihon una copia de Minfus con vínculos | Mihon la restaura sin errores, con las mismas obras, categorías y capítulos leídos | Prueba en el celular con Mihon |
| E02-REQ-53 | Restaurar en Minfus una copia de Mihon, con vínculos ya en el celular | Se restaura la biblioteca y los vínculos del celular siguen iguales | Test unitario y prueba en el celular |
| E02-REQ-54 | Falla al guardar los vínculos en el celular | La biblioteca se restaura, los vínculos que había siguen iguales y el aviso final cuenta el error | Test unitario |
| INV-2, INV-3 | Todo el recorrido en un celular recién instalado | La misma cantidad de obras que antes; no hay migraciones nuevas | `./gradlew check` y prueba en el celular |

Verify: Crear una copia con obras vinculadas, reinstalar Minfus y restaurarla deja las mismas obras vinculadas a las mismas páginas.

## References

- parent — _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/epic-vincular-y-leer.md, section Requirements
- sibling — _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-vincular-una-obra-reconocida.md, section Requirements
- sibling — _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/tickets/story-unir-los-duplicados-que-ya-tenes.md, section Requirements
- brief — _bmad-output/initiative-obras-vinculadas/brief-obras-vinculadas/brief-obras-vinculadas.md, section Alcance (punto 8)

## Notes

- Decision: 2026-12-22 — en la historia 5, la copia lleva las páginas vinculadas y las rechazadas, junto con la biblioteca y sin una casilla aparte; al restaurar se suman a las del celular y, si chocan, vale lo del celular (elecciones del dueño).
- Decision: 2026-12-22 — tras el control de la historia 5: si el vínculo del celular es a una obra que ya no está en la biblioteca, vale el de la copia; y una obra que la restauración repite sin título ni tracker en común se acepta, con la mejora del aviso de duplicados anotada en `_bmad-output/deferred-work.md` (elecciones del dueño).
- Decision: 2026-12-22 — los vínculos viajan dentro del mismo archivo de copia: el lector de copias de Mihon saltea los datos que no conoce, y una copia de Mihon no trae vínculos. Leído en el código; falta probarlo con la app de Mihon, en la historia 5.
- Decision: 2026-12-22 — restaurar una copia anterior a una unión puede volver a repetir la obra; el aviso de duplicados la ofrece de nuevo si las entradas comparten título o ID de tracker, salvo que hayas respondido que no es la misma (supuesto confirmado por el dueño).
- Decision: 2026-12-22 — conviene construirla con la historia 4 ya en `main`, porque las dos tocan el guardado de los vínculos; no la necesita para funcionar, así que no va en `after`.
- Open question: qué versión de Mihon se usa en la prueba de E02-REQ-52; se anota al probar.
