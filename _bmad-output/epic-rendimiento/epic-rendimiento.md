---
type: epic
title: "Rendimiento"
okrs: [OKR-1, OKR-2, OKR-3, OKR-4, OKR-5]
invariants: [INV-1, INV-2]
sources: []
companions: [_bmad-output/epic-rendimiento/metricas-rendimiento.md]
after: []
refined: false
risk: medium
---

# Rendimiento

## Description

Minfus gasta menos procesador mientras se usa, con igual o mejor fluidez. La medición en el celular del dueño mostró que las pantallas ya son fluidas. Las pestañas y las fichas cargan en menos de medio segundo. El gasto de la barra de desplazamiento en reposo ya está arreglado. Quedan un indicador de descarga que gasta mientras espera, la actualización de la biblioteca, la búsqueda global y las portadas.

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
- Se midió con `scripts/perf/medir.py`, salvo el segundo plano. Qué se mide y cómo está en `metricas-rendimiento.md`.

## Segunda medición

El mismo celular, 2026-12-25, con la versión de prueba del PR #35 precompilada.

**Gasto**

| Situación | Vueltas | Procesador | Otros datos |
| --- | --- | --- | --- |
| Ficha quieta, con un capítulo en cola en pausa (#38) | 1 | 10,95 s en 8 s | ~120 cuadros por segundo; sin nada en cola, 0,01 s |
| Actualizar 49 obras de la biblioteca (#39) | 1 | ~88 s en ~27 s | 30 % de cuadros tarde; peor cuadro, 150 ms; 2,1 MB |
| Búsqueda global en todas las extensiones (#40) | 2 | 32 y 40 s en ~60 s | 6,2 y 1,3 MB |
| Descargar un capítulo, con su ficha abierta | 1 | 51 s en 71 s | 9,2 MB; incluye el gasto de #38 |
| Crear una copia de seguridad | 1 | 4 s en 13 s | 1,3 MB |
| App abierta y quieta, después de actualizar | 1 | menos de 1 s en 29 minutos | Con el arreglo de #29 |

**Tiempo hasta que la pantalla deja de cambiar**

| Pantalla | Mediana de 5 vueltas | Primera vez, una vuelta |
| --- | --- | --- |
| Abrir la app en frío, hasta ver las portadas | 1,02 s | – |
| Volver a la biblioteca | 0,11 s | – |
| Actualizaciones | 0,17 s | – |
| Estadísticas | 0,19 s | – |
| Ficha de una obra | 0,30 s | – |
| Extensiones | 0,31 s | – |
| Historial | 0,37 s | – |
| Un capítulo, siempre el mismo | 0,42 s | 2,66 s |
| Una extensión | 1,72 s | 5,73 s, con 17,5 MB bajados |

- Los tiempos salen de grabar la pantalla con `scripts/perf/cargas.py`. Empiezan en el primer cambio después del toque, incluyen las animaciones, y grabar también gasta. No se comparan con los de la primera medición.
- Las medianas del capítulo y de la extensión incluyen la primera vez.
- Batería: Android estimó 64 mAh para Minfus en 1 día y 11 horas sin cargador, con 40 minutos de pantalla y varias versiones instaladas. La mitad fue pantalla y la otra mitad, procesador. En segundo plano gastó menos de 1 mAh.

## Tercera medición

El mismo celular y la misma versión, 2026-12-25 a la noche.

**Antes y después de dos cambios ya publicados**

| Recorrido | Antes | Ahora |
| --- | --- | --- |
| En segundo plano, 5 minutos (#29) | 7,0 s de procesador | 0,1 s, una vuelta |
| Deslizar la biblioteca, sin y con los puntos de estado (PR #22) | 1,4 núcleos; 0,31 % de cuadros tarde | 1,5 núcleos; 0,12 % |
| Explorar una extensión | 24,7 s en 19,8 s; 1,2 % | 24,2 s en 19,9 s; 1,15 % |

Los puntos de estado no traen tirones. Los dos deslizamientos son medianas de 5 vueltas.

**Batería, 3 minutos por tramo y una sola vuelta**

| Tramo | Batería por el procesador de Minfus | Por hora |
| --- | --- | --- |
| Deslizar la biblioteca sin parar | 6,7 mAh | ~134 mAh |
| Explorar una extensión | 2,1 mAh | ~41 mAh |
| Leer un capítulo descargado | 1,6 mAh | ~32 mAh |
| Minfus abierta y quieta | menos de 0,1 mAh | – |
| Pantalla prendida, igual en todos los tramos | ~11 mAh | ~225 mAh |

- Es la estimación de Android, con el brillo fijo, sobre una batería de unos 4900 mAh. No incluye el gasto del wifi. Sirve para comparar tramos, no como medida exacta.
- **Leer gasta sobre todo pantalla:** el procesador es cerca de un octavo del total. Bajarlo más casi no alargaría la batería.
- Deslizar la biblioteca tres minutos seguidos no es un uso normal.

**Portadas guardadas:** 57 de 128 miden más del doble del ancho que se ve en la grilla. Con copias chicas, procesarlas en una PC baja de 2,8 a 0,23 s. El detalle está en #31.

## Qué gasta el procesador

Grabaciones con `simpleperf`, 2026-12-24 y 2026-12-25. Los informes completos están en #27 y #28; los avances, en #39 y #40.

- **App quieta (#28):** la barra de desplazamiento se despierta 10 veces por segundo, también en segundo plano. Es casi todo el gasto en reposo, y la causa más probable de los dos cierres de Android del 22 y el 23 de diciembre. Arreglado en #29; falta ver que los cierres no se repitan.
- **Capítulo en cola (#38):** su circulito de espera es una animación continua, que redibuja la pantalla aunque la cola esté en pausa.
- **Actualización de la biblioteca (#39):** en una chica, de 11 obras, la base de datos es el 37 %. Falta saber qué consulta es, y grabar una grande.
- **Búsqueda global (#40):** dibujar la pantalla es el 40 %. Falta comprobar si son los circulitos de espera, como en #38.
- **Portadas (#27):** al deslizar la biblioteca o una extensión, ~27 % del procesador se va en procesar portadas y ~4 % en averiguar su formato. Es la primera pasada, con la app recién abierta.
- El reconocimiento de tus obras no aparece entre lo que más gasta.

## OKRs

| ID | Measure | Baseline | Target | How Measured | Owning Stories |
| --- | --- | --- | --- | --- | --- |
| OKR-1 | Procesador al leer y al actualizar la biblioteca | Leer: 17,3 s en 70 s, orientativo. Actualizar: ~1,8 s por obra, una sola vuelta | Sin fijar | `scripts/perf/medir.py`, antes y después de cada arreglo | 1, 2, 9 |
| OKR-2 | Procesador al deslizar portadas | Biblioteca: 13,6 s en 9,4 s. Extensión: 24,7 s en 19,8 s | Sin fijar | `scripts/perf/medir.py`, recorridos X-02 y X-10 | 3, 6, 7 |
| OKR-3 | Procesador con la app quieta, abierta y en segundo plano | 7,0 s en 5 minutos | Menos de 1 s en 5 minutos | `scripts/perf/medir.py`, recorrido QUIETA; el segundo plano, aparte | 4, 5 |
| OKR-4 | Procesador de una ficha quieta con un capítulo en cola | 10,95 s en 8 s | Menos de 0,1 s en 8 s | `utime` + `stime` con la cola en pausa | 8 |
| OKR-5 | Procesador de la búsqueda global en todas las extensiones | 32 y 40 s en ~60 s; en otra tanda, ~16 s en 100 s | Sin fijar | `scripts/perf/cargas.py`, C-BUSQUEDA | 10 |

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
- **REQ-08 (OKR-4) — Espera sin gasto:** MIENTRAS un capítulo está en cola sin descargarse, su indicador no deberá animarse.
- **REQ-09 (OKR-1) — Causa del gasto al actualizar:** La investigación deberá decir qué funciones gastan el procesador al actualizar la biblioteca, y cuántas veces corre su consulta.
- **REQ-10 (OKR-5) — Causa del gasto al buscar:** La investigación deberá decir qué funciones gastan el procesador en la búsqueda global, y cuándo termina.

## Story Coverage Matrix

En orden de construcción.

| Story | Issue | Chunky Vertical Slice | Requirements Covered | Binding Invariants | OKRs Moved |
| --- | --- | --- | --- | --- | --- |
| **5** | #29 | La barra de desplazamiento deja de gastar con la app quieta. Terminado | REQ-05 | INV-2 | OKR-3 |
| **8** | #38 | Un capítulo en cola deja de gastar mientras espera | REQ-08 | INV-2 | OKR-4 |
| **9** | #39 | Investigar qué gasta el procesador al actualizar la biblioteca | REQ-09 | INV-2 | OKR-1 |
| **10** | #40 | Investigar qué gasta el procesador en la búsqueda global | REQ-10 | INV-2 | OKR-5 |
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
- Decision: 2026-12-25 — el dueño aprobó sumar #38, #39 y #40 después de la segunda medición. #38 va primero porque su causa está confirmada; #39 va antes que #25 y #26 porque dirá cuánto pesan.
- Decision: 2026-12-24 — el dueño eligió no repetir los recorridos del lector y dejar aclarado que son orientativos.
- Assumption: los requisitos, los invariantes y la meta de OKR-3 no se revisaron uno por uno con el dueño.
- Unknown: cuánto se ahorra en el celular con la copia chica. En una PC son unas 12 veces menos trabajo, pero Android ya achica parte de cada imagen.
- Unknown: qué consultas gastan al leer y al actualizar, y cuántas veces se repiten. Hacen falta marcas en una versión de prueba.
- Parked: rehacer el perfil de precompilación, que es el de Mihon y no incluye código de Minfus. Conviene después del actualizador precompilado.
- Parked: medir una noche entera en segundo plano, si Android vuelve a cerrar la app.
