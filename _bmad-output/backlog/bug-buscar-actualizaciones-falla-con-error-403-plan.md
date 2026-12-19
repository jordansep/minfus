---
title: 'Buscar actualizaciones por la web de GitHub cuando la API está limitada'
type: bugfix
ticket: '1'
created: '2026-12-19'
status: built
baseline_revision: '433af9db1d065d8ab37b2369e73e1d5b58709faa'
route: full
route_source: auto
risk: low
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** BUG-01, BUG-02, BUG-03, BUG-04

**Problem:** Cuando la conexión agota las 60 consultas por hora de la API de GitHub sin cuenta, la API responde 403 y Minfus muestra solo "HTTP error 403", sin ofrecer la versión nueva. La búsqueda automática falla igual, en silencio.

**Approach:** Ante ese límite, Minfus busca por la web de GitHub, que no cuenta para él. Con versiones de prueba, el feed `releases.atom` da el tag más nuevo. Sin ellas, `releases/latest/download/` lleva a la última estable. En los dos casos se lee un `release.json` que el workflow adjunta a cada release: es la misma respuesta de la API, con las mismas notas y APK. Si la web también falla, el aviso dice que GitHub limitó las búsquedas y a qué hora se puede volver a buscar, con la hora que da `x-ratelimit-reset`.

**Decisiones del dueño (2026-12-19, del ticket):** buscar por otro camino de GitHub y, si falla, avisar el límite con la hora. La pantalla de versión nueva muestra las mismas notas de hoy. La búsqueda automática sigue sin avisos. Riesgo bajo.

## Boundaries & Constraints

**Always:**
- Sin límite, todo queda igual que en r8397: primero la API, con las mismas URLs.
- La web se usa solo cuando la API responde 403 o 429 con `x-ratelimit-remaining: 0`. Cualquier otro error falla como hoy.
- La app no usa token.
- La búsqueda automática no muestra avisos.
- Los textos nuevos van en `strings_minfus.xml`, en `base/` y en `es/`.

**Never:**
- Tocar `gradle/`, la comparación de versiones de `GetApplicationRelease` o `MainActivity`.
- Leer el HTML de la página de versiones o convertir notas HTML a Markdown.
- Reintentar la API o esperar a que se libere el límite.
- Agregar un `Result` nuevo a `GetApplicationRelease`, porque `MainActivity` tendría que manejarlo.

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| BUG-01 | A mano, con versiones de prueba | API limitada; el feed trae r815 primero, con su `release.json`; instalada r800; interruptor prendido | Ofrece r815, con las notas y el APK de `release.json` | No error expected |
| BUG-01 | Interruptor apagado | API limitada; `releases/latest/download/release.json` da la estable r790; instalada r800 | "No new updates available" | Un 404 ahí significa que no hay estable: mismo resultado |
| BUG-01 | Al día | API limitada; la más nueva es r800, la instalada | "No new updates available" | No error expected |
| BUG-01 | Instalar | API limitada; se acepta r815 | `downloadLink` es el mismo APK que daría la API | No error expected |
| BUG-01 | Automática | API limitada al abrir la app; hay una versión más nueva | Aparece la pantalla de versión nueva, porque usa el mismo `checkForUpdate` | Si falla, no hay aviso, como hoy |
| BUG-02, BUG-03 | La web también falla | API limitada con reset T; el feed o `release.json` fallan (404, sin red, otro error) | El aviso dice que GitHub limitó las búsquedas y que se puede probar de nuevo a las T, en hora local y con el formato de hora de la app | Se registra el error de la web |
| — | Sin límite | La API responde normal, o un 403 sin `remaining: 0` | Igual que en r8397 | Un 403 así sigue mostrando "HTTP error 403" |

</frozen-after-approval>

## Code Map

