# Métricas de rendimiento de Minfus

Lista para medir el rendimiento general, por categoría y por funcionalidad. Fecha: 2026-12-24. Estado: borrador, sin aprobar.

## Cómo se mide

**Instrumentos**

| Código | Instrumento | Alcance |
| --- | --- | --- |
| A | Comandos de `adb` | Sirve con la versión instalada |
| T | Traza del sistema (`perfetto`) o muestreo (`simpleperf`) | Sirve con la versión instalada: es `profileable` y el celular trae las dos herramientas |
| V | Grabación de pantalla, contando cuadros del toque al contenido | Sirve con la versión instalada; precisión de un cuadro grabado |
| M | Marcas en el código (`trace`) | Necesita una versión de medición; hoy la app no tiene marcas propias |

**Reglas**

- Mismo celular, misma biblioteca, misma versión de Android y el mismo estado de compilación (`dumpsys package dexopt`).
- Batería por encima del 30 %, sin cargar, sin ahorro de batería, con brillo y frecuencia de pantalla fijos, y el celular frío.
- 10 vueltas para arranques y cargas, 5 para recorridos y 3 para actualizaciones. Se informa la mediana y la peor vuelta; la primera se descarta.
- El sitio de la extensión se separa del trabajo de Minfus: cada carga se mide con contenido guardado y en línea.
- Una diferencia cuenta como mejora solo si supera la variación entre vueltas de la misma versión.
- El guion `scripts/perf/medir.py` hace los toques, siempre los mismos, y nadie usa el celular mientras corre. No lee la pantalla durante la medición, porque eso hace trabajar a la app.
- El guion `scripts/perf/cargas.py` mide las cargas por pantalla (C-01 a C-03) y los datos de red (R-03), grabando la pantalla. Grabar gasta: sus números solo se comparan con otros de ese guion.
- La actualización de la biblioteca (X-13) se mide en una sola vuelta: la segunda ya no encontraría capítulos nuevos.
- Los resultados no llevan títulos de obras, cuentas ni direcciones: el repo es público.

**Datos de contexto que se anotan una vez:** versión de Minfus, modelo y Android, frecuencia de pantalla, cantidad de obras, capítulos, descargas, extensiones, páginas vinculadas y tamaño de las listas de los trackers.

## 1. General

| ID | Métrica | Unidad | Cómo | Valor conocido (moto g72) |
| --- | --- | --- | --- | --- |
| G-01 | Procesador en un recorrido fijo de 5 minutos | s | A | Sin medir |
| G-02 | Cuadros tarde en ese recorrido | % | A | 0,9 % en un recorrido anterior, distinto |
| G-03 | Peor cuadro | ms | A | ~250 ms, en el primer minuto |
| G-04 | Memoria máxima y al terminar | MB | A | 410 y 318 en un recorrido anterior |
| G-05 | Datos de red bajados y subidos | MB | A | Sin medir |
| G-06 | Batería estimada para la app | mAh | A | Sin medir |
| G-07 | Tamaño del APK, de los datos y del caché | MB | A | Sin medir |
| G-08 | Cierres por error, por falta de respuesta o por gasto | cantidad | A | 2 por procesador en segundo plano, el 22 y el 23/12 |

## 2. Por categoría

### 2.1 Arranque

| ID | Métrica | Unidad | Cómo | Valor conocido |
| --- | --- | --- | --- | --- |
| A-01 | En frío, hasta el primer cuadro | ms | A | 720 |
| A-02 | En frío, hasta ver la biblioteca cargada (`reportFullyDrawn`) | ms | A | Sin medir |
| A-03 | Tibio y en caliente | ms | A | Sin medir |
| A-04 | Procesador en los primeros 6 segundos | s | A | 3,6 |
| A-05 | Primer arranque tras actualizar, sin precompilar | ms | A | 1038 |
| A-06 | Reparto del procesador: base, extensiones, imágenes, catálogo | % | T | Base 15, catálogo 12, extensiones 8 e imágenes 7, antes del PR #21 |

### 2.2 Fluidez

| ID | Métrica | Unidad | Cómo |
| --- | --- | --- | --- |
| F-01 | Cuadros tarde por pantalla | % | A |
| F-02 | Duración de los cuadros: mediana, 90, 95 y 99 % | ms | A |
| F-03 | Cuadros congelados, de más de 700 ms | cantidad | A |
| F-04 | Trabajo del hilo principal de más de 16 ms seguidos | cantidad y ms | T |
| F-05 | Demora entre el toque y la primera respuesta visible | ms | T, V |

### 2.3 Tiempos de carga

| ID | Métrica | Unidad | Cómo |
| --- | --- | --- | --- |
| C-01 | Del toque al contenido útil, por pantalla, con datos guardados | ms | V, M |
| C-02 | Lo mismo, en línea | ms | V, M |
| C-03 | Parte de la espera que es red | % | T, M |
| C-04 | Portada desde memoria, desde disco y desde la red | ms | M |
| C-05 | Parte de la espera que es animación; el fundido de portadas dura 300 ms | ms | V |

### 2.4 Procesador

| ID | Métrica | Unidad | Cómo |
| --- | --- | --- | --- |
| P-01 | Procesador por funcionalidad | s | A |
| P-02 | App abierta y quieta durante 5 minutos | s | A |
| P-03 | App en segundo plano durante 30 minutos | s | A |
| P-04 | Funciones que más gastan en cada recorrido | % | T |
| P-05 | Código que corre sin compilar | % | T |

