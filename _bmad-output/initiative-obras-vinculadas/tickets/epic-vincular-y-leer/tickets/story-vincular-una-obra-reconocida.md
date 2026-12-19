---
id: 1
type: story
title: "Vincular una obra reconocida"
parent: epic-vincular-y-leer
covers: [E02-REQ-01, E02-REQ-02, E02-REQ-03, E02-REQ-04, E02-REQ-05, E02-REQ-06, E02-REQ-07, E02-REQ-08, E02-REQ-09, E02-REQ-10, E02-REQ-11, E02-REQ-12, E02-REQ-13, E02-REQ-14, E02-REQ-15, E02-REQ-16, E02-REQ-17, E02-REQ-18, E02-REQ-19]
okrs: []
invariants: [INV-2, INV-3]
context:
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/epic-vincular-y-leer.md
  - _bmad-output/initiative-obras-vinculadas/tickets/epic-reconocer-al-scrollear/tickets/story-reconocer-tus-obras-en-cualquier-extension.md
after: ['1.1']
refined: true
hitl: true
risk: high
---

# Vincular una obra reconocida

## Description

Al abrir una obra reconocida en otra extensión, queda vinculada a tu entrada de biblioteca: sola si la marca es firme, o después de confirmarla si es posible. La biblioteca sigue con una sola entrada, y las dos fichas muestran el vínculo y permiten deshacerlo. Una persona prueba en su celular con el APK del CI.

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
- **E02-REQ-14 — Marca de la vinculada:** CUANDO una página está vinculada, Minfus deberá marcarla al explorar con el ícono de biblioteca y tu capítulo.
- **E02-REQ-15 — Tu propia página:** SI abrís la página guardada en tu biblioteca, ENTONCES Minfus no deberá vincularla ni preguntar.
- **E02-REQ-16 — Obra fuera de la biblioteca:** SI tu obra ya no está en la biblioteca, ENTONCES Minfus deberá dejar de tratar sus páginas como vinculadas.
- **E02-REQ-17 — Descargar en la vinculada:** CUANDO descargás un capítulo en una página vinculada, Minfus no deberá ofrecer agregarla a la biblioteca.
- **E02-REQ-18 — Historial sin agregar:** CUANDO el historial muestra una página vinculada, Minfus no deberá mostrar su botón de agregar a la biblioteca.
- **E02-REQ-19 — Confirmar desvincular:** CUANDO pedís desvincular una página, Minfus deberá pedir confirmación antes de desvincularla.
- **Vínculos guardados:** Minfus deberá conservar los vínculos y los No al cerrar y volver a abrir la app.
- **Textos en dos idiomas:** cada texto nuevo deberá estar en inglés y en castellano en los textos propios de Minfus.

## Invariants & Boundaries

- Binding invariants: `INV-2` (almacenamiento propio), `INV-3` (sin duplicados).
- Must not change: agregar a la biblioteca, el aviso de duplicados de Mihon y el toque largo al explorar, en las páginas que no están vinculadas.
- Must not change: la base de datos de Mihon; no suma tablas ni migraciones.
- Out: leer en la página vinculada desde tu capítulo, que es la historia 2.2.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E02-REQ-01, E02-REQ-02 | Abrir una página con marca firme | Queda vinculada y aparece "Vinculada a tu obra" con deshacer | Prueba en el celular |
| E02-REQ-06 | Tocar deshacer en ese aviso | Sin vínculo; al volver a explorar, la página no tiene marca | Prueba en el celular |
| E02-REQ-03, E02-REQ-04, E02-REQ-14 | Abrir una página con marca posible y responder Sí | Queda vinculada; al explorar, la incógnita pasa a ícono de biblioteca | Test unitario y prueba en el celular |
| E02-REQ-05 | Responder No y volver a abrir la página | No pregunta; al explorar, la página no tiene marca | Test unitario y prueba en el celular |
| E02-REQ-07, E02-REQ-08 | Abrir tu obra con una página vinculada y tocar su extensión | "También en:" con la extensión; se abre esa página | Prueba en el celular |
| E02-REQ-09, E02-REQ-10 | Desvincular desde la página vinculada, y otra desde tu obra | Desaparecen el aviso y la fila; la página no se marca | Prueba en el celular |
| E02-REQ-11, E02-REQ-12 | En una página vinculada, mirar y tocar el botón de biblioteca | Muestra "En biblioteca"; abre tu obra | Prueba en el celular |
| E02-REQ-13, INV-3 | Mantener apretada una página vinculada al explorar | Abre tu obra; la biblioteca no suma entradas | Prueba en el celular |
| E02-REQ-15 | Abrir la página guardada en tu biblioteca | Sin aviso ni pregunta | Prueba en el celular |
| E02-REQ-16 | Sacar tu obra de la biblioteca y abrir la página vinculada | Sin "Vinculada a"; el botón agrega como en Mihon | Test unitario y prueba en el celular |
| E02-REQ-17 | Descargar un capítulo en una página vinculada | No aparece "Agregar a la biblioteca" | Prueba en el celular |
| E02-REQ-18 | Leer una página vinculada y abrir el historial | Su fila no tiene el corazón de agregar | Prueba en el celular |
| E02-REQ-19 | Tocar desvincular en las dos fichas, cancelar y después confirmar | Cancelar no cambia nada; confirmar desvincula | Prueba en el celular |
| Vínculos guardados, INV-2 | Vincular, decir No a otra, cerrar y abrir la app | El vínculo y el No siguen; no hay migraciones nuevas | Test unitario y `./gradlew check` |

Verify: Una obra guardada desde AsuraScans, abierta en MangaKakalot, queda vinculada; su ficha en AsuraScans muestra "También en: MangaKakalot" y la biblioteca sigue con una sola entrada.

## References

- parent — _bmad-output/initiative-obras-vinculadas/tickets/epic-vincular-y-leer/epic-vincular-y-leer.md, section Requirements
- sibling — _bmad-output/initiative-obras-vinculadas/tickets/epic-reconocer-al-scrollear/tickets/story-reconocer-tus-obras-en-cualquier-extension.md, section Requirements
- brief — _bmad-output/initiative-obras-vinculadas/brief-obras-vinculadas/brief-obras-vinculadas.md, section Alcance

## Notes

- Decision: 2026-12-18 — firme se vincula sola al abrirla con aviso y deshacer; posible pregunta con Sí y No; el vínculo se ve y se deshace en las dos fichas; el botón de biblioteca de una página vinculada abre tu obra (elecciones del dueño).
- Decision: 2026-12-18 — deshacer o desvincular cuenta como No (E02-REQ-06); el toque largo sobre una página vinculada abre tu obra (E02-REQ-13); una página vinculada se marca con el ícono de biblioteca (E02-REQ-14); los vínculos de una obra que sale de la biblioteca quedan guardados y vuelven con ella (E02-REQ-16) (respuestas del dueño).
- Decision: 2026-12-18 — tocar una extensión en "También en:" abre esa página (E02-REQ-08), aprobado con el plan.
- Decision: 2026-12-18 — en una página vinculada, descargar no ofrece agregarla, el historial oculta su corazón y desvincular pide confirmación en las dos fichas (respuestas del dueño a la revisión).
- Check beyond criteria (risk high): contar las obras y categorías de la biblioteca antes y después de todo el recorrido; tienen que ser las mismas.
