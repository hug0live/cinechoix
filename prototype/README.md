# Cineligia · Expo et React Native TV

Direction Contrechamp, par Majoly. La [validation du rebranding](../docs/VALIDATION_CONTRECHAMP.md) rassemble les captures et les essais Android. Les sections de bilan ci-dessous décrivent les étapes historiques.

Ce sous-projet utilise un identifiant distinct sur chaque cible. Il ne remplace pas
l’application Android existante. La même fiche TypeScript est utilisée sur les
quatre cibles. La disposition, le focus et quelques intégrations dépendent de
`Platform.isTV` et `Platform.OS`.

Les APK ARM, le protocole et les résultats les plus récents figurent dans le
[rapport de phase 2](PHASE2.md). Le bilan ci-dessous décrit la phase 1.

## Reproduire

Depuis ce dossier, utiliser Node 24, JDK 17 et un SDK Android 36. Générer chaque
variante dans un répertoire de travail distinct ou conserver son APK avant de
régénérer la variante suivante.

```sh
npm ci
npm run check
npm test

# Android smartphone, puis Android TV en répétant avec EXPO_TV=1.
export EXPO_TV=0
npx expo prebuild --platform android --clean --no-install --template expo-template-bare-minimum@56.0.38
(cd android && ./gradlew :app:assembleRelease -PreactNativeArchitectures=x86_64)
adb -s emulator-5582 install -r android/app/build/outputs/apk/release/app-release.apk
python3 smoke-android.py emulator-5582 mobile /tmp/cinechoix-mobile
```

Pour TV, le script reçoit `tv` à la place de `mobile`. Il refuse tout numéro
de série qui ne désigne pas un émulateur. Les deux APK d’essai pèsent environ 33,7 Mo chacun. La variante Release de ce modèle est
signée avec la clé de test Android. Le workflow GitHub de la branche construit
sans signature pour les simulateurs Apple. Les deux applications sont des
artefacts séparés. Aucun compte Apple ni EAS n’est requis pour ces compilations
simulateur. Aucun identifiant privé ne doit être ajouté aux fichiers du projet.

### Parcours de phase 4

- Choisir Famille ou un profil au démarrage. Le PIN se règle dans Profils et critères.
- Configurer seulement l’origine HTTPS du relais avec `EXPO_PUBLIC_CATALOGUE_URL` pour un essai autorisé. Sans ce réglage, utiliser le catalogue de démonstration et la bibliothèque locale.
- Le clip Blender crédité dans À propos est lu localement. Les bandes-annonces officielles du catalogue s’ouvrent sur YouTube. Les offres JustWatch sont consultées via TMDB.
- Les imports v1 demandent une confirmation du profil cible. Les exports locaux excluent les secrets. Drive est une sonde en ligne de commande à valider séparément.

Le [rapport de phase 4](../docs/PHASE4_VALIDATION.md) décrit le relais, les sources, les sauvegardes et les vérifications restantes.

## Dépendances évaluées

| Dépendance | Licence | Rôle et limite |
|---|---|---|
| Expo 56.0.24, modèle natif 56.0.38 | MIT | SDK stable, choisi pour son couple documenté avec RN TV 0.85. L’épinglage du modèle évite de générer un projet d’un autre SDK. |
| React 19.2.3 et React Native TV 0.85.3-3 | MIT | Le fork fournit `Platform.isTV`, les événements TV et les propriétés de focus. Le fork et Expo doivent évoluer ensemble. |
| @react-native-tvos/config-tv 0.1.7 | MIT | Génère les variantes Android TV et Apple TV à partir de la même configuration. Plugin dédié au fork, à vérifier lors de chaque montée de SDK. |
| expo-video 56.1.4 | MIT | Lecteur natif Android/iOS/tvOS. La licence du module ne donne aucun droit supplémentaire sur les vidéos de tiers. |
| expo-image 56.0.13 | MIT | Affichage et préchargement d’images sur Android/iOS/tvOS. Ajouté après un crash du composant Image natif de la première combinaison testée. |
| expo-intent-launcher 56.0.4 | MIT | Ouverture Android seulement. Le projet génère les déclarations de visibilité des paquets Netflix. |
| TypeScript 5.9.3 | Apache-2.0 | Vérification statique, tests Node sans framework de test supplémentaire. |

Le lockfile fixe aussi les dépendances transitives. Le pair npm du fork TV
peut installer une seconde copie de React Native standard. Le prototype utilise
`legacy-peer-deps` pour conserver une seule copie du fork. Ce point est un coût
de maintenance à vérifier à chaque changement de SDK. `npm audit --omit=dev`
a signalé 13 entrées sur le graphe évalué, dont 2 élevées (`@expo/cli` et
`zod`). Le signalement ne démontre pas une vulnérabilité du binaire embarqué,
mais l’analyse et la mise à niveau restent nécessaires avant publication.

