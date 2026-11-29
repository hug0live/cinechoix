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

## Catalogue TMDB et relais Cloudflare

Origine prévue `https://api-cineligia.majoly.app`. Le [message à TMDB](TMDB_REQUEST.md) demande confirmation du relais public et de la conservation des champs de catalogue dans les choix locaux et exports. L’accès développeur gratuit est non commercial et soumis à attribution. Les conditions API limitent le cache du contenu TMDB à six mois. Le relais ne conserve ni réponse TMDB, ni recherche, ni IP. Il utilise `cache: no-store` en amont et `Cache-Control: no-store` en aval. Les images restent chargées sur le CDN TMDB avec le cache mémoire client. Majoly a retenu la licence développeur pour l’essai non commercial privé. Aucune confirmation spécifique de TMDB sur la façade publique ou les champs TMDB conservés dans les exports v1 n’a été reçue. [Conditions TMDB](https://www.themoviedb.org/api-terms-of-use) · [FAQ TMDB](https://developer.themoviedb.org/docs/faq)

### Protection et coût

Le Worker conserve sa liste de routes de lecture et ses plafonds approximatifs de 120/minute par IP et 600/minute par point de présence. Les appels admis franchissent ensuite un budget mondial par jeton, via un objet SQLite unique qui réserve les deux compteurs dans une écriture atomique. Maximum **8 appels amont par seconde UTC et 5 000 par jour UTC**. Deux secondes adjacentes peuvent laisser passer jusqu’à 16 appels rapprochés. Une panne ou un quota Cloudflare épuisé peut rendre le catalogue indisponible. Si l’exécution atteint le Worker, une panne du limiteur renvoie 503 sans appeler TMDB. Les erreurs ou délais en amont consomment la réservation, et un 429 amont reste un 429.

L’objet ne stocke qu’une ligne de compteurs. L’application effectue un RPC au plus par appel Worker valide et le compteur écrit une ligne au plus par réservation. Workers Free et Durable Objects Free limitent chacun leur nombre de requêtes à 100 000/jour par compte et le SQLite Free permet 100 000 lignes écrites/jour. Le trafic abusif, y compris rejeté, peut épuiser un quota Cloudflare. Conserver le compte sur Free et vérifier l’usage agrégé des limites avant activation. [Workers Free](https://developers.cloudflare.com/workers/platform/limits/) · [Durable Objects Free](https://developers.cloudflare.com/durable-objects/platform/pricing/) · [Limites TMDB](https://developer.themoviedb.org/docs/rate-limiting)

Les tests ciblés couvrent la seconde UTC, minuit UTC et le refus avant appel amont. Dans le runtime Wrangler local, un lot de 24 demandes au seul limiteur a produit 8 réservations et 16 refus. Le dry run reconnaît les trois limites et la migration SQLite.

### Essai local et secret serveur

Sur le PC, renseigner la valeur brute de l’API Read Access Token après `TMDB_TOKEN=` dans `prototype/relay/.dev.vars`. Ce fichier est en mode `0600` et ignoré par Git. Garder le jeton hors du terminal, de la conversation et du client Expo. Depuis `prototype/`, lancer le Worker local :

```sh
rtk env WRANGLER_SEND_METRICS=false npx --yes wrangler@4.169.1 dev --local --ip 127.0.0.1 --port 8794 --config relay/wrangler.toml
```

Sur localhost, vérifier découverte FR, recherche d’un titre connu, détails du film trouvé et disponibilités par pays. Vérifier que les réponses API indiquent `Cache-Control: no-store`. Arrêter le serveur après l’essai. La configuration contient `workers_dev = false`, `preview_urls = false` et aucune route.

Pour créer la version distante **sans route publique** et enregistrer son secret Cloudflare lors du premier déploiement fermé, utiliser la commande ci-dessous depuis `prototype/` sur le compte Free authentifié. Vérifier d’abord que le Worker est nouveau ou qu’il n’a aucune route ou déclencheur. Le jeton est lu depuis le fichier et stocké comme secret Cloudflare. Pour une rotation ultérieure, `wrangler secret put TMDB_TOKEN --config relay/wrangler.toml` demande la valeur de manière interactive et déploie la nouvelle version. Supprimer la copie locale une fois les essais terminés et la saisie distante vérifiée. [Secrets Wrangler](https://developers.cloudflare.com/workers/configuration/secrets/)

```sh
rtk env WRANGLER_SEND_METRICS=false npx --yes wrangler@4.169.1 deploy --config relay/wrangler.toml --secrets-file relay/.dev.vars
```

Après un essai réel réussi, revue des conditions TMDB pour l’usage public et accord explicite d’ouverture, ajouter un seul domaine personnalisé au Worker `cineligia-catalogue` via **Settings → Domains & Routes → Add → Custom Domain**, pour `api-cineligia.majoly.app`. Vérifier le certificat et la réponse du relais sur cette origine. Préserver les deux Workers des vitrines, les MX/TXT de messagerie, les serveurs de noms et le DS DNSSEC. Conserver la déclaration `[[routes]]` correspondante dans la configuration lors de la future activation pour rendre les déploiements suivants reproductibles. Une route ouverte permet des requêtes anonymes et les limites continuent de s’appliquer. En cas d’abus grave, retirer uniquement cette route. [Domaines personnalisés Cloudflare](https://developers.cloudflare.com/workers/configuration/routing/custom-domains/)

Une fois le relais opérationnel, compiler les deux APK depuis `prototype/`. La variable publique contient uniquement l’origine HTTPS.

```sh
rtk env EXPO_PUBLIC_CATALOGUE_URL=https://api-cineligia.majoly.app bash build-android-arm.sh tv
rtk env EXPO_PUBLIC_CATALOGUE_URL=https://api-cineligia.majoly.app bash build-android-arm.sh mobile
```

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

1. Renseigner le jeton sans le partager. Après l’essai privé, valider séparément l’ouverture du domaine au regard des conditions TMDB.
2. Rendre la Philips disponible, choisir le smartphone et autoriser le PC via ADB. Exécuter ou autoriser le parcours physique.
3. Choisir le compte et l’archive Drive de test, puis donner le consentement Google.
4. Mettre un Mac à disposition pour les builds et préciser les appareils Apple de test, le cas échéant.

Aucun frais engagé. Les autorisations de déploiement et de diffusion restent distinctes.