- `data/src/main/java/tachiyomi/data/release/ReleaseServiceImpl.kt` -- `latest()`, `getNewestRelease` (`releases?per_page=1`), `getLatestStableRelease` (`releases/latest`, 404 → null) y `getDownloadLink`. `awaitSuccess()` cierra la respuesta y pierde los headers. Para leer `x-ratelimit-remaining` y `x-ratelimit-reset` hay que usar `await()` y revisar el código a mano. `release.json` se lee con el mismo `GithubRelease` y `parseAs`.
- `core/common/src/main/kotlin/eu/kanade/tachiyomi/network/OkHttpExtensions.kt` -- `await()`, `awaitSuccess()` y `parseAs()`. Sin cambios.
- `domain/src/main/java/tachiyomi/domain/chapter/model/NoChaptersException.kt` -- el lugar donde el dominio guarda sus excepciones.
- `app/src/main/java/eu/kanade/presentation/more/settings/screen/about/AboutScreen.kt` -- el catch de `checkVersion()` muestra un toast con `e.message`. La hora se formatea como en `HistoryItem.kt:77`: `Instant.toTimestampString(UiPreferences.timeFormat(uiPreferences.timeFormat.get(), Locale.getDefault(), DateFormat.is24HourFormat(context)))`. `toTimestampString` está en `util/lang/DateExtensions.kt`, y las preferencias salen de `context.appGraph.uiPreferences`, como en `getFormattedBuildTime`.
- `app/src/main/java/eu/kanade/tachiyomi/ui/main/MainActivity.kt:436` -- la búsqueda al abrir atrapa `Exception` y solo la registra. Sin cambios.
- `.github/workflows/minfus-release.yml` -- el paso "Publish prerelease" (softprops, notas generadas). Los pasos se saltean con `steps.tag.outputs.exists`.
- `data/src/test/java/tachiyomi/data/release/ReleaseServiceImplTest.kt` -- un interceptor que responde por URL, `arguments()` y la plantilla `release()`. Usa el APK FOSS, porque `Build.SUPPORTED_ABIS` es null en las pruebas.
- `data/build.gradle.kts` -- `implementation(libs.jsoup)`, que ya está en el catálogo, para leer el feed Atom.

Probado en vivo desde acá: `releases/latest/download/<archivo>` responde 404 mientras no hay estable, y `releases/download/r8399/<apk>` redirige al APK. Lo que no se puede probar: el proxy de esta sesión bloquea `releases.atom`, así que el formato del feed se toma de su formato conocido.

## Tasks & Acceptance

**Execution:**
- [x] `domain/src/main/java/tachiyomi/domain/release/model/GitHubRateLimitException.kt` (nuevo) -- `GitHubRateLimitException(val retryAt: Instant)`, con `kotlin.time.Instant` y un KDoc que diga cuándo se lanza. -- El dominio es el único tipo que ven tanto `data` como la UI.
- [x] `data/src/main/java/tachiyomi/data/release/ReleaseServiceImpl.kt`, `data/build.gradle.kts` -- Las llamadas a la API lanzan `GitHubRateLimitException` con el reset cuando GitHub responde 403 o 429 con `x-ratelimit-remaining: 0`. `latest()` la atrapa y busca por la web. Con versiones de prueba, toma el tag del primer `entry > link` de `https://github.com/<repo>/releases.atom` y lee `https://github.com/<repo>/releases/download/<tag>/release.json`. Sin ellas, lee `https://github.com/<repo>/releases/latest/download/release.json`, y un 404 significa que no hay estable. Si la web lanza un error, `latest()` relanza la excepción original con ese error como suppressed. `CancellationException` se relanza tal cual. `getDownloadLink` mira solo los assets `.apk`.
- [x] `.github/workflows/minfus-release.yml` -- Agregar un paso después de publicar, con el mismo `if`: `gh api repos/<repo>/releases/tags/<tag> > release.json`, después `gh release upload <tag> release.json --repo <repo>`, con `GH_TOKEN: ${{ github.token }}`.
- [x] `AboutScreen.kt`, `i18n/src/commonMain/moko-resources/{base,es}/strings_minfus.xml` -- Atrapar `GitHubRateLimitException` antes que `Exception`, mostrar un toast largo con `update_check_rate_limited` y la hora, y registrarlo. EN: "GitHub limited update checks. Try again at %1$s". ES: "GitHub limitó las búsquedas de actualizaciones. Probá de nuevo a las %1$s".
- [x] `ReleaseServiceImplTest.kt` -- Una prueba por fila de la matriz, incluido el 403 sin `remaining: 0`. El fake responde a `api.github.com` con 403 y los headers del límite.
- [x] `README.md`, `CHANGELOG.md` -- En "Releases y actualizaciones", decir que cada release lleva `release.json` y para qué. En `CHANGELOG.md`, una línea `Fixed` en palabras simples.

