<p align="center"><img src="docs/assets/jellyvault-logo.png" width="128" alt="Logo JellyVault"></p>
<h1 align="center">JellyVault</h1>
<p align="center">Ta bibliothèque Jellyfin avec un accueil de plateforme de streaming sur Android TV : découverte TMDB et demandes Radarr/Sonarr depuis le canapé.</p>
<p align="center">
  <img src="https://img.shields.io/badge/platform-Android%20TV%20%7C%20Fire%20TV-7B4DFF" alt="Plateforme : Android TV et Fire TV">
  <img src="https://img.shields.io/badge/Android-6.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 6.0 ou plus">
  <img src="https://img.shields.io/badge/works%20with-Jellyfin%2010.10%20%7C%2010.11-00A4DC?logo=jellyfin&logoColor=white" alt="Fonctionne avec Jellyfin 10.10 et 10.11">
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin et Jetpack Compose">
  <img src="https://img.shields.io/badge/license-GPL--2.0-2ea44f" alt="Licence : GPL-2.0">
</p>
<p align="center"><a href="README.md">English</a> · <b>Français</b> · <a href="README.es.md">Español</a> · <a href="README.de.md">Deutsch</a></p>

> **Android TV et Fire TV uniquement.** JellyVault a besoin de ton propre serveur [Jellyfin](https://jellyfin.org). La
> découverte TMDB et les demandes Radarr/Sonarr sont facultatives : sans elles, c'est un client Jellyfin classique.

JellyVault transforme ta bibliothèque Jellyfin en accueil façon plateforme de streaming : tendances, recommandations
d'après ce que tu as regardé, studios et genres. Les titres que tu n'as pas encore s'ouvrent sur une page complète, et un
bouton les envoie à Radarr ou Sonarr. Le design *Minuit* reste reposant sur un grand écran : une barre en haut au lieu
d'un menu latéral, une douce lumière d'ambiance tirée des visuels, des commandes en verre et une seule échelle de texte.

**Aide :** le [guide d'utilisation](docs/help/fr.md) couvre l'installation, la navigation, la clé TMDB, Radarr/Sonarr,
les demandes, les notes, Trakt et MDBList, le son sur les haut-parleurs de la TV, les mises à jour et le dépannage.

![JellyVault, écran d'accueil](docs/screenshots/home.jpg)

## Ce que fait JellyVault

- **Accueil en rangées** : reprendre la lecture, tendances avec un top 10, *Parce que tu as regardé…* (jusqu'à 20 titres
  par rangée, le titre de départ change au fil de la semaine), *Films pour toi*, tes réalisateurs préférés, ta watchlist
  TMDB et des étagères thématiques. Au démarrage, le dernier accueil s'affiche tout de suite, puis se met à jour en
  arrière-plan.
- **Pages Films et Séries** : recommandations, genres, studios & sagas ou chaînes, et tendances par plateforme de
  streaming.
- **Pages de titre plein écran** avec casting, bande-annonce (celle de TMDB quand ton serveur n'en a pas), *Dans le même
  genre*, et lecture de ta copie si tu l'as. Les pages de série changent de saison sur place, montrent les épisodes et
  reprennent là où tu t'es arrêté. Le bouton ⋯ ouvre un panneau latéral avec toutes les autres actions : vu, favoris,
  version, audio et sous-titres, suppression.
- **Demandes** : un film à Radarr, une série, une saison ou toutes les saisons à Sonarr, avec l'état du téléchargement
  sur la page du titre.
- **Recherche** dans ta bibliothèque et sur TMDB en même temps, avec un clavier intégré ou le micro. Avant que tu tapes,
  tous les genres sont là, films ou séries, tes genres préférés en premier.
- **Liaison du compte TMDB** : tes notes et ta watchlist alimentent les recommandations et marquent comme vus les titres
  notés.
- **Sources facultatives** : avec une clé [Trakt](https://trakt.tv) gratuite, les rangées *Tendances Trakt*, *Les plus
  attendus* et *Populaires sur Trakt* ; avec une clé [MDBList](https://mdblist.com) gratuite, les notes IMDb, Rotten
  Tomatoes, Metacritic et Letterboxd sur les pages de titre et les rangées *Top 250 IMDb*.
- **Son stéréo pour les haut-parleurs de la TV** : les pistes 5.1 et 7.1 sont mixées en stéréo sur la TV en gardant les
  voix claires, avec un mode *Voix renforcées* facultatif pour les dialogues couverts par la musique.
- **Client Jellyfin** : vues de bibliothèque, lecture ExoPlayer, HDR et Dolby Vision, sous-titres, TV en direct, musique,
  trickplay.
- **Langues** : interface en anglais et en français ; titres, synopsis et genres TMDB suivent la langue de l'interface.

![JellyVault, page d'un titre](docs/screenshots/title.jpg)

![JellyVault, demande d'une série](docs/screenshots/request.jpg)

![JellyVault, plus d'options](docs/screenshots/options.jpg)

| | |
|---|---|
| ![Parce que tu as regardé](docs/screenshots/because-you-watched.jpg) | ![Recherche](docs/screenshots/search.jpg) |
| Recommandations d'après ce que tu as regardé | Recherche dans ta bibliothèque et sur TMDB (✓ = dans ta bibliothèque) |
| ![Studios](docs/screenshots/studios.jpg) | ![Genres](docs/screenshots/genres.jpg) |
| Studios & sagas | Genres |

Les captures sont prises avec l'interface en anglais.

## Confidentialité

Tout reste sur la TV. Tes clés TMDB, Trakt et MDBList et les adresses, clés et mots de passe Radarr/Sonarr ne sont
stockés que sur l'appareil. JellyVault se connecte à ton serveur Jellyfin, à TMDB, à tes serveurs Radarr/Sonarr, à un
top 10 hebdomadaire public, et à GitHub pour vérifier les mises à jour. Trakt et MDBList ne sont contactés qu'une fois
leurs clés saisies, et seulement avec des identifiants de titres (ni compte, ni bibliothèque, ni adresse de serveur).
Aucune statistique d'usage : après un plantage, le rapport n'est envoyé que si tu l'acceptes, et uniquement à ton propre
serveur Jellyfin.

## Installation

Télécharge l'APK de la [dernière version](https://github.com/romainio/JellyVault/releases/latest) et installe-le sur ton Android TV ou ta Fire TV (autorise
d'abord les applications de sources inconnues). `JellyVault.apk` fonctionne partout ; le plus léger
`JellyVault-armeabi-v7a.apk` convient à la plupart des TV et `JellyVault-arm64-v8a.apk` aux boîtiers récents.
L'application vérifie ensuite les nouvelles versions sur GitHub, et les mises à jour gardent tes réglages et ta connexion.

Les APK publiés sont signés avec le certificat SHA-256 `83:B0:BB:A4:E1:ED:00:73:2C:4A:42:A7:5D:90:94:95:94:69:6D:AE:9E:23:67:BA:0E:F1:47:7E:38:05:59:6A`
(`apksigner verify --print-certs JellyVault.apk`).

Prérequis : Android TV ou Fire TV sous Android 6.0 ou plus, un serveur Jellyfin `10.10.x` ou `10.11.x`. Une
[clé API TMDB](https://www.themoviedb.org/settings/api) gratuite pour la découverte, et Radarr/Sonarr si tu veux les
demandes.

Suis ensuite le [guide d'utilisation](docs/help/fr.md) : connexion à Jellyfin, clé TMDB dans *Paramètres › TMDB et notes
IMDb*, les entrées *Radarr* et *Sonarr* des paramètres, et si tu veux les clés Trakt et MDBList dans *Paramètres ›
Paramètres avancés › Catalogue*.

## Limites connues

- Les descriptions des titres que tu possèdes viennent de ton serveur Jellyfin, dans la *Langue de métadonnées
  préférée* réglée pour chaque bibliothèque sur le serveur. Les textes TMDB suivent la langue de l'interface.
- La découverte utilise la France comme région : tendances et sorties, classifications d'âge, étagères « Films
  français » et top 10 de la semaine.
- Les écrans propres à JellyVault sont traduits en anglais et en français uniquement. Dans les autres langues, ces
  écrans s'affichent en anglais.

## Feuille de route

- **Région de découverte** qui suit le pays de la TV au lieu de la France.
- **Plus de langues** pour les écrans JellyVault.

## Compilation

```
./gradlew :app:assembleDefaultDebug
./gradlew :app:testDefaultDebugUnitTest
```

JDK 21 (le JBR fourni avec Android Studio convient) et le SDK Android. Pour intégrer une clé TMDB par défaut à tes
propres builds, ajoute `tmdb.readToken=<ton jeton d'accès en lecture TMDB>` à `local.properties` (non suivi par git : ne
commite jamais ton jeton). Voir [DEVELOPMENT.md](DEVELOPMENT.md) pour l'organisation du projet et
[Intents.md](Intents.md) pour l'API d'intents.

## Retours

Bugs et idées sont les bienvenus dans les [Issues](https://github.com/romainio/JellyVault/issues). Lis
[CONTRIBUTING.md](CONTRIBUTING.md) avant d'ouvrir une pull request.

## Crédits

- [Wholphin](https://github.com/damontecres/Wholphin) par damontecres : JellyVault est parti d'un fork de ce projet,
  dont vient l'essentiel du code client Jellyfin. Sa licence GPL-2.0 s'applique.
- [Jellyfin](https://jellyfin.org) et l'[application Android TV officielle de Jellyfin](https://github.com/jellyfin/jellyfin-androidtv),
  dont le code a été adapté pour le profil de lecture directe de l'appareil.
- [TMDB](https://www.themoviedb.org) pour les titres, images et métadonnées. This product uses the TMDB API but is not
  endorsed or certified by TMDB. (Ce produit utilise l'API TMDB mais n'est ni approuvé ni certifié par TMDB.)
- [Radarr](https://radarr.video) et [Sonarr](https://sonarr.tv) pour les demandes de films et de séries.
- [Trakt](https://trakt.tv) et [MDBList](https://mdblist.com) pour les listes de tendances et les notes facultatives.

## Licence

GPL-2.0, voir [LICENSE](LICENSE). Le code est modifié à partir de Wholphin par damontecres (GPL-2.0) ; modifications
depuis 2026.

Jellyfin, TMDB, Trakt, MDBList, IMDb, Rotten Tomatoes, Metacritic, Letterboxd, Android TV et Fire TV sont des marques de
leurs propriétaires respectifs ; leurs noms et logos servent seulement à indiquer d'où vient une note. Les noms, logos et
affiches visibles dans les captures appartiennent à leurs propriétaires. JellyVault est un projet indépendant, ni affilié
à eux ni approuvé par eux.
