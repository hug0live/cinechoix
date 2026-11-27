# Phase 2 · validation technique

Travail isolé sur `prototype/react-native`. Les APK sont des builds Release
signés avec une clé de test. Ils utilisent des identifiants distincts
`fr.cinechoix.prototype` et `fr.cinechoix.prototype.tv`. Ils coexistent avec
`fr.cinechoix`. Aucun envoi sur les stores.

## Installation et reproduction

Sur Linux, utiliser Node 24, JDK 17 et le SDK Android 36. Le script régénère le
projet Android contenu dans ce dossier.

```bash
rtk bash build-android-arm.sh mobile
rtk bash build-android-arm.sh tv
rtk adb devices -l
rtk adb -s SERIAL_PHONE install -r artifacts/cinechoix-prototype-mobile-arm.apk
rtk adb -s SERIAL_TV install -r artifacts/cinechoix-prototype-tv-arm.apk
rtk npm run check
rtk npm test
```

Les captures Android et les mesures brutes de l’émulateur sont dans
`artifacts/` sur le PC. Utiliser `sha256sum -c SHA256SUMS` depuis ce
dossier pour vérifier les APK.

Les deux APK contiennent `armeabi-v7a` et `arm64-v8a`. Le chemin
`artifacts/` est ignoré par Git. La Philips de test annonce seulement
`armeabi-v7a,armeabi`, ce qui rend le binaire 32 bits indispensable sur cet
appareil.

Pour lancer les parcours Android, installer le build Release `x86_64`
de la variante sur un émulateur de même type, puis exécuter :

```bash
rtk mkdir -p artifacts/screenshots
rtk python3 smoke-android.py SERIAL_EMULATEUR tv artifacts/screenshots/tv
rtk python3 smoke-android.py SERIAL_EMULATEUR mobile artifacts/screenshots/mobile
rtk node --experimental-strip-types probe-integrations.ts tmdb FICHIER_JETON_LOCAL fixtures/java-backup-v1.json
rtk node --experimental-strip-types probe-integrations.ts drive FICHIER_CLIENT_OAUTH_LOCAL
```

Utiliser le numéro `emulator-…` correspondant à chaque variante. Les jetons
de test sont lus sur le PC ou saisis dans l’application et restent hors Git.

## Protocole de comparaison physique

1. Installer les deux applications côte à côte. Régler résolution, fréquence
   d’affichage, profil, réseau et langue de manière identique. Noter modèle,
   ABI, version Android, APK exacts et conditions du test. Comparer les
   scénarios à contenu identique et alterner l’ordre Java/RN.
2. Pour le premier affichage Android et la mémoire au repos, exécuter
   `rtk python3 benchmark-android.py SERIAL_TV --runs 5`. La sonde alterne
   cinq démarrages à froid, relève `am start -W` et le PSS de `dumpsys meminfo`
   cinq secondes après l’ouverture. Ce chiffre mesure le premier affichage
   de l’Activity. Mesurer à part le délai jusqu’à une fiche utilisable si
   l’une des applications démarre sur le sélecteur de profils.
3. Ouvrir le même profil et préparer cinq fiches dans chaque application.
   Réinitialiser `adb shell dumpsys gfxinfo PAQUET reset`, effectuer dix
   transitions à la télécommande, puis relever `gfxinfo PAQUET framestats`.
   Publier le nombre d’images, le p50, le p95 et le taux d’irrégularité. Exclure
   les transitions déjà perturbées par l’ouverture d’une application tierce.
4. Mesurer le délai **touche → titre visible** sur un enregistrement à 60 ips,
   en produisant une référence d’entrée synchronisée. Relever aussi le PSS
   après la file remplie et pendant la lecture. Séparer réseau froid, file
   chaude et retour d’une application externe.
5. Pour **Lecture → première image**, utiliser le même clip, la même résolution
   et la même source sur les deux applications. Exécuter dix essais froids
   et dix essais préchargés. Sur RN, l’indicateur du prototype utilise
   `onFirstFrameRender`. Sur Java, utiliser la capture vidéo externe ou une
   version instrumentée du même scénario. Toujours distinguer une vidéo
   locale, un flux réseau et un lecteur fournisseur avec publicités.