**Acceptance Criteria:**
- CUANDO el workflow publica un release, ese release deberá llevar `release.json` con la misma respuesta que da la API para él.
- BUG-04: CUANDO las pruebas nuevas corren sobre `baseline_revision`, deberán fallar, y con el arreglo deberán pasar.
- MIENTRAS `getDownloadLink` elige el APK, `release.json` no deberá reemplazar al APK universal.

## Implementation Notes

- `ReleaseServiceImpl`: las dos llamadas a la API usan `awaitApiSuccess()`, que lanza `GitHubRateLimitException` con 403 o 429, `x-ratelimit-remaining: 0` y un `x-ratelimit-reset` legible; si falta el reset, sigue siendo `HttpException`. `getReleaseFromWebsite` atrapa todo menos `CancellationException` y relanza la excepción de la API con el error de la web como suppressed.
- El feed se lee con jsoup en modo XML (`Parser.xmlParser()`), y el tag es lo que sigue a la última `/` del `href` del primer `entry > link`.
- Pruebas: 10 nuevas. Sobre el `ReleaseServiceImpl` de `baseline_revision` (con solo `GitHubRateLimitException` agregada para compilar) fallan 9 con `HttpException`; la de "403 con consultas restantes" pasa también ahí, porque cuida que ese caso siga igual.
- El filtro `.apk` no tiene prueba que falle sin él: las pruebas usan el APK FOSS porque `Build.SUPPORTED_ABIS` es null, y la clave `null` del APK universal solo se usa fuera de FOSS. La prueba de instalar sí pone `release.json` entre los assets de la API.
- No se pudo leer un `releases.atom` real: el proxy de esta sesión también lo bloqueó. El fixture sigue el formato conocido, con los `link` del `feed` antes de las entradas.
- Después de la revisión, el paso que adjunta `release.json` ya no lleva el `if` de los otros pasos, al revés de lo que decía la tarea. Corre también en los reruns y usa `--clobber`, así un release cuyo adjunto falló lo recibe al volver a correr el workflow. Un feed sin releases ahora es una falla de la web y lleva al aviso del límite, en lugar de "No new updates available".

## Plan Change Log

## Review Triage Log

