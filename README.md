# Cineligia

**Moins de recherche, plus de cinéma.** Cineligia, par Majoly, propose de découvrir un film à la fois sur téléviseur ou appareil mobile. La première version publique sera gratuite. Le projet est en développement.

La version multiplateforme vit dans [`prototype/`](prototype/README.md). Elle utilise React Native TV, Expo et TypeScript. [Identité Contrechamp](BRAND_GUIDELINES.md) · [Comparaison avant/après](docs/VALIDATION_CONTRECHAMP.md) · [Feuille de route](ROADMAP.md)

## Application Java de référence · CinéChoix

Les fonctions et captures ci-dessous documentent la version Java historique. La [matrice de migration](docs/migration-cinechoix-2.md) suit leur disponibilité dans Cineligia.

Application personnelle Android TV, en français : un seul film à la fois, selon
vos plateformes et vos goûts. Compatible Android 8 (API 26) et plus récent.
Navigation et cycle d’activité vérifiés sur un émulateur Android 16 en format paysage.

## Captures d’écran

**Fiche du film**

![Fiche CinéChoix sur Android TV avec le résumé à gauche, l’affiche et les acteurs à droite, et les commandes en bas.](docs/captures/fiche-android-tv.webp)

**Bande-annonce en plein écran**

![Bande-annonce dans CinéChoix avec le titre en haut à gauche et le bouton Retour dans la barre du bas.](docs/captures/bande-annonce-android-tv.webp)

## Utilisation

Sur Android TV, la fiche place le résumé à gauche, l’affiche au-dessus des acteurs à droite et le nom du profil suivi de son avatar en haut à droite. Le visuel paysage sert de fond, avec l’affiche en solution de repli.

Une jauge circulaire affiche la **note des spectateurs sur 10**.
La source TMDB et le nombre de votes restent disponibles pour les lecteurs d’écran ;
les crédits complets sont dans les réglages.
Il s’agit des votes des utilisateurs TMDB ; aucune note presse n’est intégrée.
Si aucune note exploitable n’est disponible, la jauge affiche un tiret.
Les plateformes disponibles sont **Netflix, Amazon Prime Vidéo, Canal+, Disney+,
HBO Max, M6+, Paramount+, Apple TV, Arte, Novo19,
Ciné+OCS (Canal+), Insomnia (Canal+) et france.tv gratuit**. Leurs logos sont intégrés et restent visibles même
sans l’application installée ; leurs noms restent accessibles aux lecteurs d’écran.

- **←** : déjà vu. L'app demande si vous avez aimé le film : **Oui**, **Non** ou
  **Pas d’avis**. Oui l'ajoute aux films aimés ; Non enregistre un avis négatif ;
  Pas d'avis reste neutre et conserve un éventuel avis déjà connu. **Valider** enregistre
  le classement et l’avis ; **Annuler** ou Retour garde le film sans rien enregistrer.
  Le focus se place sur **Valider** à l’ouverture et après le choix de l’avis :
  un appui sur OK confirme. Les flèches permettent de modifier l’avis ou d’annuler.
  Le classement et l'avis se défont ensemble avec « Annuler le dernier classement ».
- **→** : pas intéressé. **Valider** exclut le film et fournit un signal négatif léger au profil de goûts, sans exclure son genre ;
  **Annuler** ou Retour garde le film sans modifier l’historique.
- **↓** : indécis. Passer au film suivant pour cette session, sans modifier
  l'historique ni les goûts ; il pourra revenir lors d'une prochaine session.
- **OK** : rechercher le lien du film via JustWatch et ouvrir sa fiche dans Netflix
  ou Prime Video, Paramount+, Apple TV ou M6+ ; Arte et Novo19 ouvrent leur lien officiel
  dans l’app compatible ou le navigateur. Un choix de profil peut être demandé par la plateforme.
  Si le lien manque, un message propose d’ouvrir simplement l’application pour
  rechercher le titre. Les autres services gardent ce repli manuel.
