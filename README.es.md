<p align="center"><img src="docs/assets/jellyvault-logo.png" width="128" alt="Logotipo de JellyVault"></p>
<h1 align="center">JellyVault</h1>
<p align="center">Tu biblioteca de Jellyfin con una pantalla de inicio de plataforma de streaming en Android TV: descubrimiento con TMDB y solicitudes a Radarr/Sonarr desde el sofá.</p>
<p align="center">
  <img src="https://img.shields.io/badge/platform-Android%20TV%20%7C%20Fire%20TV-7B4DFF" alt="Plataforma: Android TV y Fire TV">
  <img src="https://img.shields.io/badge/Android-6.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 6.0 o posterior">
  <img src="https://img.shields.io/badge/works%20with-Jellyfin%2010.10%20%7C%2010.11-00A4DC?logo=jellyfin&logoColor=white" alt="Compatible con Jellyfin 10.10 y 10.11">
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin y Jetpack Compose">
  <img src="https://img.shields.io/badge/license-GPL--2.0-2ea44f" alt="Licencia: GPL-2.0">
</p>
<p align="center"><a href="README.md">English</a> · <a href="README.fr.md">Français</a> · <b>Español</b> · <a href="README.de.md">Deutsch</a></p>

> **Solo para Android TV y Fire TV.** JellyVault necesita tu propio servidor [Jellyfin](https://jellyfin.org). El
> descubrimiento con TMDB y las solicitudes a Radarr/Sonarr son opcionales: sin ellos funciona como un cliente de
> Jellyfin sin más.

JellyVault convierte tu biblioteca de Jellyfin en una pantalla de inicio al estilo de las plataformas de streaming:
títulos en tendencia, recomendaciones a partir de lo que has visto, estudios y géneros. Los títulos que aún no tienes
se abren en una página completa, y un botón los envía a Radarr o Sonarr. El diseño *Minuit* resulta tranquilo en una
pantalla grande: una barra superior en lugar de un menú lateral, una suave luz ambiental tomada de las imágenes,
controles de cristal y una única escala tipográfica.

**Ayuda:** la [guía de usuario](docs/help/es.md) explica la instalación, la navegación, la clave de TMDB, Radarr/Sonarr,
las solicitudes, las valoraciones, Trakt y MDBList, el sonido en los altavoces del televisor, las actualizaciones y la
solución de problemas.

![JellyVault, pantalla de inicio](docs/screenshots/home.jpg)

## Qué hace JellyVault

- **Inicio en filas**: continuar viendo, tendencias con un top 10, *Because you watched…* (hasta 20 títulos por fila; el
  título de partida cambia a lo largo de la semana), *Movies for you*, tus directores favoritos, tu lista de seguimiento
  de TMDB y estantes temáticos. Al arrancar, la última pantalla de inicio aparece al instante y luego se actualiza en
  segundo plano.
- **Páginas de descubrimiento** para películas y series: recomendaciones, géneros, estudios y sagas o cadenas, y filas
  de tendencias por plataforma de streaming.
- **Páginas de título a pantalla completa** con reparto, tráiler (el de TMDB cuando tu servidor no tiene ninguno), *More
  like this* y reproducción de la copia que ya tienes. Las páginas de series cambian de temporada sin salir de la página,
  muestran los episodios y retoman donde lo dejaste. El botón ⋯ abre un panel lateral con todas las demás acciones:
  visto, favoritos, versión, audio y subtítulos, eliminar.
- **Solicitudes**: una película a Radarr, una serie, una temporada o todas las temporadas a Sonarr, con el estado de la
  descarga en la página del título.
- **Búsqueda** en tu biblioteca y en TMDB a la vez, con un teclado integrado o con el micrófono. Antes de escribir ya
  están todos los géneros, de películas o de series, con tus géneros favoritos primero.
- **Vinculación de la cuenta de TMDB**: tus valoraciones y tu lista de seguimiento alimentan las recomendaciones y
  marcan como vistos los títulos valorados.
- **Fuentes opcionales**: con una clave gratuita de [Trakt](https://trakt.tv), las filas *Trending on Trakt*, *Most
  anticipated* y *Popular on Trakt*; con una clave gratuita de [MDBList](https://mdblist.com), las valoraciones de IMDb,
  Rotten Tomatoes, Metacritic y Letterboxd en las páginas de título y las filas *IMDb Top 250*.
- **Sonido estéreo para los altavoces de la tele**: las pistas 5.1 y 7.1 se mezclan en estéreo en la tele manteniendo
  las voces claras, con un modo opcional *Boost voices* para los diálogos tapados por la música.
- **Cliente de Jellyfin**: vistas de biblioteca, reproducción con ExoPlayer, HDR y Dolby Vision, subtítulos, TV en
  directo, música, trickplay.
- **Idiomas**: interfaz en inglés y francés; los títulos, sinopsis y géneros de TMDB siguen el idioma de la interfaz.

![JellyVault, página de título](docs/screenshots/title.jpg)

![JellyVault, solicitud de una serie](docs/screenshots/request.jpg)

![JellyVault, más opciones](docs/screenshots/options.jpg)

| | |
|---|---|
| ![Because you watched](docs/screenshots/because-you-watched.jpg) | ![Búsqueda](docs/screenshots/search.jpg) |
| Recomendaciones a partir de lo que has visto | Búsqueda en tu biblioteca y en TMDB (✓ = en tu biblioteca) |
| ![Estudios](docs/screenshots/studios.jpg) | ![Géneros](docs/screenshots/genres.jpg) |
| Estudios y sagas | Géneros |

## Privacidad

Todo se queda en el televisor. Tus claves de TMDB, Trakt y MDBList y las direcciones, claves y contraseñas de
Radarr/Sonarr se guardan solo en el dispositivo. JellyVault se comunica con tu servidor Jellyfin, con TMDB, con tus
servidores Radarr/Sonarr, con una lista pública del top 10 semanal y con GitHub para buscar actualizaciones. Trakt y
MDBList solo se contactan cuando introduces sus claves, y solo con identificadores de títulos (ni cuenta, ni biblioteca,
ni dirección del servidor). Sin analíticas: tras un fallo, el informe solo se envía si lo aceptas, y únicamente a tu
propio servidor Jellyfin.

## Instalación

Descarga el APK de la [última versión](https://github.com/romainio/JellyVault/releases/latest) e instálalo en tu Android TV o Fire TV (antes, permite la
instalación de aplicaciones de orígenes desconocidos). `JellyVault.apk` funciona en cualquier dispositivo; el más
ligero `JellyVault-armeabi-v7a.apk` sirve para la mayoría de los televisores y `JellyVault-arm64-v8a.apk` para los
reproductores recientes. Después la aplicación busca nuevas versiones en GitHub, y las actualizaciones conservan tus
ajustes y tu sesión.

Los APK publicados están firmados con el certificado SHA-256 `83:B0:BB:A4:E1:ED:00:73:2C:4A:42:A7:5D:90:94:95:94:69:6D:AE:9E:23:67:BA:0E:F1:47:7E:38:05:59:6A`
(`apksigner verify --print-certs JellyVault.apk`).

Requisitos: Android TV o Fire TV con Android 6.0 o posterior, un servidor Jellyfin `10.10.x` o `10.11.x`. Una
[clave de API de TMDB](https://www.themoviedb.org/settings/api) gratuita para el descubrimiento, y Radarr/Sonarr si
quieres hacer solicitudes.

Después sigue la [guía de usuario](docs/help/es.md): inicio de sesión en Jellyfin, clave de TMDB en
*Configuración › TMDB & IMDb ratings*, las entradas *Radarr* y *Sonarr* de la configuración y, si quieres, las claves
de Trakt y MDBList en *Configuración › Configuración avanzada › Catalog*.

## Limitaciones conocidas

- Las descripciones de los títulos que posees provienen de tu servidor Jellyfin, en el *Preferred metadata language*
  (idioma preferido de los metadatos) configurado para cada biblioteca en el servidor. Los textos de TMDB siguen el
  idioma de la interfaz.
- El descubrimiento usa Francia como región: listas de tendencias y de estrenos, clasificaciones por edades, los
  estantes de "cine francés" y el top 10 semanal.
- Las pantallas específicas de JellyVault solo están traducidas al inglés y al francés. En el resto de idiomas de la
  interfaz, esas pantallas se muestran en inglés.

## Hoja de ruta

- **Región de descubrimiento** según el país del televisor en lugar de Francia.
- **Más idiomas** para las pantallas de JellyVault.

## Compilación

```
./gradlew :app:assembleDefaultDebug
./gradlew :app:testDefaultDebugUnitTest
```

JDK 21 (sirve el JBR incluido en Android Studio) y el SDK de Android. Para incluir una clave de TMDB por defecto en tus
propias compilaciones, añade `tmdb.readToken=<your TMDB read access token>` a `local.properties` (no se versiona:
nunca subas tu token). Consulta [DEVELOPMENT.md](DEVELOPMENT.md) para la estructura del proyecto e
[Intents.md](Intents.md) para la API de intents.

## Comentarios

Los errores y las ideas son bienvenidos en [Issues](https://github.com/romainio/JellyVault/issues). Lee [CONTRIBUTING.md](CONTRIBUTING.md) antes de abrir un pull
request.

## Créditos

- [Wholphin](https://github.com/damontecres/Wholphin) de damontecres: JellyVault nació como un fork suyo y la mayor
  parte del código del cliente de Jellyfin proviene de él. Se aplica su licencia GPL-2.0.
- [Jellyfin](https://jellyfin.org) y la [aplicación oficial de Jellyfin para Android TV](https://github.com/jellyfin/jellyfin-androidtv),
  cuyo código se adaptó para el perfil de reproducción directa del dispositivo.
- [TMDB](https://www.themoviedb.org) por los títulos, imágenes y metadatos. This product uses the TMDB API but is not
  endorsed or certified by TMDB. (Este producto usa la API de TMDB, pero TMDB no lo respalda ni lo certifica.)
- [Radarr](https://radarr.video) y [Sonarr](https://sonarr.tv) para las solicitudes de películas y series.
- [Trakt](https://trakt.tv) y [MDBList](https://mdblist.com) para las listas de tendencias y las valoraciones opcionales.

## Licencia

GPL-2.0, consulta [LICENSE](LICENSE). El código es una modificación de Wholphin de damontecres (GPL-2.0); modificaciones
desde 2026.

Jellyfin, TMDB, Trakt, MDBList, IMDb, Rotten Tomatoes, Metacritic, Letterboxd, Android TV y Fire TV son marcas de sus
respectivos propietarios; sus nombres y logotipos solo se usan para indicar de dónde viene una valoración. Los nombres,
logotipos y pósteres de las capturas de pantalla pertenecen a sus propietarios. JellyVault es un proyecto independiente, sin
afiliación ni respaldo por parte de ellos.
