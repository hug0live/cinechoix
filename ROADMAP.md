# Feuille de route · Cineligia

Les phases ci-dessous décrivent la réorientation produit. Les anciennes phases de prototype restent des preuves de faisabilité dans l’[audit](AUDIT.md). Préserver le code et l’application Java comme référence de comparaison. La branche publique `main` garde son historique et une fusion exige une décision explicite.

| Phase | Priorité et livrable | Critère de passage |
|---|---|---|
| 1 · Audit et stratégie | Cartographier le dépôt, les preuves depuis `015873b`, les droits, le MVP, les coûts et les risques. Créer la branche de rebranding et les documents de décision. | Relire les résultats avec les preuves et choisir les priorités avant les changements produit. |
| 2 · Rebranding | Contrechamp validé et intégré au client Expo. Correction des sauvegardes Java isolée dans `50f4c5f`. [Résultats et limites](docs/VALIDATION_CONTRECHAMP.md). | Décision Contrechamp actée. Le rapport distingue la validation Android sur émulateurs, les contrôles natifs générés et les vérifications matérielles et Apple à mener avant diffusion. [Suivi de phase 2](docs/PHASE2_REBRANDING.md) |
| 3 · MVP gratuit · [Résultats](docs/VALIDATION_MVP.md) | D’abord profils et contrat local de reprise v1. Ensuite session de films, classement et file, fiche, choix des services, recherche, filtres, garde du titre et lecteur officiel. Traiter accès catalogue, droits, erreurs et vie privée en parallèle. Ranger les services historiques non autorisés dans l’inventaire, avec une alternative licite. | Installer côte à côte et importer en sécurité. Tester un choix de film complet sans compte ni jeton à copier pour le public, avec réel catalogue autorisé. Aucun écran commercial et toutes les fonctions livrées accessibles. |
| 4 · Validation technique · [Suivi](docs/PHASE4_VALIDATION.md) | Android 32/64, Android TV/Google TV et Android mobile/tablette, iPhone/iPad physiques. Build tvOS et test du lecteur autorisé séparés. Mesurer la capacité à choisir et la qualité du lecteur. | Vérifier la [matrice de tests](RELEASE_CHECKLIST.md), documenter les écarts de parité, les restrictions fournisseur et les appareils réellement testés. Reporter la sortie tvOS si le parcours vidéo n’est pas satisfaisant. |
| 5 · Préparation gratuite · [Bêta privée](docs/PHASE5_BETA_PRIVEE.md) | Déterminer éditeur légal, identité de distribution, fiches, crédits, droits, confidentialité, signatures et support. Préparer le test distributeur si autorisé. | Vérifier le [contrôle de préparation](RELEASE_CHECKLIST.md). Le lancement effectif nécessite une autorisation distincte et les comptes compatibles. |

## Plan de phase 3

1. Stabiliser la base Expo TV/mobile après intégration de la direction retenue. Préparer des fixtures de référence Java et un catalogue de test autorisé. Rejouer le focus, les raccourcis et la lecture officielle avant de porter de nouveaux parcours.
2. Porter la persistance locale des profils, des préférences et de l’historique, puis l’import/export v1. Tester redémarrage, séparation des profils, restauration annulée ou invalide et conservation du jeton local. Drive reste facultatif et demande une restauration réelle séparée.
3. Porter le parcours « découvrir puis choisir ». Conserver une seule fiche à l’écran, la file de cinq propositions, le passage au film suivant, la mise en liste et la consultation d’une offre. Comparer classement et raccourcis au Java. Stabiliser le lecteur officiel, ses états de refus et l’ouverture fiable des plateformes.
4. Décider sur preuves de l’accès au catalogue sans jeton à copier, des droits fournisseurs et du traitement du cas des annonces intégrées. Qualifier lecteur iPhone/iPad, mémoire WebView sur TV abordables, liaisons de fournisseurs et FR/EN. Les replays et catalogues de séries restent dans des lots distincts.
5. Figer un candidat gratuit à tester par cible. Appliquer les seuils de validation et distinguer les preuves sur appareils des essais en émulation. Apple TV suit sa qualification vidéo indépendante. [Stratégie et mesure](PRODUCT_STRATEGY.md) · [Périmètre MVP](FEATURES_FREE.md) · [Contrôles de sortie](RELEASE_CHECKLIST.md)

| Lot | Démonstration attendue |
|---|---|
| Persistance et migration | Importer une archive v1 de référence, redémarrer et retrouver critères, favoris et exclusions dans le même profil. Une annulation ou un fichier invalide laisse les données intactes. Exporter à nouveau sans jetons et vérifier séparation des profils. Garder la reconnexion Drive facultative et éprouver le vrai compte séparément. |
| Fiche et actions | Classer, retrouver un favori, rechercher un titre et modifier les filtres sur TV et au toucher. Vérifier la reprise du focus, dix passages consécutifs puis une session de 50 films sans redémarrage, avec rechargement de la file. |
| Catalogue et lecture | Consigner attribution des images, droits des offres, mode d’accès sans secret embarqué et réponses lorsque l’offre ou la vidéo manque. Tester lecteur officiel, erreurs, consentement et sortie vers le fournisseur, ainsi que le circuit indépendant tvOS. |
| Qualification | Rejouer les scénarios FR/EN, grand texte, TalkBack/VoiceOver, tablette et appareils de salon. Publier les résultats du protocole pour démarrage, mémoire et transition, par appareil et build. Préparer un candidat gratuit réversible après levée des blocages qui le concernent. |

Chaque modification future doit préciser la fonctionnalité préservée ou mise en attente, expliquer le motif et lier le test ou l’accord concerné. Les révisions de dépendances restent couplées aux quatre compilations.
