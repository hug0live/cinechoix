# Migration vers CinéChoix 2.0

CinéChoix 2.0 utilise React Native TV, Expo et TypeScript. La première version publique couvre Android TV, Google TV, smartphones et tablettes Android, iPhone et iPad. Le build tvOS reste dans la matrice technique. Sa publication dépend d’une solution satisfaisante de bandes-annonces intégrées et de la validation sur Apple TV physique. Cette dépendance ne conditionne pas la sortie des autres cibles.

L’inventaire compare le Java du commit `6c8d9e4` au prototype de phase 2 du commit `015873b`. Les statuts décrivent les comportements présents dans le prototype. Une preuve de compilation ou de parcours sur simulateur ne vaut pas validation sur appareil physique. [Utilisation Java](../README.md) · [Résultats de phase 2](../prototype/PHASE2.md)

## Architecture cible

Conserver un seul projet Expo et deux présentations, TV et mobile. Transformer le projet `prototype/` en application au premier lot, avec déplacement unique vers `cinechoix2/` et mise à jour des chemins de CI et de build. Les branches de plateforme restent dans le point d’entrée et les adaptateurs. Les composants reçoivent les actions et capacités effectives, par exemple « ouvrir le lecteur intégré » ou « sélecteur de document disponible ». Le D-pad, Lecture/Pause, le tactile et les actions d’accessibilité appellent les mêmes commandes métier.

```text
cinechoix2/
  app.config.js              Variantes Android mobile/TV et Apple mobile/tvOS
  src/
    domain/                 Films, classement, profils, historique, schéma JSON
    application/            File de films, actions, cycle de vie, sauvegardes
    adapters/               TMDB, replays, stockage, OAuth, lecteur, liens, documents
    ui/
      tv/                   Focus, télécommande, fiche et grilles à distance
      mobile/               Navigation tactile, fiche et grilles adaptatives
      shared/               Éléments de fiche, libellés et design
  tests/                    Contrats, fixtures Java et parcours de bout en bout
```

| Frontière | Responsabilité |
|---|---|
| Catalogue | TMDB, identifiants de fournisseurs, rapprochement des replays français, séparation entre métadonnées et ouverture. Le port métier retourne des films normalisés. Les interruptions réseau et la pagination restent testables sans client réel. |
| Persistance | Transactions locales, données par profil, validation des imports avant écriture. L’adaptateur natif protège les secrets et clés locaux. Le contrôleur de session annule les travaux et évince les données du profil précédent avant d’afficher le suivant. |
| Google Drive | Métadonnées, sérialisation et règles de restauration partagées. Authentification TV par code d’appareil et mobile par navigateur système ou SDK autorisé. Vérifier la visibilité des fichiers Java avec les clients et le projet OAuth retenus. N’incorporer aucun secret client dans les binaires publics. |
| Vidéo | Le lecteur expose préparation des métadonnées, ouverture, état, erreur et fermeture. Le lecteur YouTube officiel préserve contrôles et publicités. Les capacités et l’état de lecture gouvernent l’interface. Une seule instance active et aucune extraction de flux ni précharge non autorisée. |
| Ouverture et documents | Android utilise les intents, les paquets et le sélecteur système disponibles. iOS utilise Universal Links, les ouvertures prises en charge et le sélecteur système. Chaque repli distingue lien du film, accueil de l’application, navigateur et fiche du magasin. Le cœur métier ne lit jamais l’inventaire des applications. |
| Build et performances | Le fork TV, Expo et les modules natifs sont vérifiés ensemble. Android embarque `armeabi-v7a` et `arm64-v8a`. Les variantes locales coexistent avec `fr.cinechoix`. Les simulateurs Apple tournent sur macOS distant, les builds Android sur Linux. |

Le modèle JSON v1 sert de contrat de reprise. Produire des fixtures synthétiques avec le Java et les faire lire par TypeScript, puis faire lire par Java les exports locaux 2.0 compatibles. Les tests réseau déterministes n’exigent aucun compte. Les essais réels autorisés utilisent des fichiers et identifiants locaux, sans les mettre dans Git, les captures ni les APK.

## Matrice de migration

