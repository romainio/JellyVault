# Ayuda de JellyVault

[English](en.md) · [Français](fr.md) · **Español** · [Deutsch](de.md) · [Volver al README](../../README.es.md)

- [1. Instalación](#1-instalación)
- [2. Inicia sesión en Jellyfin](#2-inicia-sesión-en-jellyfin)
- [3. Cómo moverte por la aplicación](#3-cómo-moverte-por-la-aplicación)
- [4. Añade tu clave de TMDB](#4-añade-tu-clave-de-tmdb)
- [5. Conecta Radarr y Sonarr](#5-conecta-radarr-y-sonarr)
- [6. Solicita una película o una serie](#6-solicita-una-película-o-una-serie)
- [7. Vincula tu cuenta de TMDB (valoraciones y lista de seguimiento)](#7-vincula-tu-cuenta-de-tmdb-valoraciones-y-lista-de-seguimiento)
- [8. Trakt y MDBList (opcional)](#8-trakt-y-mdblist-opcional)
- [9. Sonido en los altavoces de la tele](#9-sonido-en-los-altavoces-de-la-tele)
- [10. Idioma](#10-idioma)
- [11. Ajustes del catálogo](#11-ajustes-del-catálogo)
- [12. Actualizaciones](#12-actualizaciones)
- [13. Solución de problemas](#13-solución-de-problemas)

Las pantallas propias de JellyVault se muestran en inglés cuando la interfaz está en español: sus etiquetas se citan aquí en inglés, en cursiva.

## 1. Instalación

1. En la tele, permite las aplicaciones de orígenes desconocidos para la aplicación desde la que vayas a instalar (por ejemplo *Downloader* o un gestor de archivos).
2. Descarga `JellyVault.apk` desde la página de [Releases](https://github.com/romainio/JellyVault/releases), o el APK que corresponda a tu dispositivo (`JellyVault-armeabi-v7a.apk` para la mayoría de las teles, `JellyVault-arm64-v8a.apk` para los dispositivos recientes).
3. Abre el archivo para instalarlo. Desde un ordenador también puedes ejecutar `adb install JellyVault.apk`.

JellyVault necesita Android TV o Fire TV con Android 6.0 o posterior, y un servidor Jellyfin `10.10.x` o `10.11.x`.

Al iniciar la aplicación se reproduce un breve logotipo brillante y después se abre la página de inicio. A partir del segundo arranque, la última pantalla de inicio que viste aparece al instante y se actualiza en segundo plano.

## 2. Inicia sesión en Jellyfin

En el primer arranque, añade la dirección de tu servidor Jellyfin e inicia sesión con tu cuenta de Jellyfin. JellyVault recuerda el servidor e inicia sesión automáticamente la próxima vez (*Configuración › Interfaz › Iniciar sesión automáticamente*).

Sin los pasos siguientes, JellyVault ya es un cliente de Jellyfin completo: bibliotecas, reproducción, subtítulos, TV en directo y música.

## 3. Cómo moverte por la aplicación

**Barra superior.** Todo empieza en la barra de la parte superior de la pantalla: la búsqueda, *Inicio*, tus bibliotecas y, al final, *My library*. Tu avatar, a la derecha del reloj, abre la *Configuración*. No hay menú lateral ni una lista de solicitudes aparte: el progreso de la descarga se muestra en la página de cada título.

**Configuración.** Las categorías están a la izquierda (*Perfil*, *Interfaz*, *Reproducción*, *Requests and ratings*, *Más*…) y sus ajustes en el panel de la derecha. La *Configuración avanzada* está en la categoría *Más*.

![Configuración](../screenshots/settings.jpg)

**Búsqueda.** Escribe con el teclado integrado o usa el micrófono para hablar. Antes de escribir, *Browse by genre* muestra todos los géneros, con un selector *Movies* / *Series* y tus géneros favoritos primero. Los resultados vienen a la vez de tu biblioteca y de TMDB (✓ = en tu biblioteca).

**Páginas de título.** Los botones bajo la sinopsis son:

- *Reproducir* (o *Watch*) o *Reanudar*, y *Reiniciar* cuando lo dejaste a medias;
- *Trailer*, el de tu servidor o el de TMDB cuando tu servidor no tiene ninguno;
- ⋯, que abre el panel lateral *More options*: *Marcar como visto*, favoritos, *Versión*, *Audio and subtitles*, *Cast*, *Reproducir con* y *Delete from server*, según el título.

En un título que no tienes, el primer botón es *Request* ([paso 6](#6-solicita-una-película-o-una-serie)) y el panel ofrece *Cast*, *Saga* o *Studio*, y *Details*. Las páginas de series cambian de temporada sin salir de la página, muestran los episodios y retoman donde lo dejaste.

![More options](../screenshots/options.jpg)

## 4. Añade tu clave de TMDB

TMDB alimenta las filas de descubrimiento (tendencias, géneros, estudios, recomendaciones) y las páginas de título de las películas y series que no tienes.

1. Crea una cuenta gratuita en [themoviedb.org](https://www.themoviedb.org), abre <https://www.themoviedb.org/settings/api> y solicita una clave de API.
2. En la tele, abre la *Configuración*, elige la categoría *Requests and ratings* y después *TMDB & IMDb ratings › TMDB API key*.
3. Escribe la *API key* (32 caracteres) o el *API read access token* (un texto largo que empieza por `eyJ`). Ambos sirven.
4. Reinicia la aplicación: las filas de descubrimiento se cargan en el siguiente arranque.

![Clave de TMDB](../screenshots/tmdb-key.jpg)

La clave se queda en la tele y no se envía a ningún sitio que no sea TMDB. Una clave con un espacio o con un carácter de menos se rechaza con *This key looks invalid*. Para eliminar la clave, guarda el campo vacío.

*Built into this version* significa que la compilación ya incluye una clave (solo en las compilaciones hechas con `tmdb.readToken` en `local.properties`). Una clave que escribas la sustituye.

En un teclado de tele, valida con la tecla ✓ del teclado y después selecciona *Guardar*.

## 5. Conecta Radarr y Sonarr

Las solicitudes son opcionales. Necesitan [Radarr](https://radarr.video) para las películas y [Sonarr](https://sonarr.tv) para las series.

1. Abre la *Configuración* y elige la categoría *Requests and ratings*: muestra *Radarr* y *Sonarr*.
2. En cada uno, rellena:
   - **Server URL**: la dirección que abres en un navegador, con su ruta base si la hay, por ejemplo `https://radarr.example.com` o `http://192.168.1.10:7878`.
   - **API key**: en Radarr o Sonarr, *Settings › General › Security › API Key*.
   - **Access username / password** (opcional): solo si Radarr o Sonarr están detrás de un proxy inverso con autenticación HTTP básica.
3. Selecciona **Test connection**. Muestra la versión de Radarr o Sonarr con ✓ cuando todo es correcto.
4. Elige el **Quality profile** y el **Root folder** que usarán las nuevas solicitudes.

## 6. Solicita una película o una serie

Abre cualquier título que no tengas, desde la página de inicio, una página de descubrimiento o la búsqueda.

- **Película**: *Request* la envía a Radarr de inmediato.
- **Serie**: *Request* pregunta qué enviar a Sonarr: *All seasons*, *Latest season* o *Choose…* para temporadas concretas.

![Solicitar una serie](../screenshots/request.jpg)

Después, el botón sigue la descarga: *Requested*, *Downloading 42%*, *Available soon* y, por último, *Watch* cuando el archivo ya está en Jellyfin. *Refresh* pide a Jellyfin que analice su biblioteca cuando una descarga ha terminado pero el título aún no aparece. En una serie de la que ya tienes algunas temporadas, el botón muestra *2/5 seasons · Request more*. No hay una lista de solicitudes aparte: abre la página del título para ver cómo va una descarga.

Si el botón dice *Set up Radarr* o *Set up Sonarr*, el servicio aún no está configurado: al seleccionarlo se abre su configuración.

## 7. Vincula tu cuenta de TMDB (valoraciones y lista de seguimiento)

Vincular tu cuenta de TMDB mejora las recomendaciones:

- tus valoraciones alimentan las filas *Because you watched…*, *Movies for you* y *Series for you*,
- los títulos que has valorado se marcan como vistos,
- tu lista de seguimiento de TMDB aparece como *Your list* en la página de inicio.

Abre *Configuración › Requests and ratings › TMDB & IMDb ratings › Link my TMDB account*, escanea el código con el móvil, inicia sesión en TMDB y pulsa *Approve*; después selecciona *Done, it's approved* en la tele. *Unlink* elimina la vinculación.

*Rate from the TV* (en la categoría *Requests and ratings*) añade un botón *Rate* en las páginas de título. Cuando está desactivado, las valoraciones provienen solo de tu cuenta de TMDB.

**Valoraciones de IMDb**: JellyVault lee tus valoraciones de TMDB. Para usar tus valoraciones de IMDb, cópialas a tu cuenta de TMDB con una herramienta de sincronización IMDb → TMDB que ejecutes tú mismo. Para mostrar la nota pública de IMDb de cada título, añade una clave de MDBList ([paso 8](#8-trakt-y-mdblist-opcional)).

## 8. Trakt y MDBList (opcional)

Dos claves gratuitas añaden más listas y valoraciones. Ambas se introducen en *Configuración › Configuración avanzada › Catalog*.

![Claves de Trakt y MDBList](../screenshots/catalog-keys.jpg)

**Trakt** añade las filas *Trending on Trakt*, *Most anticipated* y *Popular on Trakt*.

1. Inicia sesión en [trakt.tv](https://trakt.tv) (basta con una cuenta gratuita) y abre <https://trakt.tv/oauth/applications>.
2. Selecciona *New application*, ponle el nombre que quieras e introduce `urn:ietf:wg:oauth:2.0:oob` como URI de redirección; después guarda.
3. Copia el **Client ID** (no el Client Secret).
4. En la tele, abre *Configuración › Configuración avanzada › Catalog › Trakt key (Client ID)* y escríbelo.

Las páginas *Movies* y *Series* muestran entonces por sí solas *Trending on Trakt* y *Most anticipated*. Para la página de inicio, añade las filas que quieras desde *Configuración › Configuración del perfil de usuario › Personalizar página de inicio › Añadir fila › Trending & genres (TMDB)*.

**MDBList** añade las valoraciones de IMDb, Rotten Tomatoes, Metacritic y Letterboxd en las páginas de título, y las filas *IMDb Top 250* e *IMDb top series*.

1. Inicia sesión en [mdblist.com](https://mdblist.com), abre *Preferences* y copia tu **API key**.
2. En la tele, abre *Configuración › Configuración avanzada › Catalog › MDBList key* y escríbela.
3. Añade las filas de IMDb desde el mismo editor de la página de inicio.

MDBList se consulta una vez por cada título que abres, y las valoraciones se guardan 7 días. El plan gratuito de MDBList tiene una cuota diaria: si la superas, las valoraciones vuelven al día siguiente.

Ambas claves se quedan en la tele. Trakt y MDBList solo reciben identificadores de títulos: ni cuenta, ni biblioteca, ni dirección del servidor. Una vez introducida la clave, su entrada muestra *Connected* o un error ([solución de problemas](#13-solución-de-problemas)); vuelve a seleccionarla para *Change the key* o *Remove the key*.

## 9. Sonido en los altavoces de la tele

Sin un equipo de sonido, las voces de las películas en 5.1 y 7.1 pueden perderse bajo la música y los efectos.

- *Configuración › Reproducción › Convertir siempre a estéreo* (en inglés *Stereo sound (TV without a sound system)*) mezcla el 5.1 y el 7.1 en estéreo en la tele manteniendo las voces bien audibles. Déjalo desactivado si tienes una barra de sonido o un receptor.
- *Boost voices* aparece debajo cuando está activado: adelanta aún más los diálogos frente a la música y los efectos.
- El mismo interruptor está en el menú de audio del reproductor. Cambiarlo ahí recarga la emisión en la misma posición.

**Consejo para quien administra el servidor**: para tus otras aplicaciones de Jellyfin que reciben estéreo del servidor, abre el panel de Jellyfin › *Playback* › *Transcoding*, elige *Nightmode Dialogue* como algoritmo de mezcla estéreo (*Stereo Downmix Algorithm*) y pon a *1* la amplificación de audio al mezclar.

## 10. Idioma

*Configuración › Configuración del perfil de usuario › Idioma de la interfaz de usuario* cambia el idioma de la aplicación. Los títulos, sinopsis, géneros, logotipos y tráilers de TMDB lo siguen.

- Las pantallas de JellyVault están traducidas al inglés y al francés. En otros idiomas, esas pantallas se muestran en inglés.
- Las descripciones de los títulos que posees provienen de tu servidor Jellyfin, en el *Preferred metadata language* (idioma preferido de los metadatos) de cada biblioteca. Cámbialo en el servidor y actualiza los metadatos de la biblioteca para tenerlas en otro idioma.
- El descubrimiento usa Francia como región: listas de tendencias, clasificaciones por edades y los estantes franceses.

## 11. Ajustes del catálogo

*Configuración › Configuración avanzada › Catalog* ajusta lo que proponen las filas de TMDB (estas opciones se muestran en inglés):

- *Oldest titles suggested*: ninguna sugerencia estrenada antes del año elegido (de 1970 a 2010). La búsqueda y las sagas siguen mostrando todos los títulos.
- *How well known*: *Balanced*, *Discovery: lesser known titles too* (también títulos menos conocidos) o *Big hits only*.
- *Show « Continue watching »* y *Show « Recently added »* ocultan esas filas en la pantalla de inicio, las páginas Movies y Series y las bibliotecas.
- *Trakt key (Client ID)* y *MDBList key*: consulta el [paso 8](#8-trakt-y-mdblist-opcional).

## 12. Actualizaciones

El APK de la página de Releases comprueba en GitHub si hay versiones nuevas al iniciarse y muestra *Update available* cuando la hay. La categoría *Acerca de* de la *Configuración* también indica si hay una actualización disponible. Puedes desactivar la comprobación automática en *Configuración › Configuración avanzada › Buscar actualizaciones automáticamente*.

Instalar una versión nueva sobre la anterior conserva tu configuración, siempre que ambas estén firmadas con la misma clave. Una compilación que hayas hecho tú mismo (firmada con tu propia clave) no se puede actualizar con el APK de Releases: desinstálala primero, lo que borra la configuración de la aplicación.

## 13. Solución de problemas

**No hay filas de descubrimiento, o aparece "TMDB not configured: add your key in Settings › TMDB & IMDb ratings"**
Añade una clave de TMDB ([paso 4](#4-añade-tu-clave-de-tmdb)) y reinicia la aplicación.

**Errores de Radarr / Sonarr**

| Mensaje | Qué comprobar |
|---|---|
| *Radarr is unreachable* | La URL del servidor, y que la tele pueda acceder a esa dirección |
| *API key refused by Radarr* | La clave de API |
| *Access refused by the server in front of Radarr* | El usuario y la contraseña de acceso de tu proxy inverso |
| *Invalid Radarr settings (URL or key)* | Un error al escribir la URL (por ejemplo `htts://`) o la clave |
| *Not found in Sonarr* | Sonarr no encontró la serie, a menudo porque TMDB no tiene un id de TVDB para ella |

**Errores de Trakt / MDBList**

| Mensaje | Qué comprobar |
|---|---|
| *Key refused: check it* | La clave. En Trakt, el Client ID, no el Client Secret |
| *Can't reach the service right now* | La conexión a internet de la tele; el servicio también puede estar caído un rato |
| *This key looks mistyped (no spaces or accents): enter it again* | Un espacio o un carácter de más escrito con el teclado de la tele |

**El teclado de la tele pierde caracteres o el D-pad no puede salir de un campo de texto**
Algunos teclados de tele se comportan así. Escribe despacio, revisa el campo antes de guardar y valida con la tecla ✓ del teclado.

**El salvapantallas o el canal "Agregado recientemente" desapareció tras una actualización**
Vuelve a elegir el salvapantallas de JellyVault en los ajustes de Android TV y vuelve a permitir el canal desde los ajustes de canales de la pantalla de inicio.

**Recopilar los registros para un informe de error**
Consulta [DEVELOPMENT.md](../../DEVELOPMENT.md#gathering-app-logs) y luego [abre una incidencia](https://github.com/romainio/JellyVault/issues) con los registros, la versión de la aplicación (*Configuración › Acerca de › Versión instalada*) y el modelo de tu tele.
