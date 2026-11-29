# Validation de la phase 3 · MVP gratuit

## Découverte et données

La même application Expo sert le téléphone et la TV. Le prototype affiche un film à la fois, propose jusqu’à cinq fiches d’avance et conserve la navigation Contrechamp. La recherche couvre la démonstration locale et les titres TMDB lorsqu’un jeton de test est fourni. Le classement suit les paliers de notes pondérées, puis les affinités, le score et la récence du Java. Les alias fournisseurs historiques restent sélectionnables après import.

Les profils isolent les critères, l’historique et les favoris. L’écriture alterne deux générations de stockage privé. L’import Java v1 valide l’archive avant confirmation et ignore ses anciens jetons. L’export contient les critères et l’historique du profil, avec les informations d’annulation compatibles avec Java.

## Parcours ciblés

- TypeScript vérifié avec `npm run check` et 19 tests métier, dont la fixture produite par Java, l’isolation des profils, les archives malformées, l’absence de secrets, la recherche et le classement.
- APK Release x86_64 compilés sur Linux pour les identifiants Android mobile et TV d’origine.
- La commande `smoke-android.py SERIAL tv --mvp` sur l’émulateur TV et sa variante `mobile` sur le téléphone vérifient la création d’un profil, ses favoris, la recherche locale, l’annulation puis la confirmation d’un import v1 et le favori importé après redémarrage. L’essai TV passe par le champ JSON. Le téléphone utilise une archive synthétique via le sélecteur Android.
- Sur téléphone, l’export vers le dossier Documents a produit un JSON v1 contenant les critères et le favori restaurés. Le fichier a été relu et ne contenait aucun jeton.
- Sur TV, le scénario Contrechamp vérifie aussi la reprise du focus, les raccourcis, le clip local et la persistance de la langue FR/EN.

## Mesures sur émulateur TV

Le chronomètre part avant la demande de lancement d’un processus arrêté. Une capture permet de reconnaître les pixels du titre et de la commande « Indécis ». Le délai réel est compris entre la dernière capture sans cette paire et la première qui la contient. `am start -W` est relevé séparément et le PSS est lu cinq secondes après la demande. Les séries utilisent la même image Android 16, le même émulateur x86_64 et la même fiche de démonstration.

| Série TV, six démarrages à froid par variante | Activité p50 | Premier affichage p50 | PSS p50 |
|---|---:|---:|---:|
| Expo de référence `ecaef1f` | 735 ms | 1 653–1 832 ms | 76,5 Mio |
| MVP avant optimisation | 1 151 ms | 1 591–1 862 ms | 83,1 Mio |
| MVP sans fondu, diagnostic | 1 281 ms | 1 652–1 902 ms | 82,8 Mio |
| MVP sans fondu ni images de la fiche, diagnostic | 1 196 ms | 1 575–1 841 ms | 76,8 Mio |

Les intervalles du premier affichage se chevauchent. La mesure système confirme le décalage du jalon d’activité avec le splash Expo. Le retrait du fondu n’a pas amélioré le premier affichage dans cette série, et le fondu Contrechamp est conservé. L’écart mémoire se concentre principalement dans le tas natif. Le test sans images localise une grande part du surcoût dans leur chargement.

Une seconde série de quatre démarrages par variante compare le rendu des images embarquées par Expo Image à leur rendu par le composant Image natif de React Native. Les mêmes fichiers, dimensions, cadrages et teintes sont utilisés. Le PSS médian passe de **82,8 à 81,8 Mio**. L’intervalle médian de premier affichage passe de **1 506–1 750 ms** à **1 560–1 801 ms**. Les intervalles se chevauchent et une partie du surcoût mémoire reste observable. Les images réseau conservent Expo Image et son préchargement.

## Référence Java

La classe `TvFlowTest` de référence réussit 60 tests sur 62 sur l’émulateur TV. `testSeenOpinionSelectionMovesFocusToValidate` et `testUnsupportedPlatformIsNotShown` reproduisent les échecs de phase 2. `testHeldArrowClassifiesOnceAndHistoryPersists` réussit lors de cette exécution. Les deux tests liés à la télécommande avaient aussi réussi lorsqu’ils avaient été exécutés seuls. L’écart de plateforme est reproductible en test isolé.

## Conditions de diffusion

Le catalogue réel sans jeton fourni par l’utilisateur exige un accès TMDB autorisé. Le sélecteur de documents dépend de la présence d’un gestionnaire sur la cible Android. Le jeton TMDB saisi pour les essais reste en mémoire, isolé par profil pendant la session. Le portage du PIN et la restauration Drive réelle restent ouverts. Les parcours Apple, les ABI ARM et le matériel physique relèvent de la qualification suivante. [Feuille de route](../ROADMAP.md#plan-de-phase-3) · [Validation Contrechamp](VALIDATION_CONTRECHAMP.md)