Le prototype Java/RN n’a pas encore une fixture vidéo commune. Un délai
Blender local ne mesure donc pas un gain par rapport au pipeline Java/YouTube.
L’iPad n’a pas été exécuté. Sur Apple physique, la télécommande Siri, la stabilité après veille, le
décodage matériel, la pression mémoire, les publicités et les liens vers des
applications réellement installées restent à vérifier.

## Vidéo et conditions des fournisseurs

| Chemin | Android et Android TV | iOS | tvOS | Publicités et préchargement |
|---|---|---|---|---|
| Média autorisé, `expo-video` | MP4 H.264/AAC intégré | AVPlayer via Expo | AVPlayer via Expo | Essai froid/chaud avec un clip Blender CC BY 3.0 et un lecteur préparé hors écran. Le droit de précharger dépend des droits du flux. |
| Lecteur officiel YouTube intégré | WebView prototype. Dépend du fournisseur WebView du système et des restrictions de la vidéo. | WKWebView via `react-native-webview` | Le module WebView est exclu de l’autolinking. Aucun lecteur intégré YouTube tvOS n’est validé. | Une seule instance visible, lecture demandée au chargement après l’action utilisateur, sans téléchargement de flux ni masquage des publicités. Aucune vidéo YouTube n’est préparée hors écran. |
| Lien externe | Possible selon appareil et fournisseur | Possible selon Universal Links | À valider par app installée | Solution de repli, distincte de la lecture intégrée demandée. |

L’option `Précharger le clip Blender` permet de comparer le premier rendu
du même média à la demande et après préparation. Ce test ne garantit ni le
démarrage d’un flux commercial ni le passage entre deux bandes-annonces
distantes. Le navigateur peut refuser l’autoplay ou YouTube refuser
l’intégration, selon la vidéo, son origine, le compte ou le réseau.

Pour reproduire l’essai YouTube, ouvrir les réglages et lancer `Essayer le
lecteur officiel YouTube`. Vérifier que l’image progresse sans deuxième appui.
Pour le clip local préchargé, activer `Précharger le clip Blender` et revenir
à la première fiche avant de lancer la lecture. Les deux parcours affichent
un bouton de retour en dehors du lecteur.