Chaque ligne donne le comportement à reprendre et une preuve à demander avant validation. « Partiel » indique que le prototype montre une partie du parcours. « À porter » indique le comportement attendu de 2.0. Les comportements techniques liés aux flux YouTube historiques sont remplacés dans le cadre autorisé des fournisseurs.

| Java et comportement à reprendre | Prototype | Critère de non-régression 2.0 |
|---|---|---|
| Détection TV par mode TV ou présence Leanback, accueil lanceur TV et mobile | Partiel | Lancer depuis les deux lanceurs Android. Afficher un focus initial cohérent en TV et des commandes tactiles sur smartphone/tablette. Vérifier iPhone et iPad. |
| Choix du profil au démarrage, accueil selon l’heure, bouton créer, avatar à initiales et indicateur de verrouillage | À porter | Famille, profil existant et création sont accessibles sans perdre le focus ni l’état au retour du clavier. |
| Profil `default` et migration de « Principal » en « Famille » | À porter | Import de référence conserve historique, préférences et nom Famille. Une installation 2.0 côte à côte passe par un import, car le stockage privé Java est isolé. |
| Création avec nom de 1 à 40 caractères sur une ligne, normalisation NFC et unicité sans casse | À porter | Refus des doublons équivalents, espaces ignorés aux extrémités et nouvelle entrée isolée sans écraser une autre. |
| Changement de profil, préférences catalogue, historique, recommandations et compte Drive isolés | À porter | Un changement pendant une requête ou la lecture ne montre aucune fiche, aucun visuel ni secret de l’ancien profil. |
| PIN de quatre chiffres, saisie masquée immédiatement, vérification avant changement/suppression, empreinte salée locale | À porter | PIN faux refusé, PIN correct ouvre le profil, code antérieur exigé en réglages, aucune valeur PIN dans le JSON, les captures ou les journaux. |
| Profil actif conservé lors de la recréation de l’écran et lors du retour depuis Fichiers | À porter | Recréer l’écran garde le film et l’identité du profil en mémoire. Redémarrer à froid présente le sélecteur et demande le PIN aux profils verrouillés. |
| Aide d’accès TMDB, jeton personnel masqué, retrait du préfixe Bearer éventuel, contrôles, gestion des crédits | Partiel | Enregistrer et effacer le jeton par profil. Réponses 401/403, quota et réseau expliquées. Aucune sortie du jeton hors requête TMDB ou sauvegarde Drive autorisée. |
| Première configuration, pays par défaut France, sélection des plateformes | Partiel | Jeton seul ne déclenche pas un catalogue incomplet. Le changement de pays efface les plateformes mais conserve autres réglages et historique. |
| Plateformes groupées par service et variantes mémorisées | À porter | Netflix, Prime Video, Canal+, Disney+, HBO Max, M6+, Paramount+, Apple TV, Arte, Novo19, Ciné+OCS, Insomnia et France.tv gratuit présents quand admissibles. Alias Netflix, Prime et Paramount conservés. |
| Réglages de plateformes triés, sélections groupées et repère 0 € | À porter | Tout, gratuites et annulation reproduisent les choix sans enregistrer avant validation. M6+, Arte, Novo19 et France.tv ont un libellé gratuit accessible. |
| Anciens identifiants FranceTV Amazon, Insomnia Amazon et Ciné+OCS Amazon | À porter | Tester séparément les migrations de préférences Android et les limites du schéma JSON historique. Remplacer Insomnia et Ciné+OCS par leurs services locaux et ignorer FranceTV Amazon lors de la reprise des préférences. |
| Genres, années et durée maximale | Partiel | Les bornes invalides sont refusées. La durée inconnue ne passe pas un maximum actif. Seuls les films correspondant aux critères retenus sont proposés hors exceptions de partage. |
| Découverte TMDB et recommandations à partir des favoris | Partiel | Fusionner et paginer sans doublons. Un lot filtré ou une erreur de détail temporaire ne signifie pas que le catalogue est épuisé. Annuler une requête après récepteur indisponible conserve les résultats non livrés. |
| Disponibilités par pays et type d’offre | À porter | Exclure locations et achats seuls, admettre l’abonnement sélectionné et les offres gratuites ou avec publicité admissibles. Un adulte, une sortie future ou une date inconnue n’est pas proposé. |
| Classement par note pondérée, affinité locale et récence | À porter | Fixtures Java sur seuil strict de 4/10 à partir de 100 votes, note absente, a priori 6,5 et 100 votes, paliers de demi-point, affinité puis score exact puis date. |
| Goûts mis à jour après un avis | À porter | Redistribution +3, −3 et −1 sur les genres, neutralité d’Indécis et des anciens avis sans genres, reclassement de la file sans repartir sur les pages lues. |
| Partage local entre profils après « Déjà vu → Oui » sur un profil personnel | À porter | Demander confirmation, refuser le partage pour Famille en tant qu’émetteur, afficher « Aimé par » et avatar chez les autres, ignorer les films déjà classés et signaler une indisponibilité chez le destinataire. |
| File de cinq fiches et visuels | Partiel | Charger cinq fiches d’avance quand des candidats restent admissibles, recompléter après affichage, protéger contre les résultats tardifs et libérer les images à l’éviction. |
| Fiche française et visuels | Partiel | Afficher année, durée, genres, réalisation, résumé avec repli, affiche, arrière-plan par défaut et distribution. Ne jamais montrer le casting de la fiche précédente après une transition. |
| Note spectateurs avec jauge circulaire, tiret sans note, provenance et nombre de votes | Partiel | Vérifier le rendu et les libellés TalkBack/VoiceOver dont la distinction entre note publique et nombre de votes. |
| Logos de plateformes disponibles et action Regarder | À porter | Afficher les logos et noms accessibles même sans application installée. Désactiver Regarder en l’absence de fournisseur admissible. |
| Composition TV | Partiel | Préserver le résumé et les métadonnées dans la colonne gauche, l’affiche et le casting à droite, le profil en haut et les actions fixes en bas. Le résumé tronqué défile après 15 secondes. Un titre long ne déplace pas les actions. |
| Composition mobile/large écran | Partiel | Vérifier portrait, paysage compact et tablette, zones tactiles, défilement, absence de rognage et restauration de la fiche après rotation ou multitâche. |
| Télécommande et reprise du focus | Partiel | Haut ouvre les réglages, Gauche classe Déjà vu, Droite Pas intéressé, Bas passe en Indécis, Centre/Entrée ouvre Regarder et Lecture/Pause ouvre le lecteur. Un appui long n’agit qu’une fois. Retour ferme le bon niveau et les dialogues capturent leurs propres flèches. |
| Déjà vu, choix Oui/Non/Pas d’avis, validation ou annulation | Partiel | Confirmer conserve le focus prévu, un avis neutre ne remplace pas un avis existant, Retour ne modifie rien, un problème d’écriture ne fait pas avancer. |
| Pas intéressé, validation ou annulation | Partiel | Refus confirmé exclut le film et influence le classement sans exclure son genre. Annulation conserve la fiche et l’historique. |
| Indécis et grille de session | Partiel | Passer un film ne modifie aucun avis. La liste temporaire est consultable, plus récent d’abord, et permet de rouvrir une fiche de la même session. |
| « J’aime ce film », recherche de favoris, retrait et annulation | À porter | Ajouter le film affiché ou des films par recherche, retirer depuis l’historique et restaurer l’état précédent d’un classement, y compris avis et genres. |
| Historique depuis le menu | À porter | Présenter vu, refusé, aimé et explicitement non aimé dans l’ordre inverse. Les données persistent et restent réservées au profil, y compris après un retour depuis une application tierce. |
| Recherche par titre et grille à affiches | À porter | Gérer vide, erreur et chargement. Grille sélectionnable au D-pad et tactile, avec affiches de repli et images libérées en sortant. La fiche d’un résultat sans offre reste consultable. |
| Chaînes locales France.tv, Insomnia et Ciné+OCS | À porter | Vérifier titres/années/réalisation et fenêtres de droits, priorité de fin de replay Ciné+OCS, offres non admissibles, limite de lecture et panne d’une source sans bloquer TMDB. Les identifiants locaux négatifs ne partent pas comme fournisseurs TMDB. |
| Choix de plateforme, résolution de lien puis ouverture | Partiel | Distinguer l’ouverture du titre dans une app et l’ouverture de son accueil. Sur matériel, vérifier en priorité Prime Video, Netflix, Canal+, Disney+ et Apple TV, avec app installée puis absente. Distinguer profil demandé, accès refusé, page ouverte et film lu. |
| Repli navigateur, choix d’application ou installation officielle | Partiel | Tester JustWatch et les liens publics visés dans le Java, révalidation des replays, paquets TV/mobile et repli officiel d’Arte, Novo19, France.tv. France.tv gratuit ne doit jamais ouvrir Prime Video. |
| Choix de bande-annonce VF, VOSTFR, puis VO | Partiel | Sélectionner uniquement une référence autorisée pertinente. Vérifier l’ordre de langue, les faux positifs et l’absence de résultat. Un clip local sert aux tests de fonctionnement. |
| Lecture intégrée, retour fiche, fin, relance et indisponibilité | Partiel | Depuis fiche et touches média, reproduire plein écran, titre, Retour, fin ou erreur. Afficher un bouton barré, désactivé et accessible si indisponible. Sur iPhone/iPad, tester la lecture officielle sur réseau et appareil normaux. |
| Préchargement vidéo, choix de qualité et cycle de vie du lecteur Java | À adapter | Préparer les fiches et les métadonnées autorisées. Mesurer la première image du lecteur officiel sans capturer les flux. Détruire la vue à la sortie et respecter sa gestion native de la qualité. Les mécanismes d’extraction historique ne font pas partie du port. |
| Export local JSON | À porter | Format v1 en UTF-8, sans jeton TMDB, Google, PIN ou partages. Sélecteur natif là où il est disponible, y compris annulation et accès refusé. Produire un fichier lisible par Java. |
| Import local JSON | Partiel | Vérifier 2 Mio, profondeur maximale 32, versions, champs requis, doublons, limites, pays et avis. Refuser avant écriture, confirmer le profil cible et préserver son jeton TMDB local. |
| Connexion Google Drive, QR et code utilisateur | Partiel | Tester autorisation réelle, réattente et ralentissement, expiration, refus, annulation, déconnexion et reconnexion, avec contexte isolé par profil. |
| Sauvegarde Drive, nom daté et données propres au profil | À porter | Un export du profil contient critères et historique. Les nouvelles sauvegardes excluent les secrets. Enregistrer ou modifier un jeton avec Drive configuré déclenche cette sauvegarde. Aucun jeton OAuth ou PIN dans le fichier. |
| Liste et restauration Drive | Partiel | Lister les fichiers Java via le même compte, appliquer les métadonnées privées par profil et associer les anciens fichiers non étiquetés à Famille. Confirmer le remplacement, conserver le jeton local et ignorer celui des archives historiques. Vérifier l’isolation d’un second profil. |
| Proposition immédiate de restauration sur un profil vierge | À porter | Sur Famille et sur un nouveau profil, proposer Drive avant la configuration. Autoriser l’accès ou ouvrir directement la liste si déjà connecté. Retour n’altère aucune donnée. |
| Cycle d’activité, état des requêtes et erreurs | Partiel | Pause ou fermeture du lecteur en arrière-plan, retour à la fiche et à son focus, absence de résultat d’une session périmée, et aucun classement parasite après une touche tenue ou un appui répété. |
| Confidentialité, attributions et fonctionnement sans serveur de compte | À porter | Stockage local cloisonné, aucun compte de streaming demandé, aucun secret transmis aux fournisseurs vidéo ou aux replays, crédits TMDB/JustWatch et droits des visuels revus avant publication. |

