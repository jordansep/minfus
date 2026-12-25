---
type: epic
title: "Rendimiento"
okrs: [OKR-1, OKR-2, OKR-3]
invariants: [INV-1, INV-2]
sources: []
companions: [_bmad-output/epic-rendimiento/metricas-rendimiento.md]
after: []
refined: false
risk: medium
---

# Rendimiento

## Description

Minfus gasta menos procesador mientras se usa, con igual o mejor fluidez. La medición en el celular del dueño mostró que las pantallas ya son fluidas. El gasto evitable está en la barra de desplazamiento, que trabaja sin parar aunque nadie toque la app, y en cómo se procesan las portadas. La épica empieza por ahí y sigue con dos cálculos de la biblioteca que se repiten o hacen trabajo de más.

## Outcome

El dueño lee, explora y actualiza su biblioteca con menos gasto de procesador, sin perder funciones ni fluidez.

## Medición de partida

Moto g72 con Android 13, 2026-12-24. Versión del PR #21 precompilada, sin los PR #22 y #23. Medianas; el peor cuadro y la memoria son los máximos de todas las vueltas.

| Recorrido | Vueltas | Procesador | Núcleos ocupados | Cuadros tarde | Peor cuadro | Memoria máxima |
| --- | --- | --- | --- | --- | --- | --- |
| Abrir la app en frío, 0,70 s hasta el primer cuadro | 10 | 3,8 s | – | – | – | – |
| Deslizar la biblioteca | 5 | 13,6 s en 9,4 s | 1,4 | 0,3 % | 73 ms | 439 MB |
| Explorar una extensión | 5 | 24,7 s en 19,8 s | 1,2 | 1,2 % | 109 ms | 329 MB |
| Ir y volver a la biblioteca, 5 veces | 5 | 8,0 s en 16,7 s | 0,5 | 1,2 % | 46 ms | 283 MB |
| Abrir una ficha y deslizar sus capítulos | 5 | 3,9 s en 7,7 s | 0,5 | 0,4 % | 113 ms | 352 MB |
| Abrir un capítulo (orientativo) | 5 | 1,7 s en 8,1 s | 0,2 | 3,3 % | 77 ms | 350 MB |
| Leer despacio (orientativo) | 3 | 17,3 s en 70 s | 0,2 | 0,05 % | 26 ms | 347 MB |
| Deslizar rápido un capítulo (orientativo) | 3 | 5,1 s en 7,6 s | 0,7 | 0 % | 11 ms | 363 MB |
| App abierta y quieta | 2 | 7,0 y 7,1 s en 300 s | 0,02 | sin cuadros | – | 241 MB |
| App en segundo plano | 1 | 7,0 s en 300 s | 0,02 | sin cuadros | – | – |

- Los tres recorridos del lector son orientativos: cada vuelta pudo abrir un capítulo distinto de la misma obra. No sirven para comparar versiones.
- La actualización de la biblioteca quedó sin medir: terminó en 4 segundos, probablemente porque Minfus saltea las obras con capítulos sin leer.
- Se midió con `scripts/perf/medir.py`, salvo el segundo plano. Qué se mide y cómo está en `metricas-rendimiento.md`.

## Qué gasta el procesador

Grabaciones con `simpleperf`, 2026-12-24. Los informes completos están en #27 y #28.