### 2.5 Memoria

| ID | Métrica | Unidad | Cómo |
| --- | --- | --- | --- |
| M-01 | Memoria por pantalla | MB | A |
| M-02 | Reparto: Java, nativa y gráficos | MB | A |
| M-03 | Memoria que no vuelve tras repetir 10 veces abrir y cerrar una obra o un capítulo | MB | A |
| M-04 | Pausas por limpieza de memoria | cantidad y ms | T |

### 2.6 Base de datos y disco

| ID | Métrica | Unidad | Cómo |
| --- | --- | --- | --- |
| D-01 | Tiempo de la consulta de la biblioteca (#26) | ms | M |
| D-02 | Veces que se repite por recorrido (#25) | cantidad | M |
| D-03 | Las 10 consultas más lentas y las 10 más repetidas | ms y cantidad | M |
| D-04 | Lectura y escritura en disco por recorrido | MB | T |
| D-05 | Tamaño de la base y de los archivos propios de Minfus | MB | M |
| D-06 | Repaso de la carpeta de descargas: duración y frecuencia | s y cantidad | M |

### 2.7 Red

| ID | Métrica | Unidad | Cómo |
| --- | --- | --- | --- |
| R-01 | Pedidos por funcionalidad | cantidad | M |
| R-02 | Pedidos repetidos por el mismo contenido | cantidad | M |
| R-03 | Datos por funcionalidad | MB | A |
| R-04 | Imágenes que salen del caché | % | M |

### 2.8 Batería y segundo plano

| ID | Métrica | Unidad | Cómo |
| --- | --- | --- | --- |
| B-01 | Batería en 30 minutos de lectura | % y mAh | A |
| B-02 | Trabajos de fondo: cuántos corren y cuánto duran | cantidad y s | A |
| B-03 | Tiempo que la app mantiene despierto el celular | s | A |
| B-04 | Procesador en ventanas de 5 minutos en segundo plano, durante una noche; Android cerró la app con 6,5 y 7 s | s | A |

## 3. Por funcionalidad

En cada fila se toman además procesador (P-01), memoria (M-01) y cuadros tarde (F-01).

| ID | Funcionalidad | Recorrido | Medida propia |
| --- | --- | --- | --- |
| X-01 | Biblioteca: abrir | Volver a la pestaña desde otra | Tiempo hasta ver las portadas |
| X-02 | Biblioteca: deslizar | 25 deslizamientos, con puntos de estado | Cuadros tarde; comparar antes y después del PR #22 |
| X-03 | Biblioteca: buscar, filtrar, ordenar y cambiar de categoría | Una vez cada uno | Tiempo hasta el resultado |
| X-04 | Ficha de una obra | Abrir una con pocos y otra con más de 500 capítulos | Tiempo hasta ver los capítulos |
| X-05 | Ficha con páginas vinculadas | Abrir una obra vinculada | Tiempo hasta «Seguir leyendo» |
| X-06 | Lector: abrir un capítulo | Descargado y en línea | Tiempo hasta la primera página |
| X-07 | Lector: pasar páginas | 20 páginas, 3 segundos en cada una | Páginas que muestran espera; repeticiones de la consulta (#25) |
| X-08 | Lector: tira larga | Un capítulo entero, deslizando | Cuadros tarde y memoria máxima |
| X-09 | Lector: cambio de capítulo | Pasar al siguiente | Tiempo hasta la primera página |
| X-10 | Explorar una extensión | Abrir y deslizar 5 pantallas | Tiempo hasta las primeras portadas |
| X-11 | Reconocer tus obras al explorar | Mismo recorrido, con y sin tus listas | Costo por portada |
| X-12 | Búsqueda global | Una palabra en todas las extensiones | Primer resultado y final; consulta hasta 5 extensiones a la vez |
| X-13 | Actualizar la biblioteca | Una misma categoría | Duración, segundos de procesador por obra y repeticiones de la consulta |
| X-14 | Listas de los trackers | Pedido de las listas completas | Duración, datos y procesador |
| X-15 | Descargas | Un capítulo y luego 10 | Duración y procesador por página |
| X-16 | Actualizaciones e Historial | Abrir y deslizar | Tiempo hasta ver la lista |
| X-17 | Extensiones | Abrir la pestaña y actualizar el catálogo | Tiempo hasta ver la lista |
| X-18 | Copia de seguridad | Crear una | Duración, tamaño y memoria máxima |
| X-19 | Más, Ajustes y Estadísticas | Abrir cada una | Tiempo hasta el contenido |
| X-20 | Widget de actualizaciones | Con el widget puesto | Procesador durante una actualización |

Restaurar una copia y migrar obras quedan fuera de la medición en el celular del dueño, porque cambian sus datos. Se miden en el emulador.

## 4. Orden sugerido

1. **Tanda 1, sin cambiar la app (A y T):** G-01 a G-08, A-01 a A-06, F-01 a F-04, P-01 a P-03, M-01 y M-02, sobre X-01, X-02, X-04, X-06 a X-08, X-10 y X-13.
2. **Tanda 2, en segundo plano:** P-03, B-02 a B-04, durante una noche.
3. **Tanda 3, con marcas en el código (M):** cargas por pantalla, base de datos, red y repaso de descargas.
4. **Tanda 4:** las funcionalidades que falten.

La tabla de resultados sale de la tanda 1. Las metas se fijan después de tener esos valores, no antes.