- **↑** : menu, films aimés, plateformes, critères, pays, historique et annulation.
- **▶ Lecture, ⏸ Pause ou ▶/⏸ Lecture/Pause** : lancer la bande-annonce en plein écran ou la relancer depuis le début. Le bouton **Bande-annonce** dans la barre du bas lance aussi la lecture. Pendant la vidéo, le titre apparaît en haut à gauche et le logo dans la barre du bas. Le bouton **↩ Retour** ramène à la fiche, qui réapparaît aussi à la fin de la vidéo.
- **Retour** : revenir à la fiche pendant la préparation ou la lecture de la bande-annonce, fermer un panneau ou quitter l’application.

Les flèches fonctionnent normalement dans les menus. Un appui long sur une flèche
ne classe qu'un seul film. Le bouton « J'aime » est dans le menu ↑ ; vous pouvez
aussi rechercher des films aimés pour personnaliser la sélection.

## Configuration gratuite

Chaque profil peut enregistrer son propre jeton TMDB dans **↑ → Accès au catalogue et crédits**. Le champ est vide sur une installation neuve.

1. Créer un compte sur https://www.themoviedb.org/.
2. Dans les paramètres du compte, rubrique API, demander un accès développeur pour
   un usage personnel non commercial. Copier le **jeton d'accès en lecture à l'API**
   (long jeton), pas la clé API v3 courte.
3. Dans CinéChoix, **↑ → Accès au catalogue et crédits**, saisir ce jeton.
4. Dans **Mes plateformes**, cocher les services que vous utilisez parmi les services
   proposés. Les variantes d’abonnement déjà enregistrées sont conservées tant que
   leur service reste coché. Ciné+OCS et Insomnia utilisent les catalogues Canal+,
   sans supposer que votre abonnement direct y donne accès.
5. Facultatif : critères de genres, durée maximale et années, puis films aimés.

Le catalogue France est proposé par défaut. Changer de pays efface la sélection
des plateformes, car leurs offres diffèrent d'un pays à l'autre.

La découverte et les recommandations TMDB sont fusionnées ; les résultats sont
vérifiés individuellement pour ne conserver que les offres par abonnement sur
un service choisi, ainsi que les offres gratuites ou avec publicité de M6+, Arte et Novo19.
Les filtres restent stricts. Si un lot ne correspond pas,
OK poursuit la recherche ; l'application ne prétend pas avoir épuisé le catalogue.
Les plateformes absentes de la TV peuvent être sélectionnées, mais l'ouverture
de leur app nécessite qu'elle soit installée. Un sélecteur d'apps TV sert de recours
si le nom de paquet n'est pas reconnu.
Sur l'émulateur téléphone du PC, les applications mobiles sont également détectées,
notamment Netflix mobile. L'ouverture TV reste prioritaire si elle existe.

## Limites

- Catalogues TMDB/JustWatch indicatifs, sans garantie d'exhaustivité ou de fraîcheur.
- Interface et fiches françaises ; **VF à vérifier dans la plateforme**.
- Une offre indiquée par abonnement ne vérifie pas les droits effectifs de votre compte.
- CinéChoix lit les bandes-annonces. Les films s’ouvrent dans les applications ou sites des plateformes. L’application ne dispose pas de serveur de compte ni de synchronisation BetaSeries ou Netflix.
- Internet et un jeton personnel valide sont nécessaires pour charger de nouveaux films.
- Aucun abonnement CinéChoix. Les conditions de gratuité de TMDB sont celles de
  l'usage personnel non commercial : https://developer.themoviedb.org/docs/faq.

## Confidentialité et permissions

**ACCESS_NETWORK_STATE** : adaptation locale de la qualité vidéo au réseau disponible, sans télémétrie.

**INTERNET** permet d’accéder en HTTPS à TMDB pour le catalogue et les images, à
JustWatch pour les liens des films, et aux catalogues de replay concernés. YouTube
sert aux bandes-annonces. Google Drive est contacté pour la connexion, la sauvegarde
ou la restauration. L’application ne comporte ni publicité ni télémétrie.

