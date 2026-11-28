# Feuille de route · Cineligia

Les phases ci-dessous décrivent la réorientation produit. Les anciennes phases de prototype restent des preuves de faisabilité dans l’[audit](AUDIT.md). Préserver le code et l’application Java comme référence de comparaison. La branche publique `main` garde son historique et une fusion exige une décision explicite.

| Phase | Priorité et livrable | Critère de passage |
|---|---|---|
| 1 · Audit et stratégie | Cartographier le dépôt, les preuves depuis `015873b`, les droits, le MVP, les coûts et les risques. Créer la branche de rebranding et les documents de décision. | Relire les résultats avec les preuves et choisir les priorités avant les changements produit. |
| 2 · Rebranding | Porter le nom visible, le système graphique, FR/EN, les icônes, le splash et les états accessibles. Préparer page d’accueil et À propos. Préserver les identités d’installation pendant ce travail. | Comparer fiche et focus sur TV et portrait/tablette. Vérifier launchers, crédits, nom de scheme, captures et support. Publier le site seulement après maîtrise du domaine et vérification des droits. |
| 3 · MVP gratuit | D’abord profils et contrat local de reprise v1. Ensuite session de films, classement et file, fiche, choix des services, recherche, filtres, garde du titre et lecteur officiel. Traiter accès catalogue, droits, erreurs et vie privée en parallèle. Ranger les services historiques non autorisés dans l’inventaire, avec une alternative licite. | Installer côte à côte et importer en sécurité. Tester un choix de film complet sans compte ni jeton à copier pour le public, avec réel catalogue autorisé. Aucun écran commercial et toutes les fonctions livrées accessibles. |
| 4 · Validation technique | Android 32/64, Android TV/Google TV et Android mobile/tablette, iPhone/iPad physiques. Build tvOS et test du lecteur autorisé séparés. Mesurer la capacité à choisir et la qualité du lecteur. | Vérifier la [matrice de tests](RELEASE_CHECKLIST.md), documenter les écarts de parité, les restrictions fournisseur et les appareils réellement testés. Reporter la sortie tvOS si le parcours vidéo n’est pas satisfaisant. |
| 5 · Préparation gratuite | Déterminer éditeur légal, identité de distribution, fiches, crédits, droits, confidentialité, signatures et support. Préparer le test distributeur si autorisé. | Vérifier le [contrôle de préparation](RELEASE_CHECKLIST.md). Le lancement effectif nécessite une autorisation distincte et les comptes compatibles. |

## Ordre recommandé

1. Fixer le contrat visible Cineligia et mettre en place une base Expo versionnée avec TV/mobile. Tester rebrand et mesure de parité sur fixtures en parallèle avec la vérification d’accès public TMDB.
2. Porter les données durables et le parcours « trouver puis choisir ». Comparer le classement, la compatibilité v1, les raccourcis et l’affichage à la référence Java. Limiter la quantité de code et d’interface dont le parcours de décision n’a pas besoin.
3. Qualifier les ouvertures de fournisseurs, le lecteur iPhone/iPad et la mémoire de la WebView sur TV abordables. Conserver le chemin de restauration locale. Garder Drive, replays et grands catalogues de séries dans des lots conditionnés par droit, faisabilité et demande.
4. Construire le candidat gratuit par cible. Corriger les écarts de sécurité, droits, latence et accessibilité. Décider de l’ordre de distribution à partir des preuves, en gardant Apple TV indépendante.
5. Évaluer après lancement la réduction du temps de choix et la rétention, avec données agrégées, puis réviser le périmètre. [Stratégie et mesure](PRODUCT_STRATEGY.md) · [Périmètre MVP](FEATURES_FREE.md)

Chaque modification future doit préciser la fonctionnalité préservée ou mise en attente, expliquer le motif et lier le test ou l’accord concerné. Les révisions de dépendances restent couplées aux quatre compilations.
