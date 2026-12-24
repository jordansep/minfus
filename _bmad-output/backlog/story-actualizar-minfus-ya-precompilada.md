---
id: 1
type: story
title: "Actualizar Minfus ya precompilada"
after: []
refined: true
hitl: true
risk: high
---

# Actualizar Minfus ya precompilada

## Description

Hoy cada actualización hecha desde Minfus deja la app sin compilar, y abre más lento hasta que Android la compila por su cuenta. Con esta historia, el actualizador baja junto al APK su archivo `.dm` (el perfil que le dice a Android qué compilar al instalar) e instala los dos juntos. Si el `.dm` falta o falla, la actualización se instala igual, como hoy. Una persona prueba en su celular dos actualizaciones seguidas.

## Requirements

1. **Versión publicada con su perfil**
   **Given** un cambio en `main` que pasó *Build & Test*
   **When** se publica la versión
   **Then** cada APK publicado tiene un `.dm` generado a partir de ese mismo build
   **And** si el `.dm` no se puede generar, la publicación falla con un error visible y no sale una versión sin él

2. **Las versiones ya instaladas siguen actualizando**
   **Given** una Minfus anterior a esta historia, en un celular arm64 o de otra arquitectura
   **When** busca actualizaciones y la versión nueva incluye archivos `.dm`
   **Then** baja el APK que le corresponde, nunca un `.dm`, sin importar el orden en que GitHub liste los archivos

3. **Instalación precompilada**
   **Given** Android 12 o posterior y una versión nueva con `.dm`
   **When** la persona toca «Instalar» en la pantalla de actualización
   **Then** Android instala el APK y su `.dm` juntos, y la app queda compilada con el perfil (`speed-profile`) antes de abrirla por primera vez
   **And** se conservan la biblioteca y los ajustes

4. **Sin perfil, se actualiza igual**
   **Given** una versión sin `.dm`, un `.dm` que no se pudo bajar, o un Android anterior a 12
   **When** la persona actualiza
   **Then** se instala solo el APK, sin mostrar un error

5. **Android rechaza el perfil**
   **Given** un `.dm` dañado o que no corresponde al APK
   **When** falla la instalación de los dos juntos
   **Then** Minfus reintenta una sola vez con el APK solo, y la actualización se instala

6. **Cancelar o fallar no obliga a bajar de nuevo**
   **Given** una actualización ya descargada
   **When** la persona cancela la confirmación de Android, o la instalación falla también con el APK solo
   **Then** la versión instalada sigue funcionando y la pantalla permite volver a tocar «Instalar» sin descargar otra vez
   **And** si falló, la pantalla lo dice; si la persona canceló, no muestra un error

7. **Volver a la app**
   **Given** una actualización instalada, que cierra Minfus
   **When** termina
   **Then** una notificación avisa que Minfus se actualizó, y al tocarla se abre la app

Verify: en el celular, instalar una versión con esta historia y actualizar desde ella a otra posterior. `adb shell dumpsys package dexopt` muestra Minfus en `speed-profile` antes de abrirla, y la mediana de 7 arranques en frío queda cerca de los 725 ms medidos con `.dm`, no de los 1038 ms sin compilar.

## Boundaries

- Must not change: cuándo se ofrece una actualización, «Incluir versiones preliminares», omitir una versión y abrirla en el navegador.
- Must not change: la instalación y actualización de extensiones.
- Must not change: la firma, el identificador y el número de versión de la app.
- Must not change: el progreso de la descarga avanza de 0 a 100 una sola vez, aunque se bajen dos archivos.
- Must not change: los textos nuevos van en castellano y en inglés.
- Out: sumar las pantallas propias de Minfus al perfil; el publicado es el de Mihon.
- Out: el `.dm` para Android 9 a 11, que usa otro formato. Android 8 no lo admite.
- Out: bajar o instalar actualizaciones sin que la persona lo pida.

## References

- plan — _bmad-output/plan-own-app-updates.md, sections Intent and Boundaries & Constraints

## Notes

- Fuente: engram #50, «Minfus instalada con .dm queda precompilada: mediciones y plan del actualizador» (2026-12-24). Medianas de 7 arranques en frío en un moto g72 con Android 13: sin compilar, 1038 ms y 5,8 s de CPU; compilada a mano, 717 ms y 3,1 s; instalada con `.dm`, 725 ms y 4,3 s.
- La mejora se ve recién en la segunda actualización: a la primera versión con esta historia la instala el actualizador viejo.
- Trampa del criterio 2: las versiones instaladas eligen el archivo por la arquitectura en su nombre, y lo que no la lleva cuenta como APK universal. Un `.dm` con `-arm64-v8a` en el nombre puede reemplazar al APK de arm64, y uno sin arquitectura, al universal. No filtran por extensión.
- Android empareja los dos archivos por nombre dentro de la instalación: `base.apk` con `base.dm`.
- Control extra por riesgo alto: antes de ofrecer la versión a todos, actualizar a ella desde r8442, que tiene el actualizador viejo.
- Decision: 2026-12-24 — historia y riesgo alto aprobados por el dueño.
- Decision: 2026-12-24 — el `.dm` alcanza solo a Android 12 y posteriores.
- Decision: 2026-12-24 — Minfus le pide a Android instalar sin una segunda confirmación, porque la persona ya tocó «Instalar»; si Android igual la pide, se muestra.
- Decision: 2026-12-24 — la notificación del criterio 7 reemplaza al botón «Abrir» que hoy ofrece el instalador de Android.
- Open question: la prueba del `.dm` se hizo con `adb`; falta comprobar que funciona cuando instala la propia app. Es lo primero que se prueba en la construcción. Si no funciona, se frena y se avisa al dueño.
- Open question: si el APK universal y el de arm64 pueden compartir un mismo `.dm`.