Pour les appels TMDB, le jeton est envoyé dans l’en-tête Authorization.
Le jeton est configuré sur l’appareil. L’écran de saisie protège les captures.
Préférences, jeton et historique sont dans le stockage privé Android ; sauvegardes
Android désactivées. Les titres recherchés et identifiants des films aimés servent
aux appels TMDB. L'historique complet n'est pas envoyé. Les autres applications
de la TV ne sont interrogées que pour ouvrir une app sélectionnée.

## Compiler et tester

Depuis la racine du projet, avec JDK 17, SDK Android 34 et build-tools 34.0.0.
Le wrapper utilise Gradle 8.9.

```sh
export ANDROID_HOME=/chemin/vers/Android/Sdk
./gradlew --no-daemon testReleaseUnitTest lintRelease assembleRelease
```

Tests de parcours sur un émulateur déjà démarré (en remplaçant le numéro de série) :

```sh
./gradlew assembleDebug assembleDebugAndroidTest
adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5554 shell am instrument -w -e class fr.cinechoix.FranceTvAndroidTest,fr.cinechoix.GoogleSessionTest,fr.cinechoix.ProfileStorageTest,fr.cinechoix.ProfileFlowTest,fr.cinechoix.TvFlowTest fr.cinechoix.debug.test/android.test.InstrumentationTestRunner
```

Ces tests utilisent des films fictifs, sans compte réel. Ils vérifient les appuis
longs, l’enregistrement effectif de l’historique, le menu et la recréation d’écran.

La compilation standard produit `app/build/outputs/apk/release/app-release-unsigned.apk`.
Signez cet APK avec votre clé de publication avant de le distribuer. Android exige le même
certificat pour mettre à jour une installation existante.

Sur un émulateur, utilisez l’APK debug ou, pour tester la variante release avec la clé de
débogage locale, lancez `./gradlew assembleRelease -PcinechoixLocalSigning=true`.

## Sources et crédits

Ce produit utilise l'API TMDB mais n'est ni approuvé ni certifié par TMDB.
Disponibilités fournies par JustWatch via TMDB. Logos officiels affichés dans
« Accès au catalogue et crédits », réservés à l'attribution des sources.

- https://developer.themoviedb.org/reference/discover-movie
- https://developer.themoviedb.org/reference/movie-watch-providers
- https://www.themoviedb.org/about/logos-attribution
- Logo TMDB : SVG officiel `blue_short`, converti en PNG pour Android.
- Logo JustWatch : https://www.justwatch.com/appassets/img/logo/JustWatch-logo-small.png
- Logo Canal+ : image du catalogue TMDB, https://image.tmdb.org/t/p/w185/gliWKhLJVdm7QwL1braBCRko5dx.png
- Logos des services JustWatch : images du catalogue TMDB (`watch/providers/movie`), intégrées à l’application.

Les liens directs utilisent l’interface publique non officielle de JustWatch, sans
nouvelle clé ni abonnement. Cette interface peut changer ; seul le film dont
l’identifiant TMDB correspond et l’offre incluse du service choisi sont retenus.
Aucun jeton TMDB n’est envoyé à JustWatch. L’ouverture de la fiche ne garantit pas
le démarrage automatique de la lecture.

Vérification JustWatch du 7 novembre 2026 : Apple TV (350), Arte (234),
France TV Amazon Channel (2535), Ciné+OCS Amazon Channel (685),
Insomnia Amazon Channel (1735) et Novo 19 (2670) sont référencés et ont des
liens de films. T18 n’apparaît pas dans les fournisseurs France de JustWatch ;
aucun identifiant ni catalogue n’est inventé. France.tv gratuit n’est pas confondu
avec France TV Amazon Channel. Les locations Apple TV Store et ARTE VOD restent exclues.
Arte et Novo19 nécessitent une app compatible ou un navigateur utilisable sur la TV.

