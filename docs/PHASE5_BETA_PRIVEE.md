# Phase 5 · Bêta privée Cineligia

La bêta Android sur invitation utilise le catalogue TMDB réel via `https://api-cineligia.majoly.app`. Les APK s’installent directement depuis le PC. L’API est accessible sans compte et applique ses plafonds de requêtes. Contrechamp et le périmètre gratuit sont ceux de la phase 4. Majoly reste l’identité de publication personnelle. Le candidat précédent, construit depuis `4aec661`, reste disponible localement avec son catalogue de démonstration et le clip Blender. [Feuille de route](../ROADMAP.md) · [Validation de phase 4](PHASE4_VALIDATION.md) · [Confidentialité](../website/confidentialite.html) · [Mentions](../website/conditions.html)

## APK et installation

| Appareil | Fichier dans `prototype/artifacts/beta-privee-tmdb/` | Identifiant |
|---|---|---|
| Philips sous Android 11 (API 30), ARM 32 bits | `cineligia-beta-tv-tmdb.apk` | `fr.cinechoix.prototype.tv` |
| Smartphone Android ARM | `cineligia-beta-mobile-tmdb.apk` | `fr.cinechoix.prototype` |

Les deux APK Release utilisent la signature de test, exigent Android 7.0 (API 24) au minimum et contiennent `armeabi-v7a` et `arm64-v8a`. Leurs signatures, sommes SHA-256 et identifiants ont été vérifiés localement, ainsi que le lanceur Leanback côté TV. Le modèle et l’ABI du smartphone restent à relever. Vérifier avant installation la somme SHA-256 et utiliser le numéro explicitement choisi. Pour la Philips, vérifier qu’elle est disponible et que l’association ADB en réseau est déjà active. Pour le téléphone, connecter en USB, activer le débogage si nécessaire et accepter l’empreinte du PC à l’écran. Conserver ADB actif et garder le Java installé. [ADB](https://developer.android.com/tools/adb) · [Référence Philips](validation-cinechoix-2.md)

Depuis `prototype/`, remplacer les deux numéros de série avant d’utiliser les lignes correspondantes.

```sh
rtk adb devices -l
rtk adb -s SERIAL_TV shell getprop ro.product.cpu.abilist
rtk adb -s SERIAL_PHONE shell getprop ro.product.cpu.abilist
rtk adb -s SERIAL_TV shell getprop ro.build.version.sdk
rtk adb -s SERIAL_PHONE shell getprop ro.build.version.sdk
rtk sh -c 'cd artifacts/beta-privee-tmdb && rtk sha256sum --check SHA256SUMS'
rtk adb -s SERIAL_TV install -r artifacts/beta-privee-tmdb/cineligia-beta-tv-tmdb.apk
rtk adb -s SERIAL_PHONE install -r artifacts/beta-privee-tmdb/cineligia-beta-mobile-tmdb.apk
```

Ouvrir Cineligia depuis le lanceur. `install -r` conserve les données du prototype si la signature correspond. En cas de signature différente ou de version incompatible, arrêter l’installation et préserver les données du prototype. Utiliser son export v1, si accessible, avant toute décision de remplacement. Un appareil `offline`, `unauthorized` ou absent d’ADB reste en attente.

### Candidat parité Android TV

Le nouvel APK TV est `prototype/artifacts/beta-privee-tv-parite/cineligia-beta-tv-parite.apk`. Vérifier le `SHA256SUMS` dans ce dossier et utiliser la même procédure ADB. Le certificat reste celui du candidat précédent. Le bouton Bande-annonce s’atteint à droite de Regarder au D-pad. Depuis Bande-annonce, Droite ouvre Pas intéressé et Gauche revient à Regarder lorsqu’il est disponible. Lecture/Pause ouvre toujours la bande-annonce depuis la fiche.

Sur émulateur Android TV 1920 × 1080, la fiche du *Retour du roi* a été comparée à la [capture Java du même film](captures/fiche-android-tv.webp). Le lecteur YouTube intégré a signalé le démarrage effectif et Retour a rendu la même fiche avec le focus sur Bande-annonce. Les raccourcis Gauche et Lecture/Pause et dix changements de fiche sans redémarrage ont aussi été vérifiés. La comparaison matérielle et la fluidité sur la Philips restent à valider.

### Candidat finition Android TV

Installer `prototype/artifacts/beta-privee-tv-finition/cineligia-beta-tv-finition.apk` après vérification du `SHA256SUMS` de ce dossier. Cet APK TV a le même identifiant et la même signature. Les captures avant/après du sélecteur, de la fiche, du lecteur et des plateformes se trouvent dans `captures/` à côté de l’APK. Elles ont été prises sur le même émulateur Android TV en 1920 × 1080, avec *Le Retour du roi* pour la fiche et la vidéo.

Le choix des plateformes se trouve dans **Réglages → Plateformes** et s’enregistre pour le profil actif. Sur l’émulateur, Disney+ a été choisi et enregistré au D-pad. Après relance de Cineligia, le choix était conservé et seul le badge Disney+ figurait sur la fiche du *Retour du roi*. La séance a été vérifiée en lecture réelle, avec pause au D-pad, reprise à la touche Lecture/Pause et retour au focus de la fiche. Les essais sur la Philips restent le critère de validation de la phase.

### Candidat salon Android TV

Installer `prototype/artifacts/beta-privee-tv-salon/cineligia-beta-tv-salon.apk` après vérification du `SHA256SUMS` du dossier. L’identifiant TV et le certificat de la bêta sont conservés.

Dans **Réglages**, Haut et Bas parcourent les rubriques. Droite entre dans la colonne de contenu et Gauche revient à la rubrique active. **Actions du film**, sous les rubriques, donne accès à la recherche, aux favoris, à l’annulation du dernier classement et à la lecture du synopsis. La touche Menu ouvre aussi ces actions depuis la fiche. Dans le lecteur de synopsis, Haut et Bas défilent. Une nouvelle fiche repart du début.

Les captures locales proviennent de l’émulateur Android TV. Les six rubriques, l’aller-retour entre les colonnes, la sélection d’une plateforme et l’accès aux actions ont été vérifiés au D-pad. Le défilement du synopsis de *Matrix* a été testé à 1280 × 720 pour provoquer un débordement, puis l’émulateur a été rétabli en 1080p. La recherche du *Retour du roi*, sa bande-annonce intégrée et le retour à la fiche ont aussi été vérifiés. La phase reste ouverte jusqu’aux essais sur la Philips.

### Candidat commandes de bande-annonce Android TV

Le fichier `prototype/artifacts/beta-privee-tv-commandes/cineligia-beta-tv-commandes.apk` contient `armeabi-v7a` et `arm64-v8a`. L’identifiant TV et le certificat du candidat précédent sont conservés. Vérifier le `SHA256SUMS` du même dossier avant installation. La capture locale `commandes-cineligia.png` montre la barre pendant la bande-annonce du *Retour du roi*.

Sur l’émulateur Android TV API 36 en 1920 × 1080, la compilation x86_64 a servi à vérifier les touches Lecture, Pause et Lecture/Pause, la pause au D-pad et le retour du focus de YouTube vers la barre avec Bas. Depuis la barre, Regarder ouvre les offres, Réglages ouvre les rubriques et les deux actions de classement ouvrent leur confirmation. Fermer ces écrans ou choisir Retour dans la barre rend la même fiche avec le focus sur Bande-annonce. En découverte, Indécis ferme le lecteur et passe au film suivant. L’essai sur la Philips reste à faire.

## Validation physique · 10 à 15 minutes par appareil

- [ ] Relever modèle, Android/API, ABI, build et réseau. Après un lancement à froid, vérifier le nom, les icônes, le sélecteur et le délai jusqu’à la première fiche utilisable.
- [ ] Sur la Philips, naviguer uniquement à la télécommande. Vérifier le focus et les raccourcis de la fiche, Lecture/Pause, Retour et le retour du focus après le clip. Sur le smartphone, vérifier le toucher, le défilement, le portrait et la lisibilité avec du texte agrandi.
- [ ] Enchaîner dix fiches. Vérifier que la file remonte à cinq fiches d’avance et que l’application revient à la fiche sans redémarrer après une bande-annonce disponible. Relever le délai et tout blocage. Le protocole long et les seuils mémoire restent dans le rapport technique.
- [ ] Créer un profil de test, définir un PIN à quatre chiffres, redémarrer, essayer un mauvais PIN, puis le bon. Vérifier que Famille et le profil gardent leurs favoris séparés. Essayer un import v1 synthétique, l’annuler, puis le confirmer et contrôler le profil après redémarrage. Exporter et vérifier localement l’absence de PIN ou de jeton. Utiliser la fixture Java du dépôt et la saisie JSON si le sélecteur de fichiers manque sur la TV.
- [ ] Avec un relais réel autorisé uniquement, vérifier recherche FR/EN, affiche et crédits, offre du bon pays et bande-annonce. Consigner séparément l’ouverture du lien, l’arrivée sur le titre chez le fournisseur et la lecture. Vérifier le retour de l’application partenaire et le comportement en cas d’indisponibilité.

Noter « réussi », « échec » ou « non testé » pour chaque étape. Utiliser des profils de test et garder relevés, archives et captures hors Git. Les essais physiques et fournisseur du candidat sont à faire. [Protocole technique](validation-cinechoix-2.md) · [Fixture Java v1](../prototype/fixtures/java-backup-v1.json)

## Catalogue TMDB et relais Cloudflare

Origine de la bêta `https://api-cineligia.majoly.app`. Le [message à TMDB](TMDB_REQUEST.md) demande confirmation du relais public et de la conservation des champs de catalogue dans les choix locaux et exports. L’accès développeur gratuit est non commercial et soumis à attribution. Les conditions API limitent le cache du contenu TMDB à six mois. Le relais ne conserve ni réponse TMDB, ni recherche, ni IP. Il utilise `cache: no-store` en amont et `Cache-Control: no-store` en aval. Les images restent chargées sur le CDN TMDB avec le cache mémoire client. Majoly a retenu la licence développeur pour la bêta non commerciale sur invitation. Aucune confirmation spécifique de TMDB sur la façade publique ou les champs TMDB conservés dans les exports v1 n’a été reçue. [Conditions TMDB](https://www.themoviedb.org/api-terms-of-use) · [FAQ TMDB](https://developer.themoviedb.org/docs/faq)

### Protection et coût

Le Worker conserve sa liste de routes de lecture et ses plafonds approximatifs de 120/minute par IP et 600/minute par point de présence. Les appels admis franchissent ensuite un budget mondial par jeton, via un objet SQLite unique qui réserve les deux compteurs dans une écriture atomique. Maximum **8 appels amont par seconde UTC et 5 000 par jour UTC**. Deux secondes adjacentes peuvent laisser passer jusqu’à 16 appels rapprochés. Une panne ou un quota Cloudflare épuisé peut rendre le catalogue indisponible. Si l’exécution atteint le Worker, une panne du limiteur renvoie 503 sans appeler TMDB. Les erreurs ou délais en amont consomment la réservation, et un 429 amont reste un 429.

L’objet ne stocke qu’une ligne de compteurs. L’application effectue un RPC au plus par appel Worker valide et le compteur écrit une ligne au plus par réservation. Workers Free et Durable Objects Free limitent chacun leur nombre de requêtes à 100 000/jour par compte et le SQLite Free permet 100 000 lignes écrites/jour. Le trafic abusif, y compris rejeté, peut épuiser un quota Cloudflare. Conserver le compte sur Free et vérifier l’usage agrégé des limites avant activation. [Workers Free](https://developers.cloudflare.com/workers/platform/limits/) · [Durable Objects Free](https://developers.cloudflare.com/durable-objects/platform/pricing/) · [Limites TMDB](https://developer.themoviedb.org/docs/rate-limiting)

Les tests ciblés couvrent la seconde UTC, minuit UTC et le refus avant appel amont. Dans le runtime Wrangler local, un lot de 24 demandes au seul limiteur a produit 8 réservations et 16 refus. Le dry run reconnaît les trois limites et la migration SQLite.

### Essai local et secret serveur

Sur le PC, renseigner la valeur brute de l’API Read Access Token après `TMDB_TOKEN=` dans `prototype/relay/.dev.vars`. Ce fichier est en mode `0600` et ignoré par Git. Garder le jeton hors du terminal, de la conversation et du client Expo. Depuis `prototype/`, lancer le Worker local :

```sh
rtk env WRANGLER_SEND_METRICS=false npx --yes wrangler@4.169.1 dev --local --ip 127.0.0.1 --port 8794 --config relay/wrangler.toml
```

Sur localhost, vérifier découverte FR, recherche d’un titre connu, détails du film trouvé et disponibilités par pays. Vérifier que les réponses API indiquent `Cache-Control: no-store`. Arrêter le serveur après l’essai. En mode `--local`, Wrangler ne publie pas la route définie dans la configuration.

Essai privé du 29 novembre 2026 avec Wrangler 4.169.1 et le catalogue TMDB réel. La découverte FR a renvoyé 20 résultats. Les recherches FR et EN, les crédits, les références de bandes-annonces, le lien d’offres FR et l’affiche sur le CDN ont été vérifiés pour un film de référence. Toutes les réponses du relais portaient `Cache-Control: no-store`. Le relais utilise le mode de redirection `manual` de Workers et rejette les réponses 3xx. L’essai couvre les métadonnées de bande-annonce et le lien d’offres. La lecture et l’arrivée sur le titre chez un fournisseur restent à vérifier. [Redirections Workers](https://developers.cloudflare.com/workers/runtime-apis/request/#properties)

Depuis `prototype/`, la commande ci-dessous déploie le Worker et son seul domaine personnalisé sur le compte Free authentifié. Wrangler lit le jeton depuis le fichier privé et Cloudflare le stocke comme secret `secret_text`. Pour une rotation ultérieure, `wrangler secret put TMDB_TOKEN --config relay/wrangler.toml` demande la valeur de manière interactive et déploie la nouvelle version. [Secrets Wrangler](https://developers.cloudflare.com/workers/configuration/secrets/)

```sh
rtk env WRANGLER_SEND_METRICS=false npx --yes wrangler@4.169.1 deploy --config relay/wrangler.toml --secrets-file relay/.dev.vars
```

Le déploiement de la bêta utilise uniquement `api-cineligia.majoly.app`. Les URL `workers.dev` et les aperçus restent désactivés. Cloudflare a créé un enregistrement pour ce domaine. La comparaison avant et après a confirmé les domaines des deux vitrines, les enregistrements DNS préexistants, les serveurs de noms et le DS DNSSEC. En cas d’abus grave, retirer uniquement le domaine personnalisé du relais dans Cloudflare et sa déclaration `[[routes]]` avant le prochain déploiement. [Domaines personnalisés Cloudflare](https://developers.cloudflare.com/workers/configuration/routing/custom-domains/)

Déploiement du 29 novembre 2026 sur le forfait Cloudflare Free, version Worker `21ebf6b9-2af9-4759-8e76-68b48bf77c60`. Les quatre routes autorisées ont répondu avec le vrai catalogue en HTTPS et `Cache-Control: no-store`. Les entrées invalides ont été refusées avec 400, 404 et 405. Sur 18 appels simultanés, 8 ont répondu 200 et 10 ont répondu 429. Le plafond quotidien de 5 000 a été vérifié avec SQLite en test, sans épuiser le quota de production. Le jeton a été recherché dans les réponses contrôlées et le flux de journaux Wrangler échantillonné, sans occurrence.

Compiler les deux APK depuis `prototype/`. La variable publique contient uniquement l’origine HTTPS. Le script isole le cache Metro à chaque compilation pour inclure l’origine choisie, y compris après un build de démonstration.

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

1. Rendre la Philips disponible, choisir le smartphone et autoriser le PC via ADB. Exécuter ou autoriser le parcours physique.
2. Choisir le compte et l’archive Drive de test, puis donner le consentement Google.
3. Mettre un Mac à disposition pour les builds et préciser les appareils Apple de test, le cas échéant.

Aucun frais engagé. Les autorisations de déploiement et de diffusion restent distinctes.
