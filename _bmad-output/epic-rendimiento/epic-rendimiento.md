---
type: epic
title: "Rendimiento"
okrs: [OKR-1]
invariants: [INV-1, INV-2]
sources: []
companions: []
after: []
refined: false
risk: medium
---

# Rendimiento

## Description

Minfus gasta menos procesador mientras se usa, con igual o mejor fluidez. La épica empieza por dos cálculos de la biblioteca que se repiten o hacen trabajo de más. Las demás áreas se suman cuando una medición muestra que valen la pena.

## Outcome

El dueño lee, explora y actualiza su biblioteca con menos gasto de procesador, sin perder funciones ni fluidez.

## OKRs

| ID | Measure | Baseline | How Measured | Owning Stories |
| --- | --- | --- | --- | --- |
| OKR-1 | Procesador al leer y al actualizar la biblioteca | Sin medir; la toma el ticket 1 | `utime` + `stime` en el celular del dueño, antes y después de cada arreglo | 1, 2 |

## Invariants

- **INV-1 — Base intacta:** Minfus no deberá agregar migraciones propias ni cambiar el esquema de la base de Mihon.
- **INV-2 — Mismos datos:** Un arreglo de rendimiento no deberá cambiar lo que la app muestra o reconoce.

## Requirements

- **REQ-01 (OKR-1) — Sin recálculo al leer o actualizar:** CUANDO se guarda el avance de lectura o un capítulo nuevo, el índice de títulos no deberá recalcular la biblioteca.
- **REQ-02 (OKR-1) — Grupos solo cuando hacen falta:** CUANDO una obra no tiene grupos excluidos, la consulta de la biblioteca no deberá revisar los grupos de sus capítulos.

## Story Coverage Matrix

| Story | Chunky Vertical Slice | Requirements Covered | Binding Invariants | OKRs Moved |
| --- | --- | --- | --- | --- |
| **1** | Leer un capítulo deja de recalcular toda la biblioteca | REQ-01 | INV-1, INV-2 | OKR-1 |
| **2** | La biblioteca revisa los grupos solo donde hay alguno excluido | REQ-02 | INV-1, INV-2 | OKR-1 |

## Done when

- Los dos tickets registran su medición previa y posterior en el celular del dueño, o la evidencia de que no hacía falta cambiar.
- El procesador al leer y al actualizar la biblioteca no supera el de la medición previa.
- El esquema de la base no cambió (INV-1), y las marcas y los conteos son los mismos (INV-2).

## Boundaries

- Non-goal: el procesador al abrir la app, que sigue el trabajo empezado en https://github.com/jordansep/minfus/pull/21.
- Non-goal: instalar las actualizaciones ya precompiladas, que tiene su propia historia.

## Notes

- Decision: 2026-12-24 — el dueño pidió reunir los tickets de rendimiento en una épica.
- Assumption: REQ-01, REQ-02 y los invariantes salen de los tickets aprobados; la redacción de la épica no se revisó con el dueño.
- Parked: rehacer el perfil de precompilación, que es el de Mihon y no incluye código de Minfus. Conviene después del actualizador precompilado.
- Parked: medir el lector, la búsqueda global y la memoria, que llegó a 410 MB en un recorrido corto.
- Parked: los dos cierres de Android por procesador en segundo plano, del 22 y el 23 de diciembre de 2026, sin causa conocida.