- https://www.justwatch.com/fr/plateforme/apple-tv-plus
- https://www.justwatch.com/fr/plateforme/arte
- https://www.justwatch.com/fr/plateforme/france-tv-amazon-channel
- https://www.justwatch.com/fr/plateforme/cine-plus-ocs-amazon-channel
- https://www.justwatch.com/fr/plateforme/insomnia-amazon-channel
- https://www.justwatch.com/fr/plateforme/novo19

## France.tv gratuit (1.5.14)

Dans **Mes plateformes**, **France.tv** désigne désormais le catalogue gratuit
provenant directement de https://www.france.tv/films/. **FranceTV (Amazon)** a été retiré en version 1.5.15 ; ses anciennes sélections
sont ignorées. France.tv gratuit et l’historique sont conservés.
Le nouveau choix France.tv est à cocher si vous utilisez cette application.

Les cartes cinéma marquées France TV sont rapprochées de TMDB avec titre,
année de production et réalisateur. Les propositions et recommandations doivent
satisfaire les mêmes critères que les autres films. Les partenaires, les fiches
masquées, les replays à venir et les droits expirés sont exclus. Le catalogue est
mis en cache en mémoire pendant 15 minutes ; la fiche est revérifiée au moment
de l’ouverture. Les dates de diffusion ne remplacent pas l’année de sortie du film.

L’identifiant local négatif du service n’est jamais envoyé comme fournisseur TMDB.
Les titres et métadonnées des films sont recherchés sur TMDB ; aucun compte
france.tv ni historique de visionnage n’est envoyé à CinéChoix. Les requêtes vers
`www.france.tv` lisent uniquement les pages publiques (limite 4 Mio), sans extraire
les flux vidéo. L’ouverture vise `fr.francetv.pluzz` si elle est installée, sinon
un navigateur compatible. Si aucune app ne sait ouvrir le lien, un bouton propose
le Play Store officiel pour installer france.tv. France.tv gratuit n’ouvre pas Prime Video.

Limites : cette structure publique Next.js n’est pas une API contractuelle et
peut changer. Seuls les films exposés dans la page cinéma sont parcourus. Les
correspondances strictes peuvent exclure un film avec titre, année ou réalisateur
incohérent entre les sources. En cas de panne france.tv, les autres services
sélectionnés restent utilisables. Aucun démarrage automatique de lecture.

Logo france.tv gratuit : favicon officiel, https://www.france.tv/favicons/favicon-192.png.
Fixtures de test : extraits minimaux des données publiques des cartes et de la
fiche « Des hommes d’influence », relevées le 7 novembre 2026 ; descriptions et
images exclues des fixtures.

La version 1.5.16 lit les dates de droits france.tv avec `OffsetDateTime`, compatible
avec Android 11. Un test matériel couvre les décalages horaires, les dates UTC et
les droits invalides ; le comportement ancien écartait tous les replays sur la TV.

Depuis la version 1.5.17, Novo19 est détecté sous le nom de paquet officiel
`com.ouestfrance.novoplus`. Lorsque l’app manque, CinéChoix propose son installation
sur le Play Store, tout en conservant un bouton « Site web ». Si elle est présente,
le lien de film JustWatch est envoyé à cette application, avec repli manuel si
elle ne sait pas traiter le lien. Aucun APK tiers n’est téléchargé.

Source : https://play.google.com/store/apps/details?id=com.ouestfrance.novoplus

## Insomnia via Canal+ (1.5.18)

Insomnia utilise les pages publiques officielles
https://www.canalplus.com/chaines/insomnia/ et les fiches des films qui y sont
marquées Insomnia. L’offre Amazon (1735) est retirée ; une sélection enregistrée
pour cette ancienne offre devient Insomnia (Canal+) sans effacer l’historique.
Il n’existe pas de lecteur Insomnia autonome identifié sur son site officiel :
https://insomnia-lachaine.com/fr/abonner. L’accès Canal+ doit inclure Insomnia.

