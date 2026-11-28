# Cineligia · Phase 2

**Décision ultérieure.** La direction C · Contrechamp a été retenue et intégrée. Voir la [charte actuelle](../BRAND_GUIDELINES.md) et la [validation sur émulateurs](VALIDATION_CONTRECHAMP.md). Ce document retrace la proposition soumise à validation.

Travail issu de `5f39f7d` sur `rebrand/cineligia`. L’application et le prototype utilisent leur identité existante pendant la sélection graphique. La correction des sauvegardes est indépendante du choix de marque.

## Choisir l’identité

| Planche | Proposition |
|---|---|
| [A · Seuil](identite/seuil.png) | Un signe de passage et une composition éditoriale. Bordeaux et papier, avec un titre à empattements qui donne la priorité au film. |
| [B · Cadence](identite/cadence.png) | Un signe rythmé en trois formes. Crème, encre et lime assourdie, avec une typographie dense pour les libellés et titres TV. |
| [C · Contrechamp](identite/contrechamp.png) | Deux formes tournées l’une vers l’autre et une palette minérale. Typographie humaniste et image au premier plan. |

La [galerie FR/EN](identite/index.html) présente sur chaque planche le logotype, l’icône claire et sombre, la palette, les polices et la même fiche fictive sur téléphone et téléviseur. Les planches montrent des compositions statiques. Les captures d’émulateur figurent plus bas. Avant de produire les icônes, vérifier le signe en petit, en monochrome, sous masque adaptatif et sur une bannière TV. Tester longs titres, agrandissement du texte, contraste, accessibilité et focus sur affiche claire.

## Surfaces à remplacer après accord

| Surface | Emplacement et contrôle |
|---|---|
| Lanceurs, icônes et démarrage | Dans `prototype/app.config.js`, configurer le nom visible, les images de lancement et les icônes Expo. Contrôler les manifestes générés, le lanceur Android TV et les cibles Xcode. Dans Java, recenser séparément le label du manifeste et les ressources `drawable*` des versions historiques. |
| Fiche, réglages, import, À propos | Dans `prototype/App.tsx`, localiser l’en-tête, les chaînes visibles et les crédits. Ajouter une attribution courte à Majoly et expliquer l’origine des anciens fichiers de sauvegarde. Une fiche de film reste au centre, avec bande-annonce, choix du film suivant, conservation et lien vers une offre. Conserver le focus et les raccourcis TV. |
| Documentation et site | Revoir le README public, la documentation d’installation, les titres, métadonnées, liens, conditions et notice de `website/`. Conserver les titres des rapports et les anciens noms nécessaires à la compréhension des archives. L’URL GitHub existante reste la référence du dépôt. |
| Présentation des stores | Préparer les textes FR/EN, les visuels pour chaque format, les attributions et le support. Brouillon FR **Cineligia · Moins de recherche, plus de cinéma.** « Découvrez un film à la fois, regardez sa bande-annonce et choisissez quoi voir. » Brouillon EN **Cineligia · Less searching. More watching.** “Discover one movie at a time, watch its trailer, and decide what to watch.” Majoly est l’identité du studio indépendant. La fiche publique dépend des droits des contenus, de l’éditeur légal et du contact de support. |

Voir la [charte de marque](../BRAND_GUIDELINES.md) pour la typographie, les crédits, les domaines cibles et les contrôles de nom.

## Identifiants et données

| À conserver | Migration éventuelle et preuve requise |
|---|---|
| Java `fr.cinechoix`, debug `fr.cinechoix.debug`, namespace et signature | Préserver la coexistence avec les builds Expo. Vérifier certificat et accès aux données d’une version installée avant de décider de sa succession. |
| Android package et iOS bundle IDs Expo `fr.cinechoix.prototype` et `fr.cinechoix.prototype.tv`, slug `cinechoix-tv-prototype` | `app.majoly.cineligia` est un candidat. Avant adoption, prouver compilation, signature, installation et reprise de données sans collision. Contrôler consoles, profil Apple, schémas natifs, lecteur et liens associés aux bundles. |
| Marqueur JSON v1 `fr.cinechoix`, noms de fichiers existants, stores Java `profiles`, `cinechoix` et `google_drive` par profil | Garder la lecture v1 même avec un nouveau nom visible. Pour tout nouvel identifiant d’application, démontrer export/import entre les deux bacs de données. |
| Projet et clients OAuth, propriété des fichiers et clés Drive `cinechoixBackup`, `cinechoixProfile`, `cinechoixFolder` | Tester listing, accès et restauration avec l’ancien et le nouveau client en cas d’évolution. Vérifier notamment les restrictions du scope Drive par fichier et le renouvellement de session, sans changer la configuration actuelle. |

