# Minfus

> Mihon mi rey, quería ver si podía hacer funcionalidades que me parecieron cool y son más especificas

Lector de manga, webtoons y cómics para Android (8.0 o superior). Es un fork personal de
[Mihon](https://github.com/mihonapp/mihon) para sumarle integraciones y funciones propias.

## Diferencias con Mihon

- Nombre, ícono y color de acento propios.
- `applicationId` propio (`io.github.jordansep.minfus`): se instala al lado de Mihon sin pisarlo, y cada app guarda sus
  propios datos. Para pasar la biblioteca, hacé una copia de seguridad en Mihon y restaurala en Minfus.
- Busca actualizaciones en los releases de Minfus, no en los de Mihon, y solo en los APK de esos releases (ver
  [Releases y actualizaciones](#releases-y-actualizaciones)).
- Sin estadísticas de uso: apuntaban a los servidores de Mihon. Se apagan en `gradle.properties`.
- Reconoce tus obras al explorar cualquier extensión, aunque las hayas guardado desde otra: las marca con el ícono
  de biblioteca y el capítulo en el que vas en AniList o MyAnimeList, o con un signo de pregunta si la coincidencia es
  dudosa.
- Al abrir una obra reconocida, la vincula a la que tenés en la biblioteca, sin guardarla dos veces: si la coincidencia
  es segura se vincula sola y podés deshacerlo, y si es dudosa te pregunta. Las dos fichas muestran el vínculo y
  permiten quitarlo.
- Reconoce también las obras de tus listas de AniList y MyAnimeList que todavía no guardaste: las marca con el logo de
  la lista, o con un ícono de "en seguimiento" si están en las dos, y tu capítulo. Al agregarlas quedan vinculadas a
  esas listas y leídas hasta donde vas, sin cambiar nada en ellas. Si puede ser otra obra, antes te pregunta. Las listas
  se piden al abrir la app, al iniciar sesión y cada vez que se actualiza la biblioteca, y se guardan en el teléfono.
- Muestra en la ficha de una obra si está en curso, en hiatus, terminada, cancelada o por salir según tus listas de
  AniList y MyAnimeList, en lugar del estado que da la extensión. Si no coinciden, dice qué informa cada una.
- Marca con un punto las portadas de tu biblioteca, según esas mismas listas: verde si la obra terminó y la leíste toda,
  ámbar si está en hiatus y rojo si se canceló. Si las listas no coinciden, no hay punto.

## Compilar

**En GitHub Actions.** Cada push a `main` y cada pull request corren el workflow *Build & Test*: revisa el formato,
corre las pruebas y las migraciones de la base y arma el APK. El APK queda en la corrida, en *Artifacts*, como
`arm64-v8a-<commit>`.

El APK se firma con la clave fija de los secretos del repo (ver [Clave de firma](#clave-de-firma)), así que se instala
encima de un release y al revés. Sin los secretos, como en los pull requests desde un fork, se firma con la clave de
depuración del runner, que cambia entre corridas. Estos APK no buscan actualizaciones.

**En tu compu.** Con Android Studio y JDK 21:

```sh
./gradlew assembleDebug   # APK de prueba en app/build/outputs/apk/debug/
./gradlew check           # formato, lint, pruebas y migraciones
```

## Releases y actualizaciones

Cada push a `main` que pasa *Build & Test* dispara el workflow *Minfus release*, que publica un prerelease
`r<cantidad de commits>` en [Releases](https://github.com/jordansep/minfus/releases) con dos APK firmados con la clave
fija: `minfus-arm64-v8a-r<n>.apk`, el de casi cualquier celular, y `minfus-r<n>.apk`, universal. Un push que solo
cambia archivos `.md` no corre *Build & Test* y no publica nada.

Solo esos APK buscan actualizaciones: al abrir la app y en Más → Acerca de → *Buscar actualizaciones*. Debajo, el
interruptor *Include prereleases* elige qué se ofrece:

- Prendido, como viene: el release más nuevo, sea prerelease o estable.
- Apagado: solo releases estables.

La app lee los releases sin token, así que el repo tiene que ser público.

**Al cerrar una épica**, su último prerelease pasa a estable: en Releases, editalo, destildá *Set as a pre-release*,
tildá *Set as the latest release* y guardá. También se lo podés pedir a Claude.

### Clave de firma

Los releases y los APK de CI se firman con una clave fija, para que cada uno se instale encima del anterior. Se crea una
sola vez, con `keytool`, que viene con el JDK:

```sh
keytool -genkeypair -v -keystore minfus.keystore -alias minfus -keyalg RSA -keysize 4096 -validity 10000
base64 -w 0 minfus.keystore > minfus.keystore.b64   # en macOS: base64 -i minfus.keystore -o minfus.keystore.b64
```

Creala fuera de la carpeta del repo, para no subirla por error. En GitHub, en Settings → Secrets and variables →
Actions, guardá cuatro secretos:

| Secreto              | Valor                                                    |
|----------------------|----------------------------------------------------------|
| `SIGNING_KEY`        | el contenido de `minfus.keystore.b64`                    |
| `KEY_STORE_PASSWORD` | la contraseña que pediste a `keytool`                    |
| `ALIAS`              | `minfus`                                                 |
| `KEY_PASSWORD`       | la misma contraseña (`keytool` usa una sola por defecto) |

Guardalos antes de mergear a `main`: sin ellos, *Minfus release* falla. Después de guardarlos, se puede volver a
correr desde *Actions*.

Guardá una copia de `minfus.keystore` y de la contraseña en un lugar seguro, fuera del repo, y borrá
`minfus.keystore.b64`. Si la clave se pierde, ningún APK nuevo se instala encima del que tengas: hay que volver a hacer
el paso de abajo con una clave nueva.

### Pasar a la clave fija

Una sola vez: el Minfus que tenés instalado se firmó con una clave de depuración del runner, así que el primer release
no se instala encima.

1. En Más → Ajustes → Datos y almacenamiento, tocá *Crear una copia de seguridad*.
2. Desinstalá Minfus.
3. Instalá `minfus-arm64-v8a-r<n>.apk` del último release.
4. En Más → Ajustes → Datos y almacenamiento, tocá *Restaurar copia de seguridad*.

Desde ahí, cada release y cada APK de CI se instala encima, con la biblioteca.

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
