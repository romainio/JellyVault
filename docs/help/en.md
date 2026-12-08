# JellyVault help

**English** · [Français](fr.md) · [Español](es.md) · [Deutsch](de.md) · [Back to the README](../../README.md)

- [1. Install](#1-install)
- [2. Sign in to Jellyfin](#2-sign-in-to-jellyfin)
- [3. Getting around](#3-getting-around)
- [4. Add your TMDB key](#4-add-your-tmdb-key)
- [5. Connect Radarr and Sonarr](#5-connect-radarr-and-sonarr)
- [6. Request a movie or a series](#6-request-a-movie-or-a-series)
- [7. Link your TMDB account (ratings and watchlist)](#7-link-your-tmdb-account-ratings-and-watchlist)
- [8. Trakt and MDBList (optional)](#8-trakt-and-mdblist-optional)
- [9. Sound on TV speakers](#9-sound-on-tv-speakers)
- [10. Language](#10-language)
- [11. Catalog settings](#11-catalog-settings)
- [12. Updates](#12-updates)
- [13. Troubleshooting](#13-troubleshooting)

## 1. Install

1. On the TV, allow apps from unknown sources for the app you will install from (for example *Downloader* or a file manager).
2. Download `JellyVault.apk` from the [Releases](https://github.com/romainio/JellyVault/releases) page, or the APK that matches your device (`JellyVault-armeabi-v7a.apk` for most TVs, `JellyVault-arm64-v8a.apk` for recent boxes).
3. Open the file to install it. From a computer you can also run `adb install JellyVault.apk`.

JellyVault needs Android TV or Fire TV with Android 6.0 or later, and a Jellyfin server `10.10.x` or `10.11.x`.

A short glowing logo plays when the app starts, then the home page opens. From the second launch on, the last home you saw appears at once and refreshes in the background.

## 2. Sign in to Jellyfin

On first launch, add your Jellyfin server address and sign in with your Jellyfin account. JellyVault remembers the server and signs in automatically next time (*Settings › Interface › Sign in automatically*).

Without the steps below, JellyVault is already a complete Jellyfin client: libraries, playback, subtitles, live TV and music.

## 3. Getting around

**Top bar.** Everything starts from the bar at the top of the screen: the search, *Home*, your libraries, and *My library* last. Your avatar, on the right of the clock, opens *Settings*. There is no side menu and no separate requests list: the download progress shows on each title page.

**Settings.** The categories are on the left (*Profile*, *Interface*, *Playback*, *Requests and ratings*, *More*…) and their settings in the panel on the right. *Advanced Settings* is in the *More* category.

![Settings](../screenshots/settings.jpg)

**Search.** Type with the built-in keyboard, or use the microphone to speak. Before you type, *Browse by genre* shows every genre, with a *Movies* / *Series* switch and your favourite genres first. Results come from your library and from TMDB at once (✓ = in your library).

**Title pages.** The buttons under the synopsis are:

- *Play* (or *Watch*) or *Resume*, and *Restart* when you stopped partway;
- *Trailer*, from your server, or from TMDB when your server has none;
- ⋯, which opens the *More options* side panel: *Mark as watched*, favourites, *Version*, *Audio and subtitles*, *Cast*, *Play with* and *Delete from server*, depending on the title.

On a title you don't own, the first button is *Request* ([step 6](#6-request-a-movie-or-a-series)) and the panel offers *Cast*, *Saga* or *Studio*, and *Details*. Series pages switch seasons in place, list the episodes and resume where you stopped.

![More options](../screenshots/options.jpg)

## 4. Add your TMDB key

TMDB powers the discovery rows (trending, genres, studios, recommendations) and the title pages of the movies and series you don't own.

1. Create a free account on [themoviedb.org](https://www.themoviedb.org), then open <https://www.themoviedb.org/settings/api> and request an API key.
2. On the TV, open *Settings*, choose the *Requests and ratings* category, then *TMDB & IMDb ratings › TMDB API key*.
3. Type the *API key* (32 characters) or the *API read access token* (a long text starting with `eyJ`). Both work.
4. Restart the app: the discovery rows load at the next launch.

![TMDB key](../screenshots/tmdb-key.jpg)

The key stays on the TV and is never sent anywhere else than TMDB. A key with a space or a missing character is refused with *This key looks invalid*. To remove the key, save an empty field.

*Built into this version* means the build already carries a key (only for builds made with `tmdb.readToken` in `local.properties`). A key you type replaces it.

On a TV keyboard, validate with the keyboard's ✓ key, then select *Save*.

## 5. Connect Radarr and Sonarr

Requests are optional. They need [Radarr](https://radarr.video) for movies and [Sonarr](https://sonarr.tv) for series.

1. Open *Settings* and choose the *Requests and ratings* category: it lists *Radarr* and *Sonarr*.
2. In each one, fill in:
   - **Server URL**: the address you open in a browser, with its base path if there is one, for example `https://radarr.example.com` or `http://192.168.1.10:7878`.
   - **API key**: in Radarr or Sonarr, *Settings › General › Security › API Key*.
   - **Access username / password** (optional): only if Radarr or Sonarr sit behind a reverse proxy with HTTP basic authentication.
3. Select **Test connection**. It shows the Radarr or Sonarr version with ✓ when everything is right.
4. Choose the **Quality profile** and the **Root folder** new requests will use.

## 6. Request a movie or a series

Open any title you don't own, from the home page, a discover page or the search.

- **Movie**: *Request* sends it to Radarr right away.
- **Series**: *Request* asks what to send to Sonarr: *All seasons*, *Latest season* or *Choose…* for specific seasons.

![Request a series](../screenshots/request.jpg)

The button then follows the download: *Requested*, *Downloading 42%*, *Available soon*, then *Watch* once the file is in Jellyfin. *Refresh* asks Jellyfin to scan its library when a download finished but the title doesn't show yet. For a series with some seasons already there, the button shows *2/5 seasons · Request more*. There is no separate requests list: open the title page to see where a download is.

If the button says *Set up Radarr* or *Set up Sonarr*, the service isn't configured yet: selecting it opens its settings.

## 7. Link your TMDB account (ratings and watchlist)

Linking your TMDB account improves the recommendations:

- your ratings feed the *Because you watched…*, *Movies for you* and *Series for you* rows,
- titles you rated are marked as seen,
- your TMDB watchlist appears as *Your list* on the home page.

Open *Settings › Requests and ratings › TMDB & IMDb ratings › Link my TMDB account*, scan the code with your phone, sign in to TMDB and press *Approve*, then select *Done, it's approved* on the TV. *Unlink* removes the link.

**Rate from the TV** (in the *Requests and ratings* category) adds a *Rate* button on title pages. When it's off, ratings come only from your TMDB account.

**IMDb ratings**: JellyVault reads your ratings from TMDB. To use your IMDb ratings, copy them to your TMDB account with an IMDb → TMDB sync tool you run yourself. To show the public IMDb rating of each title, add an MDBList key ([step 8](#8-trakt-and-mdblist-optional)).

## 8. Trakt and MDBList (optional)

Two free keys add more lists and ratings. Both go in *Settings › Advanced Settings › Catalog*.

![Trakt and MDBList keys](../screenshots/catalog-keys.jpg)

**Trakt** adds the *Trending on Trakt*, *Most anticipated* and *Popular on Trakt* rows.

1. Sign in on [trakt.tv](https://trakt.tv) (a free account is enough) and open <https://trakt.tv/oauth/applications>.
2. Select *New application*, give it any name and enter `urn:ietf:wg:oauth:2.0:oob` as the redirect URI, then save.
3. Copy the **Client ID** (not the Client Secret).
4. On the TV, open *Settings › Advanced Settings › Catalog › Trakt key (Client ID)* and type it.

The *Movies* and *Series* pages then show *Trending on Trakt* and *Most anticipated* by themselves. On the home page, add the rows you want from *Settings › User Profile Settings › Customize home page › Add row › Trending & genres (TMDB)*.

**MDBList** adds the IMDb, Rotten Tomatoes, Metacritic and Letterboxd ratings on title pages, and the *IMDb Top 250* and *IMDb top series* rows.

1. Sign in on [mdblist.com](https://mdblist.com), open *Preferences* and copy your **API key**.
2. On the TV, open *Settings › Advanced Settings › Catalog › MDBList key* and type it.
3. Add the IMDb rows from the same home row editor as above.

MDBList is asked once per title you open, and the ratings are kept for 7 days. The free MDBList tier has a daily quota: past it, the ratings come back the next day.

Both keys stay on the TV. Trakt and MDBList receive only title ids: no account, no library, no server address. Once a key is entered, its entry shows *Connected* or an error ([troubleshooting](#13-troubleshooting)); select it again for *Change the key* or *Remove the key*.

## 9. Sound on TV speakers

Without a sound system, the voices of 5.1 and 7.1 films can get lost under the music and effects.

- *Settings › Playback › Stereo sound (TV without a sound system)* mixes 5.1 and 7.1 down to stereo on the TV while keeping voices clearly audible. Leave it off if you have a soundbar or a receiver.
- *Boost voices* appears under it once it's on: it pushes dialogue further in front of music and effects.
- The same switch is in the player's audio menu. Changing it there reloads the stream at the same position.

**Tip for server admins**: for your other Jellyfin apps that receive stereo from the server, open the Jellyfin dashboard › *Playback* › *Transcoding*, set the stereo downmix algorithm to *Nightmode Dialogue* and the audio boost when downmixing to *1*.

## 10. Language

*Settings › User Profile Settings › User interface language* changes the language of the app. TMDB titles, synopses, genres, logos and trailers follow it.

- The JellyVault screens are translated in English and French. Other languages show English on those screens.
- The descriptions of the titles you own come from your Jellyfin server, in the *Preferred metadata language* of each library. Change it on the server and refresh the library metadata to get them in another language.
- Discovery uses France as its region: trending lists, age ratings and the French shelves.

## 11. Catalog settings

*Settings › Advanced Settings › Catalog* tunes what the TMDB rows suggest:

- *Oldest titles suggested*: no suggestion released before the year you pick (1970 to 2010). Search and sagas still show every title.
- *How well known*: *Balanced*, *Discovery: lesser known titles too* or *Big hits only*.
- *Show « Continue watching »* and *Show « Recently added »* hide those rows on the home, the Movies and Series pages and the libraries.
- *Trakt key (Client ID)* and *MDBList key*: see [step 8](#8-trakt-and-mdblist-optional).

## 12. Updates

The APK from the Releases page checks GitHub for new versions when it starts and shows *Update available* when there is one. The *About* category of *Settings* also shows whether an update is available. You can turn the automatic check off in *Settings › Advanced Settings › Automatically check for updates*.

Installing a new version over the old one keeps your settings, as long as both are signed with the same key. A build you made yourself (signed with your own key) can't be updated by the Releases APK: uninstall it first, which deletes the app's settings.

## 13. Troubleshooting

**No discovery rows, or "TMDB not configured: add your key in Settings › TMDB & IMDb ratings"**
Add a TMDB key ([step 4](#4-add-your-tmdb-key)), then restart the app.

**Radarr / Sonarr errors**

| Message | What to check |
|---|---|
| *Radarr is unreachable* | The server URL, and that the TV can reach that address |
| *API key refused by Radarr* | The API key |
| *Access refused by the server in front of Radarr* | The access username and password of your reverse proxy |
| *Invalid Radarr settings (URL or key)* | A typo in the URL (for example `htts://`) or in the key |
| *Not found in Sonarr* | Sonarr couldn't find the series, often because TMDB has no TVDB id for it |

**Trakt / MDBList errors**

| Message | What to check |
|---|---|
| *Key refused: check it* | The key. For Trakt, the Client ID, not the Client Secret |
| *Can't reach the service right now* | The TV's internet connection; the service may also be down for a while |
| *This key looks mistyped (no spaces or accents): enter it again* | A space or a stray character typed with the TV keyboard |

**The TV keyboard drops characters or the D-pad can't leave a text field**
Some TV keyboards behave this way. Type slowly, check the field before saving, and validate with the keyboard's ✓ key.

**The screensaver or the "Recently added" channel disappeared after an update**
Choose the JellyVault screensaver again in the Android TV settings, and allow the channel again from the home screen's channel settings.

**Collecting logs for a bug report**
See [DEVELOPMENT.md](../../DEVELOPMENT.md#gathering-app-logs), then [open an issue](https://github.com/romainio/JellyVault/issues) with the logs, the app version (*Settings › About › Installed version*) and your TV model.