## Vérifications de cette phase

| Vérification | Résultat |
|---|---|
| Java local `:app:testDebugUnitTest`, builds Debug, Release non signé et APK d’instrumentation | **Réussi** · 102 tests unitaires. |
| Java sur émulateur TV | **Réussi** · trois tests ciblés pour isoler les profils, conserver le jeton local, nécessiter une confirmation et produire des archives sans jeton. Le transport Drive est simulé. |
| TypeScript `npm run check`, `npm test`, `npm audit --omit=dev` | **Réussi** · 6 tests et 0 alerte npm de production au moment de l’essai. Aucun changement de dépendances. |
| Release Expo Android TV x86_64 | **Réussi** sur émulateur · focus initial sur Regarder, raccourcis directionnels et Lecture/Pause, premier rendu vidéo, passage à la fiche suivante et retour à cinq fiches préparées. Contenu de test sous licence CC BY 3.0. [Fiche TV](captures/rebrand-phase2/tv-fiche.png) · [Vidéo TV](captures/rebrand-phase2/tv-video.png) |
| Release Expo Android smartphone x86_64 | **Réussi en vérification séparée, automatisation partielle** · après deux dépassements de délai de la sonde d’interface, le premier rendu vidéo, le retour à la fiche, le passage au film suivant et les cinq fiches d’avance ont été constatés. [Fiche mobile](captures/rebrand-phase2/mobile-fiche.png) · [Vidéo mobile](captures/rebrand-phase2/mobile-video.png) |
| Parcours FR/EN | **Partiel** · variantes FR et EN de la galerie vérifiées dans Chrome. La localisation complète de l’application fait partie de l’intégration. |
| Contrôle des APK et des dépendances | **Réussi dans le périmètre vérifié** · deux champs OAuth pointés par la configuration Java Release sont vides. La recherche d’une valeur locale de référence ne l’a trouvée dans aucun des trois APK Release de test. Les manifestes et les dépendances sont inchangés. Le contrôle a porté sur les SDK de paiement, de publicité et de télémétrie supplémentaire. [Rapport TMDB](SECURITY_TMDB.md) |
| iPhone, iPad, tvOS, tablettes, appareil Android physique et vraie restauration Google Drive | **Non exécuté dans cette phase**. Voir les preuves précédentes et leur périmètre dans [PHASE2.md](../prototype/PHASE2.md). |

Mesure exploratoire sur le même émulateur TV, version Java de départ puis Java corrigé, trois démarrages forcés et PSS relevé quatre secondes après le lancement. Médianes `am start -W` de **414 → 406 ms** et PSS de **75,0 → 77,2 Mio**. Le premier lancement de référence atteint 1 460 ms. Cet échantillon informe le prochain test de performance. Il est trop petit pour conclure sur les régressions, les fuites, la fluidité sur Philips ou la latence YouTube.

## Passage au MVP et à la publication

1. Valider l’une des trois directions et l’intégrer avec des captures FR/EN sur les cibles prioritaires.
2. Porter la persistance et le parcours de découverte d’une fiche à la fois. Garder le compte et Drive facultatifs et valider la reprise depuis Java. [Phase 3](../ROADMAP.md#plan-de-phase-3)
3. Mettre au point un accès catalogue autorisé sans jeton privilégié livré dans l’application. Valider la lecture officielle sur les appareils cibles. Le lecteur YouTube peut diffuser des annonces du fournisseur. Si l’expérience doit être entièrement sans publicité, une source autorisée compatible avec cette exigence reste à valider. tvOS suit une qualification vidéo indépendante.
4. Confirmer droits, identité légale, domaine, confidentialité, support, identifiants de distribution et signatures, puis obtenir les preuves physiques, dont Google TV, tablettes, iPhone et iPad. [Liste avant publication](../RELEASE_CHECKLIST.md)