Le lecteur de catalogue partagé avec france.tv vérifie titre, année, réalisateur
et fenêtre de droits avant de proposer un film. Le lien est revérifié avant
l’ouverture dans l’app Canal+ installée, avec navigateur en recours. Les programmes
d’autres chaînes et les locations Canal VOD sont exclus. Aucun compte Canal+,
flux vidéo ou licence DRM n’est récupéré ; aucun achat ni abonnement n’est effectué.
Le jeton TMDB n’est jamais transmis à Canal+. Les pages publiques `www.canalplus.com`
sont lues avec une limite de 4 Mio et un User-Agent compatible avec le site.

Cette structure publique peut changer. Seuls les films exposés sur la page Insomnia
sont parcourus ; le catalogue ne vérifie pas les droits du compte Canal+ de la TV.
Les identifiants locaux -1 et -2 ne sont jamais envoyés comme fournisseurs TMDB.
Le logo Insomnia est désormais celui du site officiel, sans la marque Amazon :
https://insomnia-lachaine.com/upload/media/logo-insomnia-header-65f31abc171bd.png.

## Ciné+OCS via Canal+ (1.5.19)

Le choix Ciné+OCS utilise désormais le catalogue officiel
https://www.canalplus.com/chaines/cine-plus-ocs/ et ouvre les films dans Canal+.
L’ancienne sélection Amazon (685) est remplacée par le service local -3 ; les
films vus, avis et autres filtres sont conservés. L’accès Canal+ doit inclure Ciné+OCS.

Le parseur Canal+ est partagé avec Insomnia. Il exclut les autres chaînes et
Canal VOD, rapproche titre/année/réalisateur avec TMDB et utilise en priorité
`availabilityEndDate` pour les droits du replay. La fin de diffusion TV indiquée
dans le JSON-LD peut être antérieure à la fin du replay et ne doit pas le masquer.
Les mentions « S’abonner » de la page anonyme ne déclenchent aucune souscription.

Les contrôles, limites de source publique et absence de lecture automatique sont
les mêmes que pour Insomnia. Le logo est celui de la page officielle Canal+.

Depuis la version 1.5.20, ARTE absent propose son installation via la fiche officielle
Play Store `tv.arte.plus7`, avec un recours « Site web ». Les choix d’installation
utilisent maintenant le paquet Android connu du service pour éviter les oublis
entre ARTE, Novo19 et france.tv. La lecture vidéo n’est pas lancée par l’installation.
Source : https://play.google.com/store/apps/details?id=tv.arte.plus7

Dans « Mes plateformes », la version 1.5.21 affiche un repère vert **0 €** sur
M6+, Arte, Novo19 et france.tv. Il signale un accès gratuit de base, hors options
payantes. Les offres payantes avec publicité (Netflix et Prime Video, notamment)
ne portent pas ce repère. Le texte reste lisible par les lecteurs d’écran.

## Connexion Google Drive sur TV (1.5.27)

Dans **Réglages → Sauvegarde et restauration → Google Drive**, choisir **Se connecter à Google**. La TV affiche un grand QR code qui ouvre la page officielle Google avec le code prérempli. Le code et l’URL restent visibles pour une saisie manuelle. Après autorisation, **Sauvegarder sur Drive** crée une nouvelle sauvegarde et **Restaurer depuis Drive** liste les sauvegardes du compte. Le remplacement des données locales demande confirmation.

Les sauvegardes sont stockées dans un dossier **CinéChoix** dans « Mon Drive ». L’autorisation `drive.file` limite l’accès aux fichiers créés ou utilisés avec l’application, sans accès général au Drive. Les fichiers exportés auparavant via le sélecteur Android restent indépendants ; ils peuvent être importés sur PC avant une nouvelle sauvegarde Google Drive. La déconnexion locale conserve ces sauvegardes. Les nouvelles sauvegardes Drive et les exports locaux contiennent les critères et l’historique du profil. Si Drive est connecté, enregistrer le jeton TMDB déclenche toujours une sauvegarde de ces données. Les archives Drive de versions antérieures peuvent contenir un jeton TMDB. La restauration conserve le jeton déjà configuré sur l’appareil. Sur un appareil neuf, saisir le jeton localement après restauration si besoin. Les jetons de connexion Google restent hors des sauvegardes et le jeton de renouvellement est chiffré par AndroidKeyStore.

