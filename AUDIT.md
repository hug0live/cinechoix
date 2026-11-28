# Audit de CinéChoix pour Cineligia

Audit du 28 novembre 2026. Le dépôt public `hug0live/cinechoix` a pour branche par défaut `main`, à `6c8d9e4`. La référence multiplateforme est `prototype/react-native` à `c0163c0`. La branche `rebrand/cineligia` part de cette référence. Le périmètre couvre les sources, tests, dépendances, ressources, workflows, documentation et site suivis. Les comptes privés, contrats non fournis, consoles développeur et appareils de production restent hors du périmètre vérifié.

## Code et données

| Zone | Implémentation et état |
|---|---|
| Application Java | `app/` · version 1.5.93 (99), Java 17, AGP 8.5.2, Gradle 8.9, Android 26–34. Adaptations TV et mobile, lanceurs Leanback et standard. `MainActivity` orchestre interfaces, réseau, profil et file. Media3, OkHttp, Guava, NewPipeExtractor, nanojson, ZXing et desugaring. |
| Métier Java | `Catalogue`, `Suggestions`, `Movie` et `Platform` combinent TMDB, filtres, historique, note, affinités, plateformes, partages entre profils et file de cinq fiches. Recherche et grilles, avis, favoris, Indécis, annulation, profils Famille/personnels, PIN masqué et raccourcis TV. Les 45 critères existants décrivent le détail. |
| Services et données Java | TMDB/images, disponibilités TMDB issues de JustWatch, GraphQL JustWatch non documenté, HTML France.tv et Canal+ pour Insomnia/Ciné+OCS, YouTube via extraction historique et liens vers applications. Historique et préférences restent locaux. `Backup`, `GoogleDrive` et `GoogleSession` gèrent fichier JSON et Drive OAuth facultatif, dont la sauvegarde du jeton TMDB lorsque Drive est configuré. |
| Prototype RN | `prototype/` · Expo 56.0.24, React 19.2.3, RN TV 0.85.3-3, TypeScript 5.9, Expo Video/Image/Intent Launcher, WebView 13.16.1, plugins Expo pour TV, télécommande et visibilité des applications. TV et portrait partagent une fiche. Le modèle TypeScript traite une partie du JSON et TMDB en mémoire. Les préférences, profils, recherche, favoris, historique complet, pagination de production, grille et internationalisation restent à porter. |
| Vidéo et contrôle RN | MP4 local avec Expo Video. YouTube officiel instrumenté sur Android, iframe directe sur iOS, WebView désactivée pour tvOS. Les raccourcis média Android TV passent par un adaptateur Kotlin. Le bouton Regarder RN ouvre Netflix et ne déduit pas encore le fournisseur du film. |
| Site et distribution | Trois pages statiques françaises et une feuille CSS dans `website/`. Le README documente Java. Aucun déploiement des domaines cibles, fiche de store ni pipeline de publication vérifié. Le seul workflow suivi construit et teste les simulateurs Apple sur macOS sur la branche prototype, sans signature de distribution. Les scripts Android construisent sur Linux. Le sous-projet KMP teste une règle de classement, sans interface. |

Sources internes. [Utilisation et intégrations Java](README.md) · [Manifest](app/src/main/AndroidManifest.xml) · [Gradle](app/build.gradle) · [Modèle TS](prototype/model.ts) · [Interface RN](prototype/App.tsx) · [Workflow Apple](.github/workflows/prototype-apple.yml) · [Inventaire détaillé de migration](docs/migration-cinechoix-2.md).

## Travaux après `015873b`

| Commit | Évolution |
|---|---|
| `880d6dd` | Stabilisation du lancement XCTest, mesures YouTube Android et scénario prolongé, trois corrections transitives npm. |
| `4be2479` | Plan de portage, protocole, rapport npm et consignes agents. |
| `f0def29` | Lecteur officiel direct sur iOS et automatisation des mesures Android. |
| `432c9f9` | Mesure PSS et compteur WebView après fermeture. Consolidation des tests Apple. |
| `c0163c0` | Résultats physiques de la Philips. |

