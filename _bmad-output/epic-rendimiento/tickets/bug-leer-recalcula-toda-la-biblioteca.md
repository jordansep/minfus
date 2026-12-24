---
id: 1
type: bug
title: "Leer un capítulo recalcula toda la biblioteca"
parent: epic-rendimiento
covers: [REQ-01]
invariants: [INV-1, INV-2]
context: []
after: []
assignee: ""
refined: true
hitl: true
risk: medium
severity: P2
---

# Leer un capítulo recalcula toda la biblioteca

## Description

Cada vez que el lector guarda tu avance, Minfus vuelve a contar los capítulos de todas tus obras, aunque la biblioteca no esté en pantalla. Pasa lo mismo cuando una actualización de la biblioteca guarda capítulos. El índice de títulos, que reconoce tus obras al explorar, deberá dejar de provocar ese cálculo. Lo que reconoce no deberá cambiar.

## Reproduction

1. Abrir Minfus con una biblioteca de varias obras.
2. Abrir un capítulo y pasar páginas, con más de 2 segundos en cada una.
3. Contar las ejecuciones de la consulta `library` de `libraryView.sq`.

- Resultado esperable por el código: la consulta corre después de cada guardado del avance.
- Esperado: ninguna ejecución causada por el índice de títulos.

Se encontró leyendo el código de `main` en `09228e02e`. **Todavía no se contó ni se midió en un celular**: es el primer paso de la construcción.

### Mediciones previas

Tiempo de cada consulta en una PC, 2026-12-24. Mediana de 41 vueltas y, entre paréntesis, el percentil 10, que es el menos afectado por otros programas.

| Biblioteca sintética | Consulta que usa hoy el índice | Leer solo las obras |
| --- | --- | --- |
| 100 obras de 100 capítulos | 56 ms (25) | 0,2 ms (0,1) |
| 300 obras de 100 capítulos | 114 ms (54) | 0,4 ms (0,3) |
| 600 obras de 100 capítulos | 128 ms (82) | 0,8 ms (0,5) |
| 2000 obras de 80 capítulos | 390 ms (264) | 2,9 ms (1,9) |

- Método: SQLite 3.50.4 en memoria, con el SQL de `libraryView.sq` y tablas reducidas a las columnas que usa.
- La PC estaba ocupada con otras tareas. Los números sirven para comparar las consultas entre sí, no como tiempos de un celular.
- No incluyen convertir las filas en objetos ni rehacer el índice.

Contexto medido antes en un moto g72 con Android 13, con la app precompilada: 3,6 s de procesador al abrir con el PR #21. No hay datos del lector ni de la actualización de la biblioteca.

## Cause Hypothesis

`TitleIndex.start()` se suscribe a `GetLibraryManga`, cuya consulta depende de las tablas de capítulos e historial. Cada escritura en ellas la vuelve a ejecutar. `TitleIndex` solo usa la obra (`libraryManga.manga`) y descarta los conteos.

La pantalla de biblioteca pausa sus consultas cuando está oculta, con `SubscriberGate`. `TitleIndex` corre en el alcance de toda la app y no tiene esa pausa. El lector guarda el avance 2 segundos después del último cambio de página y al terminar el capítulo.

## Acceptance Criteria

- **BUG-01 — Medición previa:** ANTES de cambiar código, quien construye deberá registrar en `Notes` las ejecuciones de la consulta y el procesador usado en los dos recorridos de la verificación.
- **BUG-02 — Leer:** CUANDO el lector guarda el avance, el índice de títulos no deberá ejecutar la consulta `library`.
- **BUG-03 — Actualizar:** CUANDO la actualización de la biblioteca guarda capítulos, el índice de títulos no deberá ejecutar la consulta `library`.
- **BUG-04 — Índice al día:** CUANDO se agrega o se quita una obra, o cambian sus títulos o trackers, el índice deberá reflejarlo sin reiniciar la app.
- **BUG-05 — Mismo reconocimiento:** Las marcas al explorar, las páginas vinculadas y el aviso de duplicados deberán dar los mismos resultados que antes.
- **BUG-06 — Medición posterior:** DESPUÉS del arreglo, el procesador usado en cada recorrido no deberá superar el de la medición previa.
- **BUG-07 — Pruebas de regresión:** CUANDO corren las pruebas, las pruebas nuevas deberán fallar sin el arreglo y pasar con él.
- **BUG-08 — Prueba de que no hace falta cambiar:** SI la medición previa muestra que la consulta no se repite, ENTONCES quien construye deberá dejar la evidencia en `Notes`, en lugar de BUG-02 a BUG-07.

### Verification

| Recorrido | Cómo se mide |
| --- | --- |
| Leer 20 páginas, 3 segundos en cada una | Ejecuciones de la consulta y procesador del proceso (`utime` + `stime`), mediana de 5 vueltas |
| Actualizar una misma categoría | Lo mismo, con las mismas obras antes y después |
| Agregar una obra y buscarla en otra extensión | La marca aparece sin reiniciar la app |

Las dos versiones se comparan en el mismo celular y con el mismo estado de compilación (`dumpsys package dexopt`). El dueño hace los recorridos en su celular.

## References

- parent — _bmad-output/epic-rendimiento/epic-rendimiento.md, section Requirements
- código — `app/src/main/java/minfus/linked/TitleIndex.kt`, `start` y `toTrackedWorks`
- código — `app/src/main/java/eu/kanade/tachiyomi/ui/reader/ReaderViewModel.kt`, `writeChapterProgress`
- código — `core/common`, `SubscriberGate` y `pausedWhileUnsubscribed`
- pull request — https://github.com/jordansep/minfus/pull/21

## Notes

- Ya existe la consulta `getFavorites`, que lee las obras sin sus capítulos, pero hoy solo se usa una vez por pedido y no avisa cambios.
- La actualización también escribe en la tabla de obras, así que una consulta liviana se seguirá repitiendo ahí, a un costo mucho menor.
- Hubo dos cierres de Android por procesador en segundo plano, el 22 y el 23 de diciembre de 2026. No hay evidencia de que este error los cause, y este ticket no los da por resueltos.
- Decision: 2026-12-24 — riesgo medio, porque el índice alimenta las marcas, los vínculos y el aviso de duplicados. Aprobado por el dueño.
- Decision: 2026-12-24 — severidad P2, por gasto repetido y sin pérdida de funciones. Aprobado por el dueño.
