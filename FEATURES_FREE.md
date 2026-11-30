# Périmètre gratuit de Cineligia

Le MVP se concentre sur une session guidée. Choisir son pays et ses services, afficher un film pertinent, lire sa bande-annonce officielle si disponible, décider de passer, de garder le film ou d’ouvrir une offre. Le parcours reste utile lorsque la recherche de disponibilité échoue ou qu’une vidéo refuse l’intégration. Les tests de référence couvrent TV et tactile.

| Fonction | Java historique | Prototype RN | Décision gratuite |
|---|---|---|---|
| Films, affiches, synopsis, note, année, durée | Implémenté | Fiche et TMDB réels vérifiés, présentation partielle | **MVP**. Métadonnées autorisées et états vides accessibles. |
| File, note et affinités classiques | Implémenté | File de cinq, logique de note Java et pagination à porter | **MVP**. Filtrer, ordonner de manière prévisible, anticiper cinq fiches lorsque le catalogue le permet. |
| Bande-annonce | Extraction héritée, hors chemin de diffusion cible | Officiel Android validé, iOS à qualifier, tvOS sans chemin YouTube | **MVP sur cibles publiques**. Intégration officielle et repli explicite pour une vidéo indisponible ou restreinte. |
| Recherche et filtres essentiels | Titre, genre, années, durée, pays | Filtres partiels restaurés en mémoire, recherche absente | **MVP**. Titre, genre et année en premier, durée si l’interface reste claire. |
| Sélection de services et disponibilité | Nombreuses plateformes et chemins non contractuels | Ouverture Netflix, Prime vérifié au niveau Android | **MVP**. Choix de services gratuits/déjà souscrits, offres TMDB/JustWatch autorisées, lien de disponibilité officiel ou ouverture de l’application. Distinguer ouverture d’application et ouverture du titre. |
| Favoris, à regarder et historique | Avis, favoris, historique et Indécis. Pas de vraie liste persistante indépendante | Dialogues d’essai en mémoire | **MVP local**. Une action de sauvegarde claire. Liste courte « À regarder » distincte des avis, si le test utilisateur confirme ce besoin. |
| Persistance et import/export v1 | Préférences et données par profil | Stockage par profil et reprise des archives Java v1 | **MVP**. Enregistrement automatique local, sans compte obligatoire. Import/export manuel avec validation du fichier et confirmation du profil cible. Exports sans secrets. |
| Profils personnels, Famille, PIN, partage local « Aimé par » | Implémentés | À porter | **Gratuit**. Préserver la compatibilité des données et valider au moins la séparation des profils/PIN pour les utilisateurs concernés. Partage local après le noyau si la parité exige un lot distinct. |
| Archives Java hébergées sur Drive | Intégration historique Java | Récupération possible sous forme de fichier v1 | **Reprise gratuite par fichier**. Récupérer l’archive existante côté Drive ou Cinéchoix Java, puis l’importer localement. Connexion Google et intégration Drive hors lancement. |
| FR/EN, tactile, focus TV, accessibilité | Français, expérience TV et mobile | Deux dispositions, focus TV validé, données toujours en français | **MVP**. Dictionnaires FR/EN, indépendance du pays et de la langue, lecteur d’écran et focus visible. |
| Séries, replays et intégrations approfondies | Films et replays France.tv/Canal+ | Films uniquement | **Extension gratuite éventuelle**. Séries après preuve de demande. Replays après confirmation des droits ou passerelle officielle autorisée. |
| Apple TV et Web | Absents | tvOS local en simulation, Web absent | **Extensions gratuites** avec calendrier indépendant, lecteur et ergonomie dédiés. |

Les lignes décrivent un arbitrage de livraison. Le [détail des 45 critères Java](docs/migration-cinechoix-2.md) reste la référence de reprise et de non-régression. Le [rapport d’audit](AUDIT.md) justifie les mises en attente de sources historiques. L’[exploration Plus](FEATURES_PREMIUM_ROADMAP.md) porte sur des extensions qui ajoutent un service distinct.