- **App quieta (#28):** la barra de desplazamiento se despierta 10 veces por segundo, también en segundo plano. Es casi todo el gasto en reposo, y la causa más probable de los dos cierres de Android del 22 y el 23 de diciembre. Se confirma con el arreglo.
- **Portadas (#27):** al deslizar la biblioteca o una extensión, ~27 % del procesador se va en procesar portadas y ~4 % en averiguar su formato. Es la primera pasada, con la app recién abierta.
- El reconocimiento de tus obras no aparece entre lo que más gasta.

## OKRs

| ID | Measure | Baseline | Target | How Measured | Owning Stories |
| --- | --- | --- | --- | --- | --- |
| OKR-1 | Procesador al leer y al actualizar la biblioteca | Leer: 17,3 s en 70 s, orientativo. Actualizar: sin medir | Sin fijar | `scripts/perf/medir.py`, antes y después de cada arreglo | 1, 2 |
| OKR-2 | Procesador al deslizar portadas | Biblioteca: 13,6 s en 9,4 s. Extensión: 24,7 s en 19,8 s | Sin fijar | `scripts/perf/medir.py`, recorridos X-02 y X-10 | 3, 6, 7 |
| OKR-3 | Procesador con la app quieta, abierta y en segundo plano | 7,0 s en 5 minutos | Menos de 1 s en 5 minutos | `scripts/perf/medir.py`, recorrido QUIETA; el segundo plano, aparte | 4, 5 |

## Invariants

- **INV-1 — Base intacta:** Minfus no deberá agregar migraciones propias ni cambiar el esquema de la base de Mihon.
- **INV-2 — Mismos datos:** Un arreglo de rendimiento no deberá cambiar lo que la app muestra o reconoce.

## Requirements

- **REQ-01 (OKR-1) — Sin recálculo al leer o actualizar:** CUANDO se guarda el avance de lectura o un capítulo nuevo, el índice de títulos no deberá recalcular la biblioteca.
- **REQ-02 (OKR-1) — Grupos solo cuando hacen falta:** CUANDO una obra no tiene grupos excluidos, la consulta de la biblioteca no deberá revisar los grupos de sus capítulos.
- **REQ-03 (OKR-2) — Causa del gasto en portadas:** La investigación deberá decir qué funciones gastan el procesador al deslizar la biblioteca y una extensión, con su porcentaje.
- **REQ-04 (OKR-3) — Causa del gasto en reposo:** La investigación deberá decir qué trabajo hace la app quieta y si continúa en segundo plano.
- **REQ-05 (OKR-3) — Barra en reposo:** MIENTRAS una lista no se mueve, su barra de desplazamiento no deberá programar trabajo periódico.
- **REQ-06 (OKR-2) — Formato por los primeros bytes:** CUANDO Minfus averigua el formato de una portada, no deberá abrir un decodificador si los primeros bytes alcanzan.
- **REQ-07 (OKR-2) — Copia chica:** CUANDO Minfus muestra en una grilla o lista una portada ya guardada, deberá usar una copia de un tamaño cercano al que se ve.

## Story Coverage Matrix

En orden de construcción.

| Story | Issue | Chunky Vertical Slice | Requirements Covered | Binding Invariants | OKRs Moved |
| --- | --- | --- | --- | --- | --- |
| **5** | #29 | La barra de desplazamiento deja de gastar con la app quieta | REQ-05 | INV-2 | OKR-3 |
| **6** | #30 | El formato de una portada sale de sus primeros bytes | REQ-06 | INV-2 | OKR-2 |
| **7** | #31 | Las listas usan una copia chica de cada portada | REQ-07 | INV-2 | OKR-2 |
| **1** | #25 | Leer un capítulo deja de recalcular toda la biblioteca | REQ-01 | INV-1, INV-2 | OKR-1 |
| **2** | #26 | La biblioteca revisa los grupos solo donde hay alguno excluido | REQ-02 | INV-1, INV-2 | OKR-1 |
| **3** | #27 | Investigar qué gasta el procesador al deslizar portadas. Informe entregado | REQ-03 | INV-2 | OKR-2 |
| **4** | #28 | Investigar qué hace la app cuando está quieta. Informe entregado | REQ-04 | INV-2 | OKR-3 |

## Done when

- La app quieta gasta menos de 1 s de procesador en 5 minutos, abierta y en segundo plano.
- Cada arreglo registra su medición previa y posterior en el celular del dueño, o la evidencia de que no hacía falta cambiar.
- El procesador de cada recorrido no supera el de la medición de partida, medido en las mismas condiciones.
- El esquema de la base no cambió (INV-1), y las portadas, las marcas y los conteos son los mismos (INV-2).

## Boundaries

- Non-goal: el procesador al abrir la app, que sigue el trabajo empezado en https://github.com/jordansep/minfus/pull/21.
- Non-goal: instalar las actualizaciones ya precompiladas, que tiene su propia historia.

## Notes

- Decision: 2026-12-24 — el dueño pidió reunir los tickets de rendimiento en una épica.
- Decision: 2026-12-24 — el dueño pidió actualizar la épica con las mediciones y con los dos informes. El orden sale de ahí: primero el gasto en reposo, después las portadas.
- Decision: 2026-12-24 — el dueño eligió no repetir los recorridos del lector y dejar aclarado que son orientativos.
- Assumption: los requisitos, los invariantes y la meta de OKR-3 no se revisaron uno por uno con el dueño.
- Unknown: cuánto se ahorra con la copia chica. Falta medir el tamaño real de las portadas guardadas.
- Unknown: cuántas veces se repite la consulta de la biblioteca al leer. No se contó, y no apareció entre lo que más gasta al deslizar.
- Parked: comparar la fluidez al deslizar la biblioteca antes y después del PR #22, que suma los puntos de estado. La medición de partida es la de antes.
- Parked: rehacer el perfil de precompilación, que es el de Mihon y no incluye código de Minfus. Conviene después del actualizador precompilado.
- Parked: medir la búsqueda global, la red, la batería y una actualización de la biblioteca con obras para actualizar.