`app/`, `website/` et le README Java étaient identiques à `main` au point de départ. Le [rapport PHASE2](prototype/PHASE2.md) garde les résultats historiques. Le [rapport physique](docs/validation-cinechoix-2.md) fait foi pour les résultats plus récents, notamment les alertes npm, les APK et Prime Video.

## État des validations

- **Revérifié pendant cet audit** · 101 tests Java et six tests TypeScript réussis, vérification TypeScript et audit npm production à zéro signalement. Les tests Java couvrent notamment sauvegarde, recommandations, fournisseurs, replays et lecture. Les essais instrumentés et matériels ci-dessous proviennent des rapports antérieurs.
- **Preuve sur appareil** · Philips Android 11 ARM 32 bits, 50 transitions en 30 min et dix lectures intégrées officielles. Premier événement de lecture 6,263 s, médiane 3,269 s après le premier essai. PSS 76 027 Kio avant lecture, 128 684 Kio après la dixième fermeture. Netflix ouvert depuis la fiche RN. Prime lance le paquet, sans preuve de la fiche du titre.
- **Preuve en simulation** · APK Android ARM 32/64 construits, parcours téléphone sur émulateur. iPhone/tvOS compilés et testés avec MP4 local, focus tvOS et navigation. L’ouverture du lecteur iPhone affiche une demande YouTube de connexion. Aucune lecture réelle de ce chemin Apple n’a été observée. [CI Apple](https://github.com/hug0live/cinechoix/actions/runs/46131320764)
- **Partiel** · TMDB avec un vrai jeton de test et fichier Java v1 d’exercice importé par RN. L’import RN compte des unités de texte pour sa limite et ne réplique pas encore la validation Java de taille en octets, profondeur et champs d’annulation. Drive a fourni un code d’appareil sans restauration de bout en bout. iPad est déclaré dans Expo. Android mobile/tablette, iPhone/iPad et Apple TV physiques restent à valider hors Philips.

## Rejouer les contrôles locaux

```bash
rtk ./gradlew :app:testDebugUnitTest --offline
cd prototype
rtk npm run check
rtk npm test
rtk npm audit --omit=dev
```

Pour Java, utiliser JDK 17 et le SDK Android installé avec les dépendances Gradle en cache. Pour le prototype, utiliser Node 24 et `rtk npm ci` au préalable. Les essais physiques, le déploiement web, les comptes et les droits de distribution n’ont pas été rejoués ou vérifiés par ces commandes.

## Risques et décisions

| Priorité | Constat | Décision |
|---|---|---|
| Publication | Le Java extrait des flux YouTube et s’appuie sur des sources de disponibilité ou de replay dont l’autorisation publique n’est pas établie. | Préserver Java comme référence historique. Porter la valeur utilisateur avec lecteur officiel, données autorisées, crédits et replis explicites. Vérifier les licences avant distribution. |
| Publication | `website/confidentialite.html` dit qu’une sauvegarde ne contient aucune clé catalogue. `Backup.encodeDrive` peut inclure `tmdbToken`, et Java déclenche une sauvegarde après enregistrement du jeton si connecté. | Réécrire les mentions selon le candidat effectivement publié. Qualifier à part le vieil export local et les archives Drive. |
| Publication | TMDB dépend aujourd’hui d’un jeton individuel. Java peut inclure un secret de client OAuth dans un build configuré. | Définir un accès catalogue autorisé sans saisie technique pour le public. Privilégier un export/import local transactionnel avant de réactiver Drive. Examiner les binaires et secrets avant distribution. |
| Produit | Les résultats RN ne prouvent pas encore la parité Java, ni la lecture autorisée d’un catalogue de bandes-annonces sur les appareils Apple. | Conserver React Native TV. Valider iPhone et iPad physiques pour leur publication. Garder tvOS dans la matrice de build avec décision de sortie indépendante. Profiler la mémoire du lecteur. |
| Exploitation | La branche de rebranding n’est pas dans le filtre actuel de déclenchement du workflow Apple. | Ajouter sa validation au moment des changements de code ou de build. Les documents de phase 1 n’affectent pas les exécutables. |

[Droits et obligations](THIRD_PARTY_LICENSES.md) · [Architecture et données](ARCHITECTURE.md) · [Séquence de rebranding](BRAND_GUIDELINES.md) · [Protocole et critères](RELEASE_CHECKLIST.md).
