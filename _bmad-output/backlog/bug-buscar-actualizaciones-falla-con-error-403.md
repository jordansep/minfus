---
id: 1
type: bug
title: "Buscar actualizaciones falla con error 403"
parent: ""
covers: []
invariants: []
context: []
after: []
assignee: ""
refined: true
hitl: true
risk: low
severity: P2
---

# Buscar actualizaciones falla con error 403

## Description

Cuando GitHub limita las consultas sin cuenta, "Buscar actualizaciones" muestra solo "HTTP error 403" y no encuentra la versión nueva. Minfus deberá encontrar la versión por otro camino de GitHub que no cuente para ese límite. Si ese camino también falla, el aviso deberá explicar el límite y a qué hora se puede volver a buscar. El dueño prueba el arreglo en su celular, con una conexión que ya agotó el límite.

## Reproduction

1. En el celular, usar una conexión donde https://api.github.com/repos/jordansep/minfus/releases?per_page=1 responde "API rate limit exceeded".
2. Con Minfus r8397, abrir Más → Acerca de → Buscar actualizaciones.

- Resultado: el aviso dice "HTTP error 403" y no ofrece ninguna versión.
- Esperado: Minfus ofrece la versión más nueva que corresponde, o avisa "Ya estás usando la última versión disponible".

Lo observó el dueño el 2026-12-19, con "rate limit exceeded" en el navegador del celular, en la misma conexión.

## Cause Hypothesis

Minfus pide la versión más nueva a la API de GitHub sin cuenta. GitHub permite 60 consultas de ese tipo por hora por dirección de internet, y en datos móviles o con una VPN esa dirección la comparten muchas personas. Cuando se agota el cupo, GitHub responde 403. Minfus no tiene otro camino para encontrar la versión, y su aviso muestra solo el código, no el motivo. La búsqueda automática, que corre al abrir la app y cada 6 horas, falla igual pero sin aviso.

## Acceptance Criteria

- **BUG-01 — Buscar igual:** SI GitHub rechaza una búsqueda de actualización por su límite, ENTONCES Minfus deberá dar la misma respuesta que sin el límite.
- **BUG-02 — Avisar el límite:** SI GitHub limita la búsqueda y el otro camino falla, ENTONCES el aviso deberá decir que GitHub limitó las búsquedas.
- **BUG-03 — Hora para reintentar:** SI GitHub limita la búsqueda y el otro camino falla, ENTONCES el aviso deberá decir a qué hora se puede buscar de nuevo.
- **BUG-04 — Pruebas de regresión:** CUANDO corren las pruebas, las pruebas nuevas deberán fallar sin el arreglo y pasar con él en cada caso de la tabla.
- **BUG-05 — Prueba de que no hace falta cambiar:** SI la reproducción ya da hoy lo esperado, ENTONCES quien construye deberá dejar la evidencia en `Notes`, en lugar de BUG-01 a BUG-04.

### Verification

| Caso | Estado | Resultado esperado |
| --- | --- | --- |
| BUG-01, búsqueda a mano | Límite agotado; hay una versión más nueva; "Incluir versiones de prueba" activado | Se ofrece la versión de prueba más nueva |
| BUG-01, interruptor | Límite agotado; "Incluir versiones de prueba" desactivado | Se ofrece solo la versión estable más nueva, o "Ya estás usando la última versión disponible" si no hay ninguna más nueva |
| BUG-01, al día | Límite agotado; la versión instalada es la más nueva | "Ya estás usando la última versión disponible" |
| BUG-01, instalar | Límite agotado; se acepta la versión ofrecida | Se descarga e instala el APK que corresponde al celular, como cuando GitHub no limita |
| BUG-01, búsqueda automática | Límite agotado; se abre la app y hay una versión más nueva | Aparece la pantalla de versión nueva, como cuando GitHub no limita |
| BUG-02, BUG-03 | Límite agotado y el otro camino también falla | El aviso dice que GitHub limitó las búsquedas y la hora para volver a buscar |
| Sin límite | GitHub responde normalmente | Todo igual que en r8397 |

En el celular, el dueño corre las filas de búsqueda a mano, interruptor e instalar, con una conexión que ya agotó el límite.

## References

- parent — none
- release — https://github.com/jordansep/minfus/releases/tag/r8397, assets

## Notes

- Decision: 2026-12-19 — el dueño eligió las dos cosas: buscar por otro camino de GitHub que no cuente para el límite, como la página de versiones, y, si también falla, avisar el límite con la hora para volver a buscar.
- Decision: 2026-12-19 — es un error suelto, fuera de "Obras vinculadas", y se construye antes de "Leer en la página vinculada". Confirmado por el dueño.
- Decision: 2026-12-19 — por el otro camino, la pantalla de versión nueva muestra las mismas notas de la versión que muestra hoy. Confirmado por el dueño.
- Decision: 2026-12-19 — la búsqueda automática sigue sin mostrar avisos cuando falla, como en Mihon. Confirmado por el dueño.
- Decision: 2026-12-19 — riesgo bajo; si sale mal, el APK se sigue bajando a mano desde la página de la versión. Confirmado por el dueño.