[Guide Expo TV](https://docs.expo.dev/guides/building-for-tv/) ·
[Expo Video](https://docs.expo.dev/versions/v56.0.0/sdk/video/) ·
[Expo Image](https://docs.expo.dev/versions/v56.0.0/sdk/image/) ·
[IntentLauncher](https://docs.expo.dev/versions/v56.0.0/sdk/intent-launcher/) ·
[OAuth sur les appareils à saisie limitée](https://developers.google.com/identity/protocols/oauth2/limited-input-device).

Modules à évaluer dans une version complète, sans les installer dans ce prototype :
[SecureStore](https://docs.expo.dev/versions/v56.0.0/sdk/securestore/) (MIT,
tvOS documenté), [AuthSession](https://docs.expo.dev/versions/v56.0.0/sdk/auth-session/)
(MIT, OAuth navigateur pour mobile), [DocumentPicker](https://docs.expo.dev/versions/v56.0.0/sdk/document-picker/)
(MIT, tvOS absent) et [WebView](https://docs.expo.dev/versions/v56.0.0/sdk/webview/)
(MIT, tvOS absent). La connexion TV et le transfert de sauvegardes sur Apple
TV nécessitent leurs propres parcours. Le lecteur intégré YouTube des mobiles
demande un test distinct et une validation des conditions fournisseur.

## Résultats et décision

Les résultats d’exécution et la comparaison Kotlin figurent ci-dessous.

### Vérifications réellement exécutées

| Parcours | Résultat |
|---|---|
| Android smartphone | APK Release x86_64 compilé sur Linux, puis lancé sur un émulateur API 36. La fiche en portrait, les commandes tactiles, la lecture effective du clip et le passage à la fiche suivante sont vérifiés. |
| Android TV | APK Release x86_64 compilé sur Linux, puis lancé sur un émulateur TV API 36. Focus initial sur Regarder, déplacement au D-pad, validation, lecture effective du clip, retour à la fiche et sélection du film suivant vérifiés. Les flèches déplacent le focus dans cette version. Les raccourcis directs de l’application Java et la fidélité visuelle complète restent à reproduire. |
| Fiches préchargées | Cinq fiches disponibles au départ et un remplacement après consommation vérifiés avec les données de démonstration. Le code de chargement réel prépare les détails et visuels du lot courant. Sur un essai mobile de cinq transitions, Android a compté 13 images, dont 9 signalées comme irrégulières, et un 95e percentile de 30 ms. Cet échantillon ne valide pas la fluidité sur matériel réel. Mémoire et préchargement vidéo multi-fiche restent à mesurer. |
| Sauvegardes | Lecture d’un JSON v1 avec et sans jeton optionnel vérifiée par les tests Node. La validation ne couvre qu’un sous-ensemble du schéma Java. Aucun import en base, export ou aller-retour entre applications. |
| TMDB | Requête de fiche, décodage des détails et conservation de la référence de bande-annonce testés avec HTTP simulé. Les deux variantes Android atteignent réellement TMDB et reçoivent le HTTP 401 attendu avec un jeton invalide. Un catalogue réel authentifié reste à tester. |
| Bande-annonce | Clip Blender CC BY 3.0 lu dans l’app sur les deux émulateurs Android. Le MOV original 853 × 480 échouait à l’initialisation du décodeur H.264 sur l’émulateur TV. Le clip a été réencodé en MP4 H.264/AAC 640 × 360. Lecture intégrée YouTube, mémoire tampon de plusieurs vidéos, lecture Apple et lecture sur appareils physiques à vérifier séparément. |
| Streaming | Android tente de lancer le paquet Netflix, avec un lien HTTPS de repli. Apple propose le lien HTTPS. Netflix n’était installé sur aucun émulateur. Le repli HTTPS a ouvert le navigateur ou le sélecteur Android sur mobile. L’ouverture de l’application Netflix et les liens par film ne sont pas validés. |
| Google Drive | Le client OAuth TV existant a reçu un code utilisateur HTTP 200 depuis Linux. Les diagnostics Android mobile et TV ont aussi obtenu un code utilisateur. Le marqueur de recherche des fichiers est testé avec HTTP simulé. Jetons et codes sont gardés en mémoire et ne sont pas inclus dans ce dépôt. Consentement complet, OAuth mobile dédié, identité du client, anciens fichiers et restauration entre appareils restent à vérifier sur chaque plateforme. |
| iOS et tvOS | Les deux compilations Release ont réussi sur GitHub Actions macOS depuis Linux. Les artefacts téléchargés contiennent le JavaScript et le MP4. Leurs plateformes sont iPhoneSimulator et AppleTVSimulator, SDK 26.5. Validation limitée à la compilation, sans lancement ni interaction Siri Remote. |

[Capture Android TV](captures/android-tv.png) · [Capture Android mobile](captures/android-mobile.png).

Le projet Android Java de référence a également passé ses 101 tests unitaires depuis le worktree expérimental. Les quatre tests TypeScript du prototype passent.

### Comparaison sur les essais

| Critère | React Native TV + Expo | Kotlin Multiplatform |
|---|---|---|
| Code réellement partagé | Une fiche React, un modèle TypeScript et des styles conditionnels pour les deux interfaces, avec variantes générées par Expo. Un petit plugin déclare les paquets de streaming sur Android. | Une règle Kotlin isolée a été compilée en framework pour les deux simulateurs Apple. Aucun écran ni lecteur KMP n’a été porté dans cet essai. |
| Chaîne de compilation | Android sur Linux et deux cibles Apple via macOS CI. Le premier prebuild a choisi le modèle d’un autre SDK. Un échec de résolution JDK a été observé avec le JDK 21 seul, puis un crash de l’image native au démarrage avec le premier graphe npm. Le prototype fixe le modèle, utilise JDK 17, évite la deuxième copie de RN et utilise Expo Image. | Le job a généré les deux frameworks à partir du même code avec Kotlin 2.4.21. On ne peut pas comparer ses temps de build à une application Expo complète. Le portage des API et l’intégration Swift restent hors de l’essai. |
| Expérience TV Android | Le prototype reproduit la structure de la fiche et permet les commandes au D-pad. Il manque les raccourcis directs, le casting et les badges de fournisseurs du client actuel. | Le maintien de la version Java actuelle préserve l’interface et le comportement établis. Le projet Apple natif et l’interface mobile nécessiteraient du code de présentation supplémentaire. |
| Maintenance solo | Une évolution d’écran peut rester dans TypeScript, avec un seul graphe d’état. La contrepartie observée est la coordination Expo, fork RN, modèle de génération, npm, Gradle et Xcode. | Les règles ne seraient écrites qu’une fois et les différences natives seraient explicites. Une évolution visuelle demanderait souvent une modification Android et une modification SwiftUI. |

**Recommandation pour un mainteneur solo assisté d’agents** : prendre Expo/RN TV
comme premier candidat pour la suite, sous réserve d’un essai Apple TV interactif
et de la validation des parcours Drive, liens streaming et sources vidéo. Le gain
observé porte sur le partage de la fiche et le coût d’une évolution visuelle.
La compilation seule ne garantit ni la parité TV ni l’accès aux fournisseurs.
Conserver l’application Java tant que ces validations n’ont pas abouti.


### Preuves de compilation distante

- [iOS et tvOS · première compilation avec le modèle Expo épinglé](https://github.com/hug0live/cinechoix/actions/runs/46039582301).
- [iOS et tvOS Release simulateur avec Expo Image et une seule copie de RN](https://github.com/hug0live/cinechoix/actions/runs/46040657551). Le même workflow a compilé le module KMP pour les deux simulateurs.
- [Compilations de la révision qui embarque le clip MP4](https://github.com/hug0live/cinechoix/actions/runs/46041022897).

Les échecs observés font partie du résultat. Un binaire compilé ne valide
pas la lecture, le focus ou le lancement du premier écran. Aucun APK ni
fichier de configuration OAuth privé n’a été ajouté au dépôt.
## Installer la bêta Android depuis un smartphone

Dans GitHub, ouvrir **Actions → Cineligia Android mobile**, sélectionner une exécution réussie pour `rebrand/cineligia` ou pour le tag manuel `cineligia-mobile-…`, puis télécharger `cineligia-mobile-…` dans **Artifacts**. Le téléchargement nécessite un compte GitHub connecté et reste disponible sept jours. Dans l’application Fichiers, extraire le ZIP, ouvrir `cineligia-mobile-release-arm.apk` et autoriser l’installation depuis cette source si Android le demande. Le fichier `.sha256` contient la somme du fichier APK. En cas de refus de mise à jour, conserver l’installation existante et ses données.

Les changements qui concernent la compilation déclenchent le workflow sur `rebrand/cineligia`. Si GitHub affiche **Run workflow**, choisir cette branche. Tant que le workflow est absent de la branche par défaut, on peut demander un nouveau build depuis le terminal Codex Cloud, sur un dépôt cloné dont `origin` contient la branche de développement.

```sh
git fetch origin refs/heads/rebrand/cineligia
git push origin "FETCH_HEAD:refs/tags/cineligia-mobile-$(date -u +%Y%m%d-%H%M%S)"
```

### Configuration GitHub initiale

Dans **Settings → Secrets and variables → Actions → Variables**, créer `CINELIGIA_CERT_SHA256` à partir de la ligne `Signer #1 certificate SHA-256 digest` de `apksigner verify --print-certs ancien-mobile.apk`. Si l’ancien APK utilise le certificat du modèle Expo, cette variable suffit pour la signature. Pour un autre certificat, ajouter l’alias `CINELIGIA_KEY_ALIAS` comme variable et renseigner les secrets `CINELIGIA_KEYSTORE_BASE64` (keystore d’origine encodé en Base64), `CINELIGIA_KEYSTORE_PASSWORD` et `CINELIGIA_KEY_PASSWORD`. La publication exige la concordance des certificats.

Sur un dépôt public, un artefact Actions est accessible à tout compte GitHub connecté. Garder `CINELIGIA_ALLOW_PUBLIC_APK` vide pour une bêta privée. Renseigner `true` exclusivement si cette diffusion publique est souhaitée.