La variante distribuée devra préserver les contrôles et l’attribution du
lecteur YouTube. Pour tvOS, il faut une source ou un lecteur autorisé par le
fournisseur avec prise en charge Apple TV. Les règles Apple §5.2 et les droits
de diffusion s’appliquent aussi aux sites et services tiers.
[Règles du lecteur YouTube](https://developers.google.com/youtube/terms/required-minimum-functionality) ·
[Politiques YouTube](https://developers.google.com/youtube/terms/developer-policies/) ·
[Apple App Review Guidelines](https://developer.apple.com/app-store/review/guidelines/) ·
[Expo Video](https://docs.expo.dev/versions/v56.0.0/sdk/video/) ·
[WebView SDK 56](https://docs.expo.dev/versions/v56.0.0/sdk/webview/).

## Intégrations et dépendances

- `probe-integrations.ts tmdb FICHIER_LOCAL [SAUVEGARDE]` appelle TMDB avec un
  jeton local et vérifie la liste puis la fiche détaillée. Il ne journalise ni
  le jeton ni les titres. `backup` vérifie le JSON émis par l’encodeur Java.
  Le prototype applique en mémoire la région, les genres, les années, la
  durée, les identifiants de plateformes TMDB et l’exclusion des films classés.
  Il reprend un jeton TMDB valide si présent. Les catalogues de replay et la
  persistance ne font pas partie de cet import.
- `probe-integrations.ts drive CLIENT_OAUTH_LOCAL` demande le code,
  attend le consentement, échange le code contre un jeton temporaire,
  liste les fichiers accessibles et lit la sauvegarde la plus récente.
  Il fonctionne en lecture seule. Le client et les jetons restent hors Git.
  Cet essai sur PC ne valide pas les flux OAuth de production par plateforme.
- Dépendances épinglées : Expo **56.0.24**, modèle Expo **56.0.38**, React
  Native TV **0.85.3-3**, React **19.2.3**, Expo Video **56.1.4**, Expo Image
  **56.0.13**, Expo Intent Launcher **56.0.4**, WebView **13.16.1**, plugin TV
  **0.1.7**. Ces modules sont MIT. TypeScript **5.9.3** est Apache-2.0.
  Le code du prototype évite le doublon de RN stock avec
  `legacy-peer-deps=true`.
- Les 13 alertes npm incluent les dépendances transitives de trois avis.
  `zod` 3.25.76 arrive via `@expo/cli` 56.1.27. Une validation de
  collections peut épuiser la mémoire dans les versions concernées.
  Le code du prototype n’utilise pas Zod. `glob` 11.1.0 et 13.0.7
  arrivent via les outils Expo et le plugin TV. L’avis concerne leur
  annulation de parcours du système de fichiers. `minimatch` intervient
  dans la même chaîne et l’avis concerne le traitement de certains
  motifs. Aucune exposition de ces outils depuis l’interface n’a été
  identifiée. Le graphe npm à lui seul ne prouve pas leur présence dans
  le binaire distribué.
  [Zod](https://github.com/advisories/GHSA-mrhx-c7xc-m3w5) ·
  [glob](https://github.com/advisories/GHSA-3g3m-2fjr-6pw4) ·
  [minimatch](https://github.com/advisories/GHSA-g3hv-75wg-m249).
- Pour résoudre l’ensemble du graphe, npm suggère entre autres Expo
  **58.1.0** et un retour du plugin TV à **0.1.5**. Ces changements
  n’ont pas été appliqués. Ils exigent de vérifier le couple Expo/fork TV,
  les quatre builds et les tests UI. Les scripts d’audit et de build
  permettent de réessayer sur une branche dédiée.

Pour Google Drive, les TV peuvent utiliser le code d’appareil et les scopes
`drive.appdata` ou `drive.file`. Sur mobile, utiliser Google Sign-In ou une
session d’authentification système avec le client OAuth de la plateforme.
L’étape décisive pour la migration sera de confirmer que le même compte et
la configuration OAuth retenue donnent accès aux sauvegardes de la version
Java. [Flux Google pour TV](https://developers.google.com/identity/protocols/oauth2/limited-input-device) ·
[Politiques OAuth Google](https://developers.google.com/identity/protocols/oauth2/policies).

Pour la publication, vérifier également les droits d’utilisation des contenus
et des visuels présentés dans l’application et dans la fiche du store.
[Politique de propriété intellectuelle de Google Play](https://support.google.com/googleplay/android-developer/answer/9888072).

## Résultats

| Essai | Statut | Résultat observé |
|---|---|---|
| Builds Android Release ARM | Réussi | Deux APK signés avec la clé de test, `arm64-v8a` et `armeabi-v7a`. Identifiants distincts, activité Leanback présente côté TV. |
| Android TV sur émulateur | Réussi | Focus initial sur Regarder. Gauche et droite ouvrent les confirmations, Haut ouvre les réglages, Lecture/Pause, Lecture et Pause lancent le clip, Retour revient à la fiche, Bas passe au film suivant et la file se réapprovisionne. OK déclenche l’ouverture Netflix, que l’émulateur sans application compatible refuse. |
| Android smartphone sur émulateur | Réussi | Fiche en portrait sur Pixel 6a, toucher pour lire le clip intégré, retour et changement de fiche, cinq fiches d’avance après réapprovisionnement. |
| YouTube officiel sur Android et Android TV émulateurs | Réussi | Le clip de démonstration a démarré automatiquement dans WebView après action utilisateur, sur les deux émulateurs. Latence, publicités, deuxième bande-annonce et commandes du lecteur à la télécommande physique non mesurées. |
| Passage entre deux bandes-annonces TMDB | Partiel | Deux films du catalogue réel ont démarré dans YouTube intégré sur l’émulateur Android mobile, en revenant à la fiche entre les deux. Chaque vidéo affichait déjà une image vidéo à la capture environ 8 s après la demande. Premier rendu, publicités et répétabilité non instrumentés. |
| Lecture MP4 autorisée sur Android TV | Réussi | Première image à 533, 872 et 956 ms à la demande, et 102 ms après préchargement sur l’émulateur x86_64. Le chronomètre commence au montage du lecteur. |
| Démarrage et mémoire Java/RN sur le même émulateur TV | Partiel | Cinq démarrages à froid par APK Release. Médianes Java **522 ms / 20,4 Mio PSS**, RN **350 ms / 75,8 Mio PSS**. Écrans initiaux différents. |
| Démarrage et mémoire Java/RN sur le même émulateur mobile | Partiel | Cinq démarrages à froid par APK Release. Médianes Java **485 ms / 28,3 Mio PSS**, RN **365 ms / 86,2 Mio PSS**. Écrans initiaux différents. |
| Fluidité et délai entre fiches | Partiel | Cinq raccourcis Bas sur des fiches locales RN. `gfxinfo` relève seulement 6 images, p50 17 ms, p95 32 ms, 4 images irrégulières. Cet échantillon ne mesure pas le délai touche → titre ni la fluidité du parcours Java. |
| Build iOS et tvOS sur macOS distant | Réussi | Les deux applications Release pour simulateur ont été compilées et les deux artefacts ont été téléchargés. [Exécution GitHub Actions](https://github.com/hug0live/cinechoix/actions/runs/46045187961). |
| iOS · interface et lecteur MP4 | Partiel | Le parcours XCUITest a réussi sur deux exécutions. Sur l’une, le clip local a affiché sa première image à 1 485 ms. La dernière exécution a échoué sur l’attente de la fiche et la lecture, alors que l’arbre d’accessibilité final montrait la fiche. Trois captures du parcours réussi. [Exécution réussie](https://github.com/hug0live/cinechoix/actions/runs/46046769759) · [Dernière exécution](https://github.com/hug0live/cinechoix/actions/runs/46047270483/job/140669544916). |
| YouTube officiel sur iOS | Échoué | La WebView a affiché le lecteur et le retour à la fiche fonctionne. Les deux captures montrent la demande YouTube de s’identifier pour confirmer que l’utilisateur est humain. Aucune lecture observée sur le simulateur GitHub Actions. |
| tvOS · interface et lecteur MP4 | Réussi | XCUITest sur Apple TV 4K de 3e génération. Focus initial, Lecture/Pause, première image du clip local à 1 564 ms, retour avec Menu et transition avec Bas. Trois captures exportées. [Test tvOS](https://github.com/hug0live/cinechoix/actions/runs/46046769759/job/140667863466). |
| YouTube intégré sur tvOS | Non exécuté | WebView n’est pas prise en charge pour cette cible. Il reste à obtenir un lecteur ou un flux de bandes-annonces autorisé sur tvOS. |
| Mesures sur appareils physiques | Non exécuté | Aucun smartphone physique connecté. La TV était utilisée par CANAL+ et n’a pas été interrompue. |
| Catalogue authentifié TMDB | Réussi | La sonde TypeScript a retourné 20 films, une fiche détaillée et une référence de bande-annonce. Le prototype sur émulateur Android mobile a affiché le catalogue, changé de film et reconstitué cinq fiches d’avance. |
| Import JSON Java | Réussi | Export synthétique généré par l’encodeur de l’application Java, lu par le prototype et appliqué à une vraie requête TMDB. Périmètre de l’import décrit ci-dessus. |
| Google Drive | Partiel | Délivrance du code d’appareil réussie. Le premier code a expiré et la relance n’a pas obtenu de jeton. L’échange du jeton, la liste et la lecture de la sauvegarde restent à vérifier. Parcours Android mobile, iOS et tvOS non exécutés. |
| Liens profonds Android TV | Partiel | Netflix, Disney+ et Apple TV sont résolus par le gestionnaire de paquets de la Philips. Aucune application n’a été ouverte. Prime Video n’a aucun résolveur pour le lien essayé. Liens Apple et Android mobile non exécutés. |
| Tests statiques et métier | Réussi | Vérification TypeScript et six tests Node, dont la file et l’import Java. |
| Audit npm | Échoué | La commande signale 13 alertes dans le graphe de production npm, dont 2 élevées et 11 modérées. Analyse ci-dessus. |

React Native TV reste le choix provisoire pour mutualiser l’interface et la
logique entre téléphone et TV. Les raccourcis et le lecteur de médias autorisés
fonctionnent sur l’émulateur Android TV avec un petit adaptateur Kotlin pour
les touches média. Le prototype KMP de phase 1 a compilé une règle métier pour
les deux simulateurs Apple. Il ne fournit aucun parcours d’interface ou de
lecture à comparer. Les mesures Android du protocole comparent l’application
Java existante au prototype RN. La lecture intégrée d’un catalogue de
bandes-annonces autorisé sur tvOS reste un critère avant migration complète.
Voir le [comparatif de phase 1](README.md#comparaison-sur-les-essais).
