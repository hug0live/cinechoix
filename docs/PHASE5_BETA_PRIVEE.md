# Phase 5 · Bêta privée Cineligia

Candidat Android construit depuis `4aec661` avec le catalogue de démonstration et le clip local Blender. Les APK s’installent sur invitation, directement depuis le PC. Contrechamp et le périmètre gratuit sont ceux de la phase 4. Majoly reste l’identité de publication personnelle. Les brouillons de confidentialité et de mentions restent à compléter avant une diffusion plus large. Pour une bêta catalogue réel, l’accord TMDB, le jeton de projet et un accès au relais autorisé restent nécessaires. [Feuille de route](../ROADMAP.md) · [Validation de phase 4](PHASE4_VALIDATION.md) · [Confidentialité](../website/confidentialite.html) · [Mentions](../website/conditions.html)

## APK et installation

| Appareil | Fichier dans `prototype/artifacts/beta-privee-4aec661/` | Identifiant |
|---|---|---|
| Philips sous Android 11 (API 30), ARM 32 bits | `cineligia-beta-tv-4aec661.apk` | `fr.cinechoix.prototype.tv` |
| Smartphone Android ARM | `cineligia-beta-mobile-4aec661.apk` | `fr.cinechoix.prototype` |

Les deux APK Release utilisent la signature de test, exigent Android 7.0 (API 24) au minimum et contiennent `armeabi-v7a` et `arm64-v8a`. Leurs signatures, sommes SHA-256 et identifiants ont été vérifiés localement, ainsi que le lanceur Leanback côté TV. Le modèle et l’ABI du smartphone restent à relever. Vérifier avant installation la somme SHA-256 et utiliser le numéro explicitement choisi. Pour la Philips, vérifier qu’elle est disponible et que l’association ADB en réseau est déjà active. Pour le téléphone, connecter en USB, activer le débogage si nécessaire et accepter l’empreinte du PC à l’écran. Conserver ADB actif et garder le Java installé. [ADB](https://developer.android.com/tools/adb) · [Référence Philips](validation-cinechoix-2.md)

Depuis `prototype/`, remplacer les deux numéros de série avant d’utiliser les lignes correspondantes.

```sh
rtk adb devices -l
rtk adb -s SERIAL_TV shell getprop ro.product.cpu.abilist
rtk adb -s SERIAL_PHONE shell getprop ro.product.cpu.abilist
rtk adb -s SERIAL_TV shell getprop ro.build.version.sdk
rtk adb -s SERIAL_PHONE shell getprop ro.build.version.sdk
rtk sh -c 'cd artifacts/beta-privee-4aec661 && rtk sha256sum --check SHA256SUMS'
rtk adb -s SERIAL_TV install -r artifacts/beta-privee-4aec661/cineligia-beta-tv-4aec661.apk
rtk adb -s SERIAL_PHONE install -r artifacts/beta-privee-4aec661/cineligia-beta-mobile-4aec661.apk
```

Ouvrir Cineligia depuis le lanceur. `install -r` conserve les données du prototype si la signature correspond. En cas de signature différente ou de version incompatible, arrêter l’installation et préserver les données du prototype. Utiliser son export v1, si accessible, avant toute décision de remplacement. Un appareil `offline`, `unauthorized` ou absent d’ADB reste en attente.

## Validation physique · 10 à 15 minutes par appareil

- [ ] Relever modèle, Android/API, ABI, build et réseau. Après un lancement à froid, vérifier le nom, les icônes, le sélecteur et le délai jusqu’à la première fiche utilisable.
- [ ] Sur la Philips, naviguer uniquement à la télécommande. Vérifier le focus et les raccourcis de la fiche, Lecture/Pause, Retour et le retour du focus après le clip. Sur le smartphone, vérifier le toucher, le défilement, le portrait et la lisibilité avec du texte agrandi.
- [ ] Enchaîner dix fiches. Vérifier que la file remonte à cinq fiches d’avance, que le clip Blender démarre, et que l’application revient à la fiche sans redémarrer. Relever le délai et tout blocage. Le protocole long et les seuils mémoire restent dans le rapport technique.
- [ ] Créer un profil de test, définir un PIN à quatre chiffres, redémarrer, essayer un mauvais PIN, puis le bon. Vérifier que Famille et le profil gardent leurs favoris séparés. Essayer un import v1 synthétique, l’annuler, puis le confirmer et contrôler le profil après redémarrage. Exporter et vérifier localement l’absence de PIN ou de jeton. Utiliser la fixture Java du dépôt et la saisie JSON si le sélecteur de fichiers manque sur la TV.
- [ ] Avec un relais réel autorisé uniquement, vérifier recherche FR/EN, affiche et crédits, offre du bon pays et bande-annonce. Consigner séparément l’ouverture du lien, l’arrivée sur le titre chez le fournisseur et la lecture. Vérifier le retour de l’application partenaire et le comportement en cas d’indisponibilité.

Noter « réussi », « échec » ou « non testé » pour chaque étape. Utiliser des profils de test et garder relevés, archives et captures hors Git. Les essais physiques et fournisseur du candidat sont à faire. [Protocole technique](validation-cinechoix-2.md) · [Fixture Java v1](../prototype/fixtures/java-backup-v1.json)

## TMDB et Cloudflare

Le [message en anglais](TMDB_REQUEST.md) est prêt à envoyer par le titulaire du projet. Il demande aussi comment traiter les titres et genres conservés dans les exports. Le titulaire enregistre ensuite Cineligia dans les réglages développeur TMDB et conserve l’**API Read Access Token** côté serveur. Saisir la valeur brute, sans préfixe `Bearer`. L’application reçoit seulement une origine HTTPS via `EXPO_PUBLIC_CATALOGUE_URL` lors de la compilation. [Authentification TMDB](https://developer.themoviedb.org/docs/authentication-application) · [Conditions API](https://www.themoviedb.org/api-terms-of-use)

**Préparation locale**, depuis `prototype/`. Le dry run vérifie le paquet sans connexion à un compte, sans jeton et sans téléversement.

```sh
rtk env WRANGLER_SEND_METRICS=false npx wrangler@4.169.1 deploy --dry-run --config relay/wrangler.toml --outdir /tmp/cineligia-worker-check
```

**Procédure distante, à conserver pour une instruction ultérieure.** Après l’accord de TMDB et une autorisation explicite de créer la ressource, sélectionner un compte Workers Free et vérifier le nom `cineligia-catalogue` ainsi que l’absence de route, domaine, déclencheur existant ou aperçu. Le fichier suivi fixe `workers_dev = false` et `preview_urls = false`. Créer un fichier JSON privé hors du dépôt avec des permissions `0600`, contenant uniquement la propriété `TMDB_TOKEN`. Saisir le jeton dans ce fichier avec un éditeur local pour le tenir hors de l’historique shell. La commande ci-dessous publierait la version sur le compte sans route Internet avec cette configuration. Elle est fournie pour la procédure et reste à exécuter après autorisation.

```sh
rtk env WRANGLER_SEND_METRICS=false npx wrangler@4.169.1 login
rtk env WRANGLER_SEND_METRICS=false npx wrangler@4.169.1 whoami
rtk env WRANGLER_SEND_METRICS=false npx wrangler@4.169.1 deploy --config relay/wrangler.toml --secrets-file /chemin/prive/jeton-worker.json
```

Pour rendre le catalogue accessible, il faudra une décision séparée sur la route HTTPS et le budget global. Une URL `workers.dev` ouverte reste utilisable par quiconque la trouve, même avec des APK distribués sur invitation. Après autorisation d’un accès, tester le catalogue avec la sonde `probe-integrations.ts tmdb` avant de reconstruire les deux APK avec cette origine. Depuis `prototype/`, utiliser `rtk env EXPO_PUBLIC_CATALOGUE_URL=https://origine-autorisee.example bash build-android-arm.sh tv`, puis la même commande avec `mobile`, en remplaçant l’origine par celle validée. En cas d’abus ou de demande TMDB, retirer la route ou désactiver l’accès, puis révoquer le jeton côté TMDB si nécessaire. [Secrets Wrangler](https://developers.cloudflare.com/workers/configuration/secrets/) · [Route workers.dev](https://developers.cloudflare.com/workers/configuration/routing/workers-dev/)

### Vérification ciblée du budget

- Un appel valide peut ouvrir une seule requête amont, avec délai de huit secondes, hôte TMDB fixe, méthodes et paramètres autorisés et refus des redirections. Les rejets, l’absence de secret et les erreurs de limitation arrêtent le traitement avant TMDB. Les tests locaux vérifient les refus par IP et budget partagé, le comportement en cas de panne de limitation et la transmission d’un `429`. Aucun appel externe ou test de charge.
- Les seuils actuels sont de 120 requêtes/minute par IP et 600/minute pour l’ensemble des IP dans chaque point de présence. Les compteurs sont approximatifs et locaux. Plusieurs régions peuvent cumuler leurs pointes et atteindre l’ordre de grandeur indicatif de TMDB, autour de 40 requêtes/s. Ces compteurs ne garantissent ni un plafond mondial TMDB ni une enveloppe journalière pour la bêta. Une route accessible à des clients anonymes doit attendre une décision explicite sur ce risque et, si un plafond ferme est exigé, un compteur partagé par jeton avant TMDB.
- Workers Free plafonne à 100 000 requêtes/jour par compte. Les requêtes reçues et refusées dans le Worker peuvent consommer ce quota. L’épuisement coupe la disponibilité sur le palier gratuit. Conserver le plan Free et contrôler les métriques agrégées du tableau de bord après activation éventuelle. La journalisation applicative reste désactivée. [Limites Workers](https://developers.cloudflare.com/workers/platform/limits/) · [Limitation par point de présence](https://developers.cloudflare.com/workers/runtime-apis/bindings/rate-limit/) · [Limites TMDB](https://developer.themoviedb.org/docs/rate-limiting)

## Drive réel

Préparer un compte Google de test autorisé dans le projet OAuth TV ayant accès aux archives Java. Le titulaire choisit une archive v1 de test de la version Java corrigée avec un favori et des critères identifiables. La sonde examine l’archive visible la plus récente. Utiliser un compte isolé où cette archive est bien la plus récente. Garder les identifiants OAuth dans un JSON hors dépôt, accessible uniquement au titulaire.

Depuis `prototype/`, sur un terminal privé, lancer `rtk node --experimental-strip-types probe-integrations.ts drive /chemin/prive/google-oauth.json`. Le titulaire saisit le code temporaire chez Google et consent à `drive.file`. Relever seulement si l’autorisation, la visibilité et le décodage v1 réussissent. Ensuite, télécharger cette même archive depuis le Drive du compte de test et l’importer dans un profil bêta isolé. Contrôler l’annulation, les critères et le favori après confirmation et relance, le PIN conservé et l’intégrité d’un second profil. Vérifier la révocation depuis le compte de test. Ce circuit valide une archive Drive réelle via le fichier et la sonde en lecture seule. La restauration OAuth intégrée reste hors du binaire. [OAuth TV](https://developers.google.com/identity/protocols/oauth2/limited-input-device) · [Portée Drive](https://developers.google.com/workspace/drive/api/guides/api-specific-auth) · [Retirer l’accès](https://myaccount.google.com/connections)

## iOS et tvOS · compilation locale sur Mac

Prévoir un Mac avec macOS compatible avec Xcode 26.x, les runtimes simulateur iOS et tvOS, Node 24, CocoaPods, Ruby et RTK. Transférer localement deux copies du dossier `prototype/` depuis la révision bêta, une par cible. Depuis chaque copie, exporter `EXPO_TV=0` pour iPhone/iPad ou `EXPO_TV=1` pour Apple TV, puis exécuter les mêmes étapes. Utiliser un UDID de simulateur de la plateforme correspondante.

```sh
rtk xcodebuild -version
rtk xcodebuild -showsdks
rtk npm ci
rtk npx expo prebuild --platform ios --clean --no-install --template expo-template-bare-minimum@56.0.38
rtk pod install --project-directory=ios
rtk xcrun simctl list devices available
rtk xcodebuild -workspace ios/CinChoixPrototype.xcworkspace -scheme CinChoixPrototype \
  -configuration Release -destination 'id=UDID_SIMULATEUR' \
  -derivedDataPath "$PWD/ios/build" CODE_SIGNING_ALLOWED=NO build
```

Si le runtime manque, installer la plateforme correspondante via Xcode avant de choisir l’UDID. Pour les tests sur simulateur, utiliser `rtk ruby apple-tests/install.rb` puis le schéma `PrototypeSmoke` avec `xcodebuild test`. Une installation sur appareil exige une signature et un provisionnement compatibles avec le compte disponible. Les identifiants de test restent `fr.cinechoix.prototype` et `fr.cinechoix.prototype.tv`. Apple TV garde son critère vidéo indépendant. Les compilations Apple et les essais sur matériel restent à exécuter. [Compatibilité Xcode](https://developer.apple.com/xcode/system-requirements) · [Procédure CI de référence](../.github/workflows/prototype-apple.yml)

## Intervention du titulaire

1. Envoyer le message TMDB et conserver leur réponse. Obtenir le jeton de lecture de Cineligia et confirmer le compte Workers Free si le projet est autorisé.
2. Rendre la Philips disponible, choisir le smartphone et autoriser le PC via ADB. Exécuter ou autoriser le parcours physique.
3. Choisir le compte et l’archive Drive de test, puis donner le consentement Google.
4. Mettre un Mac à disposition pour les builds et préciser les appareils Apple de test, le cas échéant.

Aucun frais engagé. Les autorisations de déploiement et de diffusion restent distinctes.
