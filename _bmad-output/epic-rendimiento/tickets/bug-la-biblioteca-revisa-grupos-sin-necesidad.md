---
id: 2
type: bug
title: "La biblioteca revisa los grupos de cada capítulo sin necesidad"
parent: epic-rendimiento
covers: [REQ-02]
invariants: [INV-1, INV-2]
context: []
after: []
assignee: ""
refined: true
hitl: true
risk: medium
severity: P3
---

# La biblioteca revisa los grupos de cada capítulo sin necesidad

## Description

Para contar los capítulos, la consulta de la biblioteca interpreta la lista de grupos de traducción de cada capítulo. Lo hace aunque la obra no tenga ningún grupo excluido, y entonces ese trabajo no cambia el resultado. La consulta deberá revisar los grupos solo en las obras que tienen alguno excluido.

## Reproduction

1. Tener una biblioteca sin grupos de traducción excluidos.
2. Ejecutar la consulta `library` de `libraryView.sq` y medir su tiempo.
3. Repetir con una variante que solo revisa los grupos en las obras que tienen alguno excluido.

- Resultado: la consulta actual tarda unas 4 veces más y devuelve las mismas filas.
- Esperado: sin grupos excluidos, la consulta no interpreta los grupos.

### Mediciones previas

Tiempo de la consulta en una PC, 2026-12-24. Mediana de 41 vueltas intercaladas y, entre paréntesis, el percentil 10, que es el menos afectado por otros programas.

| Biblioteca sintética | Obras con grupos excluidos | Actual | Variante | Mejora según el percentil 10 |
| --- | --- | --- | --- | --- |
| 100 obras de 100 capítulos | 0 | 56 ms (25) | 7 ms (6) | 4,3 veces |
| 300 obras de 100 capítulos | 0 | 114 ms (54) | 22 ms (13) | 4,2 veces |
| 600 obras de 100 capítulos | 0 | 128 ms (82) | 30 ms (20) | 4,1 veces |
| 600 obras de 100 capítulos | 20 | 137 ms (100) | 41 ms (31) | 3,2 veces |
| 600 obras de 100 capítulos | 600 | 307 ms (200) | 293 ms (207) | ninguna |
| 2000 obras de 80 capítulos | 0 | 390 ms (264) | 97 ms (69) | 3,8 veces |

- Las dos consultas devolvieron las mismas filas en todas las vueltas.
- Método: SQLite 3.50.4 en memoria, con el SQL de `libraryView.sq` y tablas reducidas a las columnas que usa.
- La PC estaba ocupada con otras tareas. Los números sirven para comparar, no como tiempos de un celular.
- **Falta medirlo en un celular**: es el primer paso de la construcción.

## Cause Hypothesis

En `libraryView`, la subconsulta que cuenta capítulos tiene un `EXISTS` con `json_each` que corre por cada capítulo de la biblioteca. La fecha de última lectura, en la misma vista, ya evita ese trabajo cuando la obra no tiene grupos excluidos. El conteo no.

## Acceptance Criteria

- **BUG-01 — Medición previa:** ANTES de cambiar código, quien construye deberá registrar en `Notes` la mediana del tiempo de la consulta en el celular del dueño.
- **BUG-02 — Sin grupos excluidos:** CUANDO ninguna obra tiene grupos excluidos, la consulta deberá tardar como máximo la mitad que en la medición previa.
- **BUG-03 — Mismos datos:** La consulta deberá devolver los mismos datos que antes, con y sin grupos excluidos.
- **BUG-04 — Base intacta:** El arreglo no deberá agregar una migración ni cambiar el esquema de la base.
- **BUG-05 — Pruebas de regresión:** CUANDO corren las pruebas, una prueba nueva deberá comparar los datos en cada caso de la tabla de verificación.
- **BUG-06 — Prueba de que no hace falta cambiar:** SI la medición previa da menos de 16 ms, lo que dura un cuadro, ENTONCES quien construye deberá dejar la evidencia en `Notes`, en lugar de BUG-02 a BUG-05.

### Verification

| Caso | Resultado esperado |
| --- | --- |
| Obra sin grupos excluidos | Cuenta todos sus capítulos |
| Obra con un grupo excluido | No cuenta los capítulos que son solo de ese grupo |
| Capítulo de dos grupos, uno excluido | Se cuenta |
| Capítulo sin grupo, con el nombre vacío excluido | No se cuenta |
| Obra sin capítulos | Aparece con cero |
| Obra con todos los capítulos excluidos | Aparece con cero |

El dueño abre su biblioteca y compara los números de capítulos sin leer con los de la versión anterior.

## References

- parent — _bmad-output/epic-rendimiento/epic-rendimiento.md, section Requirements
- código — `data/src/main/sqldelight/tachiyomi/view/libraryView.sq`
- código — `data/src/main/java/tachiyomi/data/manga/MangaRepositoryImpl.kt`, `getLibraryManga` y `getLibraryMangaAsFlow`
- relacionado — `bug-leer-recalcula-toda-la-biblioteca.md`: aquel evita repetir la consulta y este la abarata; se pueden construir en cualquier orden

## Notes

- La vista queda guardada en la base de cada celular, así que cambiarla exige una migración. Una migración propia de Minfus chocaría con la numeración de las de Mihon. Por eso existe BUG-04.
- Hoy solo la consulta `library` usa la vista, así que puede dejar de usarla sin afectar a otras.
- La pantalla de actualizaciones y la lista de capítulos tienen revisiones parecidas. No se midieron y quedan fuera.
- Decision: 2026-12-24 — riesgo medio, porque un error mostraría mal los capítulos sin leer de toda la biblioteca. Aprobado por el dueño.
- Decision: 2026-12-24 — severidad P3, porque no hay una falla visible, solo gasto evitable. Aprobado por el dueño.