[Sélecteur, navigation et parcours Java](../app/src/main/java/fr/cinechoix/MainActivity.java) · [Tests d’interface Java](../app/src/androidTest/java/fr/cinechoix) · [Contrats de données et tests Java](../app/src/test/java/fr/cinechoix)

## Lots de construction

1. **Base de l’application.** Déplacer le projet Expo, extraire le domaine et les frontières natives de l’écran unique. Conserver les builds existants et retirer les contrôles de démonstration du parcours utilisateur. Faire exécuter à chaque changement TypeScript, tests de domaine et smoke Android/iOS/tvOS, avec vidéo locale et réseau simulé. Valider les ABI et la coexistence Android.
2. **Profils et données.** Porter `Profiles`, `Prefs`, `History` et `Backup`. Construire sélection de profil, PIN, stockage et import/export, puis la migration par fichier de référence. Vérifier l’aller-retour v1, l’annulation, la conservation des secrets locaux et la résistance aux fichiers incomplets ou invalides.
3. **Catalogue et fiche utilisables.** Porter `Movie`, `Catalogue`, `Suggestions` et les règles de `Platform`. Construire navigation TV et mobile, recherche, note, classement, historique, recommandations, partage et file de cinq. Porter les catalogues de replay sous leurs adaptateurs et la récupération d’images. Comparer ordre, exclusions et parcours aux mêmes jeux de données Java.
4. **Intégrations réelles.** Finaliser le lecteur autorisé, l’ouverture par fournisseur et la restauration Drive. Commencer Prime Video et Google Drive avec les deux applications installées et un compte de test. Valider YouTube sur iPhone/iPad physique, sans intervention destinée à esquiver les vérifications du fournisseur. Si un fournisseur refuse une vidéo, afficher l’état explicite. Traiter Apple TV en parallèle de la sortie principale.
5. **Candidat de sortie.** Tester chaque cible publique sur appareil, vérifier l’audit npm et les exigences de distribution à la date de sortie. Préparer une procédure d’import pour les utilisateurs Java, garder Java installée pendant cette validation et soumettre le candidat uniquement après feu vert distinct.

