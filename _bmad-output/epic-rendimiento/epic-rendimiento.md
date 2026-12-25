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

Minfus gasta menos procesador mientras se usa, con igual o mejor fluidez. La primera medición en el celular del dueño mostró que las pantallas ya son fluidas y que el gasto más alto está al deslizar portadas. La épica empieza por entender ese gasto y el de la app quieta, y sigue con dos cálculos de la biblioteca que se repiten o hacen trabajo de más.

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
| App quieta | 1 | 7,0 s en 300 s | 0,02 | sin cuadros | – | 241 MB |

- Los tres recorridos del lector son orientativos: cada vuelta pudo abrir un capítulo distinto de la misma obra. No sirven para comparar versiones.
- App quieta es una sola vuelta.
- La actualización de la biblioteca quedó sin medir: terminó en 4 segundos, probablemente porque Minfus saltea las obras con capítulos sin leer.
- Se midió con `scripts/perf/medir.py`. Qué se mide y cómo está en `metricas-rendimiento.md`.

## OKRs

| ID | Measure | Baseline | How Measured | Owning Stories |
| --- | --- | --- | --- | --- |
| OKR-1 | Procesador al leer y al actualizar la biblioteca | Leer: 17,3 s en 70 s, orientativo. Actualizar: sin medir | `scripts/perf/medir.py`, antes y después de cada arreglo | 1, 2 |
| OKR-2 | Procesador al deslizar portadas | Biblioteca: 13,6 s en 9,4 s. Extensión: 24,7 s en 19,8 s | `scripts/perf/medir.py`, recorridos X-02 y X-10 | 3 |
| OKR-3 | Procesador con la app quieta | 7,0 s en 5 minutos, una sola vuelta | `scripts/perf/medir.py`, recorrido P-02 | 4 |

Las metas se fijan cuando se sepa qué parte de cada gasto se puede evitar.

## Invariants

- **INV-1 — Base intacta:** Minfus no deberá agregar migraciones propias ni cambiar el esquema de la base de Mihon.
- **INV-2 — Mismos datos:** Un arreglo de rendimiento no deberá cambiar lo que la app muestra o reconoce.

## Requirements

- **REQ-01 (OKR-1) — Sin recálculo al leer o actualizar:** CUANDO se guarda el avance de lectura o un capítulo nuevo, el índice de títulos no deberá recalcular la biblioteca.
- **REQ-02 (OKR-1) — Grupos solo cuando hacen falta:** CUANDO una obra no tiene grupos excluidos, la consulta de la biblioteca no deberá revisar los grupos de sus capítulos.
- **REQ-03 (OKR-2) — Causa del gasto en portadas:** La investigación deberá decir qué funciones gastan el procesador al deslizar la biblioteca y una extensión, con su porcentaje.
- **REQ-04 (OKR-3) — Causa del gasto en reposo:** La investigación deberá decir qué trabajo hace la app quieta y si continúa en segundo plano.

## Story Coverage Matrix

En orden de construcción.

| Story | Chunky Vertical Slice | Requirements Covered | Binding Invariants | OKRs Moved |
| --- | --- | --- | --- | --- |
| **3** | Investigar qué gasta el procesador al deslizar portadas | REQ-03 | INV-2 | OKR-2 |
| **4** | Investigar qué hace la app cuando está quieta | REQ-04 | INV-2 | OKR-3 |
| **1** | Leer un capítulo deja de recalcular toda la biblioteca | REQ-01 | INV-1, INV-2 | OKR-1 |
| **2** | La biblioteca revisa los grupos solo donde hay alguno excluido | REQ-02 | INV-1, INV-2 | OKR-1 |

## Done when

- Las dos investigaciones dicen de dónde sale el gasto, y cada arreglo que valga la pena tiene su ticket.
- Los tickets 1 y 2 registran su medición previa y posterior en el celular del dueño, o la evidencia de que no hacía falta cambiar.
- El procesador de cada recorrido no supera el de la medición de partida, medido en las mismas condiciones.
- El esquema de la base no cambió (INV-1), y las marcas y los conteos son los mismos (INV-2).

## Boundaries

- Non-goal: el procesador al abrir la app, que sigue el trabajo empezado en https://github.com/jordansep/minfus/pull/21.
- Non-goal: instalar las actualizaciones ya precompiladas, que tiene su propia historia.

## Notes

- Decision: 2026-12-24 — el dueño pidió reunir los tickets de rendimiento en una épica.
- Decision: 2026-12-24 — el dueño pidió actualizar la épica con la medición de partida. Las portadas y la app quieta pasan adelante de los tickets 1 y 2, porque leer gasta poco y todavía no se contó cuántas veces se repite la consulta.
- Decision: 2026-12-24 — el dueño eligió no repetir los recorridos del lector y dejar aclarado que son orientativos.
- Assumption: los requisitos y los invariantes de la épica no se revisaron uno por uno con el dueño.
- Unknown: si el gasto en reposo explica los dos cierres de Android en segundo plano, del 22 y el 23 de diciembre de 2026. Android registró 7,0 y 6,5 s de procesador en 5 minutos, casi lo mismo que la app quieta, pero esa coincidencia no lo prueba.
- Parked: comparar la fluidez al deslizar la biblioteca antes y después del PR #22, que suma los puntos de estado. La medición de partida es la de antes.
- Parked: rehacer el perfil de precompilación, que es el de Mihon y no incluye código de Minfus. Conviene después del actualizador precompilado.
- Parked: medir la búsqueda global, la red, la batería y una actualización de la biblioteca con obras para actualizar.