Google Drive est facultatif. Pour l’activer dans une compilation, créez votre propre client OAuth **TVs and Limited Input devices** dans un projet avec l’API Google Drive et le périmètre `drive.file`. Conservez le JSON hors du projet et transmettez son chemin à Gradle avec `-PcinechoixGoogleOAuthFile=/chemin/prive/google-oauth.json`. Le build standard laisse Google Drive désactivé. Une compilation OAuth incorpore ces identifiants au binaire. Utilisez vos propres identifiants et réservez cette compilation à l’usage prévu.

Le sélecteur de fichiers reste proposé lorsqu’il existe réellement ; le faux sélecteur Android TV `DocumentsStub` n’est pas utilisé. Le code de connexion respecte l’intervalle de polling Google, le ralentissement, l’expiration et le refus. Quitter l’application ou annuler abandonne la connexion.

Documentation officielle : https://developers.google.com/identity/protocols/oauth2/limited-input-device et https://developers.google.com/workspace/drive/api/guides/api-specific-auth

Le serveur OAuth Google refuse actuellement `drive.appdata` pour le device flow (`invalid_scope`), bien que ce niveau soit mentionné dans sa documentation. Le 8 novembre 2026, le parcours `drive.file` a été confirmé par une réponse réelle HTTP 200 de `/device/code`.

QR de connexion : génération locale avec ZXing Core 3.5.4 (Apache 2.0), licence incluse dans les assets de l’APK. Le QR contient uniquement l’URL Google et le code utilisateur, jamais le device_code ni les jetons.

## Site de présentation

Les pages statiques de présentation, de confidentialité et de conditions sont dans `website/`.

## Lecture des bandes-annonces

CinéChoix recherche une bande-annonce à la demande et privilégie la VF, puis la
VOSTFR, puis la VO anglaise lorsque ces versions sont disponibles. La fiche revient
à la fin de la vidéo, après Retour ou si la bande-annonce ne peut pas être lue.

NewPipeExtractor résout les flux publics YouTube. Media3/ExoPlayer lit les flux MP4
ou HLS et limite la sélection à 1280 × 720, 30 images/s et 3 Mbit/s. Le lecteur
vérifie les destinations HTTPS de chaque requête vidéo, y compris les redirections
et les segments HLS, et les limite à `googlevideo.com` et ses sous-domaines.
Les requêtes vidéo ne transmettent ni le jeton TMDB ni les identifiants Google Drive.