### Critères de sortie

- Chaque ligne de la matrice a un test déterministe ou une preuve d’acceptation sur un appareil cible. Les écarts liés à une solution fournisseur sont conservés dans le rapport de sortie, notamment le comportement en cas de refus de lecture.
- Android TV et Google TV répondent à la télécommande matérielle. Android mobile/tablette et iPhone/iPad couvrent touchers, rotation, lecteur et import. Les tests iOS de fixture réussissent sur trois exécutions indépendantes, avec captures dès l’échec. Le réseau YouTube fait l’objet d’un test séparé.
- Java et 2.0 sont comparés sur les mêmes films, images, profils et conditions réseau, avec les séries froides et chaudes séparées. Garder les valeurs brutes et les médianes. Relever délai de démarrage jusqu’à la fiche interactive, transitions, latence de la première image et mémoire PSS après stabilisation. Pour la vidéo, noter consentement, publicité ou blocage et distinguer l’état du lecteur du premier rendu mesuré.
- Sur chaque appareil Android de référence, effectuer au moins 30 minutes et 50 changements de films, avec lecture et retour, arrière-plan et reprise. Zéro crash, ANR, perte de focus bloquante ou fuite démontrée. Après stabilisation, comparer plusieurs fenêtres de mémoire au lieu de déduire une fuite des pics de cache. Toute régression reproductible face à Java exige une analyse et une décision explicite.
- Restaurer une sauvegarde Drive Java réelle dans une installation 2.0 vierge, puis vérifier le profil, les filtres, les avis et un appel TMDB. Contrôler ensuite l’export local sans secret, la déconnexion Drive et l’isolation d’un second profil.
- Vérifier une ouverture de titre réelle avec les applications installées, notamment Prime Video. Consigner séparément le repli vers l’accueil et les erreurs de droits. Le contrôle PackageManager seul ne valide pas l’ouverture.
- Aucun secret ou identifiant de compte dans Git, APK de test, journaux ou captures. Aucun avis npm élevé ou critique exploitable laissé sans correction ni décision motivée. Toute modification du couple Expo/fork TV repasse les quatre compilations et les smoke tests.

Le passage de Java à 2.0 se fait par sauvegarde et restauration tant que les identifiants d’application diffèrent. Les PIN et les partages locaux ne sont pas inclus dans le format v1. Les utilisateurs recréent les PIN et les partages au besoin. Le choix définitif des identifiants et de la signature de publication intervient après vérification de leur disponibilité et de la stratégie de distribution.
