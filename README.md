# Minfus

> Mihon mi rey, quería ver si podía hacer funcionalidades que me parecieron cool y son más especificas

Lector de manga, webtoons y cómics para Android (8.0 o superior). Es un fork personal de
[Mihon](https://github.com/mihonapp/mihon) para sumarle integraciones y funciones propias.

## Diferencias con Mihon

- Nombre, ícono y color de acento propios.
- `applicationId` propio (`io.github.jordansep.minfus`): se instala al lado de Mihon sin pisarlo, y cada app guarda sus
  propios datos. Para pasar la biblioteca, hacé una copia de seguridad en Mihon y restaurala en Minfus.
- Sin aviso de actualizaciones ni estadísticas de uso: los dos apuntaban a los servidores de Mihon. Se apagan en
  `gradle.properties`.
- Reconoce tus obras al explorar cualquier extensión, aunque las hayas guardado desde otra: las marca con el ícono
  de biblioteca y el capítulo en el que vas en AniList o MyAnimeList, o con un signo de pregunta si la coincidencia es
  dudosa.
- Al abrir una obra reconocida, la vincula a la que tenés en la biblioteca, sin guardarla dos veces: si la coincidencia
  es segura se vincula sola y podés deshacerlo, y si es dudosa te pregunta. Las dos fichas muestran el vínculo y
  permiten quitarlo.

## Compilar

**En GitHub Actions.** Cada push a `main` y cada pull request corren el workflow *Build & Test*: revisa el formato,
corre las pruebas y las migraciones de la base y arma el APK. El APK queda en la corrida, en *Artifacts*, como
`arm64-v8a-<commit>`.

El APK se firma con la clave de depuración del runner, que no es fija. Si cambia entre corridas, un APK nuevo no se
instala encima del anterior: hacé una copia de seguridad, desinstalá y restaurá. Se arregla guardando una clave fija en
los secretos del repo.

**En tu compu.** Con Android Studio y JDK 21:

```sh
./gradlew assembleDebug   # APK de prueba en app/build/outputs/apk/debug/
./gradlew check           # formato, lint, pruebas y migraciones
```

## Traer los cambios de Mihon

```sh
git remote add upstream https://github.com/mihonapp/mihon.git   # una sola vez
git fetch upstream
git merge upstream/main
```

Si hay conflictos en este README, en el ícono, en `gradle.properties` o en la sección *AI disclosure* de `AGENTS.md`,
quedate con la versión de Minfus. Para que los merges sean fáciles, los cambios propios tocan lo menos posible del
código de Mihon: los recursos del ícono conservan sus nombres y las funciones nuevas conviene sumarlas en archivos
propios.

## Agentes de IA

Mihon trae `AGENTS.md` (y `CLAUDE.md`, que lo incluye) con sus reglas para agentes de IA: arquitectura, verificación
y cómo atribuir los commits. Siguen valiendo acá mientras no las cambies.

Una ya cambió: en Minfus, el autor de cada commit es siempre el dueño del repo y el agente figura siempre como
coautor, sin importar quién lideró el cambio. Lo que se mande a Mihon sigue sus reglas de atribución.

Otra también: Weblate solo traduce los textos de Mihon, así que los propios de Minfus van en `strings_minfus.xml`,
escritos a mano en inglés y en castellano.

## Aviso

Esta app no aloja contenido ni tiene relación con los sitios de donde lo obtienen las extensiones.

## Licencia

Apache 2.0, igual que Mihon. Ver [LICENSE](./LICENSE).

<pre>
Copyright © 2015 Javier Tomás
Copyright © 2024 Mihon Open Source Project

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
</pre>