### 2026-12-19 — Revisión (quick)
- veredictos: 8 hallazgos. high 0, medium 1, low 5, false 2, maybe-false 0.
- `[medium]` `[patch]` `getNewestReleaseFromWebsite`: si el feed responde 200 pero sin `entry > link`, `?: return null` contesta "No new updates available" en vez del aviso del límite (BUG-02, BUG-03). Es real: la app salió de un release, así que un feed vacío es una falla de la web, y el formato del feed no se pudo comprobar acá. Arreglo: lanzar un error en lugar de devolver null.
- `[low]` `[patch]` `minfus-release.yml`: si "Publish prerelease" anda y el paso nuevo falla, el rerun encuentra el release (`exists=true`) y saltea todo, así que ese release queda sin `release.json`. Cuando se promueve, un 404 en `releases/latest/download/release.json` se lee como "no hay estable". Es real: lo confirman las condiciones de los pasos. Arreglo: que el paso nuevo corra también en los reruns, con `--clobber`.
- `[low]` `[patch]` `ReleaseServiceImplTest`: nadie lee `forceCheck` (solo `AppUpdateChecker` lo pasa), así que el `forceCheck = true` del helper y el `.copy(forceCheck = false)` no hacen nada, y el nombre "On the automatic check" promete más de lo que prueba. Arreglo: sacar las dos cosas y nombrar la prueba por lo que comprueba.
- `[low]` `[patch]` `CHANGELOG.md`: "HTTP error 403" es un término técnico, y AGENTS.md pide palabras simples. Arreglo: reescribir la línea sin el código.
- `[low]` `[reject]` El filtro `.apk` no tiene una prueba que falle sin él. Es real, pero probarlo pide Robolectric o una costura para los ABI, y el filtro se comprobó leyendo el código. Es poco probable que alguien se tope con esto.
- `[low]` `[reject]` `awaitApiSuccess` construye sus excepciones después de reanudar, así que pierde la pila de llamadas que guarda `awaitSuccess`. Es real, pero solo empeora un poco el log de errores de la API que no son el límite. Arreglarlo agrega código para capturar la pila, por un caso que casi nadie va a ver.
- `[low]` `[reject]` Sin dispositivo ni emulador: esta máquina no tiene KVM, así que no se puede arreglar desde acá. Se le avisa al dueño en la entrega como no comprobado. La parte de "no se sabe si `./gradlew check` pasó" es falsa: pasó, con BUILD SUCCESSFUL.
- `[false]` BUG-04 no se cumpliría porque la prueba del 403 con consultas restantes pasa sobre `baseline_revision`. Esa prueba cubre la fila "Sin límite", donde lo esperado es justamente lo que ya hace el baseline, así que no puede fallar ahí. Las 9 pruebas de las filas del error sí fallan sobre el baseline, y se volvió a comprobar en esta sesión.

## Design Notes

- **Por qué `release.json`:** la web da las notas solo en HTML (en el feed o en la página), y la decisión pide las mismas notas de hoy, que vienen en Markdown y solo las da la API. Una copia de la respuesta de la API se lee con el mismo `GithubRelease` y la misma elección de APK, así que la pantalla queda idéntica. Los releases anteriores al arreglo (r8397 y r8399) no la tienen. Da igual: la app instalada en esos releases tampoco tiene el otro camino.
- **Filtro `.apk`:** `release.json` no nombra ningún ABI, así que quedaría en la clave `null` junto al APK universal y, por estar último, lo reemplazaría en los celulares que no son arm64.
- **Una sola excepción:** la llamada a la API la lanza, y `latest()` la deja salir solo si la web también falla. Así About ve un solo tipo.
- **429:** la documentación de GitHub dice que el límite principal responde 403 o 429, con `remaining` en 0.

## Verification

**Commands:**
- `./gradlew :data:testDebugUnitTest --tests tachiyomi.data.release.ReleaseServiceImplTest` -- expected: todas pasan, y las nuevas fallan con el código de `baseline_revision`.
- `./gradlew check` -- expected: BUILD SUCCESSFUL, sin warnings nuevos de Kotlin ni de lint en los archivos tocados.
- `python3 -c "import yaml,sys; yaml.safe_load(open(sys.argv[1]))" .github/workflows/minfus-release.yml` -- expected: el workflow se puede leer.

**Manual checks (if no CLI):**
- Esta máquina no tiene KVM ni emulador, así que el aviso con la hora no se ve en un dispositivo. Lo revisa el dueño, si logra que la web también falle.
- En el celular, con el límite agotado, el dueño corre las filas de búsqueda a mano, interruptor e instalar. Necesita instalado un release que ya traiga el arreglo y otro más nuevo publicado después.