La lecture dépend de la disponibilité des vidéos et des évolutions de YouTube.
NewPipeExtractor est sous GPL-3.0-or-later. La licence est incluse dans les
ressources de l’APK et les
[sources de la version utilisée](https://github.com/TeamNewPipe/NewPipeExtractor/tree/v0.27.1)
sont accessibles. Vérifiez les obligations de licence avant de redistribuer un APK.

## Recommandations personnalisées

Les films vus, refusés et déjà aimés ne sont pas reproposés. Les critères de
plateformes, genres, années et durée restent stricts. Les notes TMDB valides
strictement inférieures à4/10 excluent un film à partir de100votes ; 4/10 passe,
et un film peu noté ou sans note reste éligible. Une note invalide est traitée
comme absente, sans bonus artificiel.

Les candidats des pages de découverte et des favoris TMDB sont mélangés avant
le choix du lot. Le classement donne la priorité à la note TMDB pondérée par
le nombre de votes (valeur de départ de 6,5 avec un poids de 100), arrondie au
demi-point. Au sein d’un même palier, l’affinité avec les genres départage les
films, puis la note pondérée exacte et la date de sortie décroissante. Le
classement porte sur les candidats chargés. CinéChoix prépare cinq fiches au
départ et complète la file en arrière-plan à chaque proposition affichée.
Il charge les visuels et met en mémoire tampon le début des bandes-annonces
disponibles. La lecture se lance à la demande. Quand une bande-annonce est
indisponible, son bouton est barré et désactivé, et les touches Lecture/Pause
restent sans effet.

Chaque film aimé apporte +3 à son ensemble de genres, un film vu mais pas aimé
-3, et un refus -1. Le poids d’un film est partagé entre ses genres ; l’affinité
d’un candidat est la moyenne de ses genres. Ces signaux modifient l’ordre, sans
exclure automatiquement un genre. Les nouveaux avis reclassent aussi les films
préchargés, en conservant les pages déjà parcourues. Indécis reste neutre.

L’historique et les sauvegardes conservent les genres et l’avis négatif explicite
(champs optionnels compatibles avec les sauvegardes précédentes). Les anciens
liked=false ne deviennent pas des avis négatifs. Sans genres enregistrés, un
ancien avis ne contribue pas au profil local ; les anciens favoris continuent
d’alimenter les recommandations TMDB. L’annulation rétablit aussi l’avis et les
genres précédents. Aucun nouvel endpoint ni service externe de profilage ; le profil est calculé localement.


## Profils indépendants

À chaque démarrage, choisir **Famille**, un autre profil ou **Créer un profil**.
Le menu **↑ → Changer de profil** permet de revenir à ce choix. Le nom actif
reste visible près de Réglages. Les noms sont uniques et limités à40caractères.
La recréation de l’écran et le retour d’un sélecteur de fichiers conservent le
profil choisi ; un nouveau démarrage demande à nouveau de le sélectionner.

Chaque profil possède son historique, ses avis, ses favoris, ses recommandations,
ses plateformes, critères, pays et réglages d’accès au catalogue. Un nouveau
profil commence sans historique ni plateformes sélectionnées, avec les valeurs
par défaut de l’application. Le jeton catalogue personnel reste modifiable dans
ce profil. Changer de profil arrête le travail et la vidéo en cours et vide les
films préchargés : aucune fiche de l’ancien profil ne reste affichée.

**Famille** conserve toutes les données et la connexion Google de l’ancienne
version, sans copie ni réinitialisation. Les autres profils ont chacun leur
connexion Google chiffrée et peuvent utiliser le même compte Google ou des comptes
différents. Configurer Drive dans le profil concerné via **Sauvegarde et restauration
→ Google Drive**. Une déconnexion concerne uniquement le profil actif.

Les sauvegardes Drive portent le nom du profil dans leur fichier et sont filtrées
par profil, même sur un compte Google commun. Les anciennes sauvegardes sans
étiquette appartiennent à Famille. Pour retrouver un profil sur un autre
appareil, recréer le même nom puis connecter le même compte Google. Un nom
normalisé identifie le profil dans les métadonnées privées Drive ; son identifiant
local isole les préférences et l’alias AndroidKeyStore. CinéChoix propose la
restauration Drive à l’ouverture d’un profil sans jeton TMDB. Une restauration
nomme sa cible et remplace les plateformes, critères et l’historique du profil actif.
Les archives anciennes contenant un jeton restent lisibles. La restauration ignore
leur jeton et conserve la configuration locale. [Rapport et mesures pour les archives historiques](docs/SECURITY_TMDB.md).

Dans **↑ → Code PIN du profil**, vous pouvez protéger le profil actif avec un
code de quatre chiffres, masqués dès la saisie. CinéChoix le demande lors du choix du profil. Pour
modifier ou supprimer le code, saisissez d’abord le PIN actuel. Le code est
conservé sur l’appareil sous forme d’empreinte et ne figure pas dans les sauvegardes.

Sur un profil personnel, après **Déjà vu → Oui**, vous pouvez proposer le film
aux autres profils du même appareil, Famille comprise. Le film apparaît en
priorité avec la mention **« Aimé par… »** et l’avatar du profil qui le partage.
Il peut apparaître en dehors des critères habituels du destinataire. La fiche
indique si le film est indisponible sur ses plateformes. Les films qu’il a
déjà classés sont écartés.
