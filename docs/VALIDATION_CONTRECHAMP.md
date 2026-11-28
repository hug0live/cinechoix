# Validation Android de Contrechamp

Comparaison du prototype Expo de référence `ecaef1f` avec Cineligia sur deux émulateurs locaux Android 16 (API 36, x86_64). La TV fonctionne en 1 920 × 1 080 à 320 dpi et le téléphone en 1 080 × 2 400 à 420 dpi. Les deux versions utilisent les mêmes familles de paquets et le même film initial *Big Buck Bunny*. L’image et le clip Blender sont embarqués.

## Reproduire

Depuis `prototype/`, préparer deux copies et suivre la [compilation Android](../prototype/README.md). Utiliser `EXPO_TV=1` pour la TV et `EXPO_TV=0` pour le téléphone, le modèle `expo-template-bare-minimum@56.0.38` et une compilation Release `-PreactNativeArchitectures=x86_64`. Installer chaque APK avec `adb -s SERIAL install -r`. Pour reproduire les relevés de référence, installer l’ancienne version et utiliser la même sonde `--benchmark-cards`.

```sh
rtk python3 smoke-android.py emulator-5580 tv --benchmark-cards
rtk python3 smoke-android.py emulator-5582 mobile --benchmark-cards
rtk python3 smoke-android.py emulator-5580 tv ../docs/captures/contrechamp/tv
rtk python3 smoke-android.py emulator-5582 mobile ../docs/captures/contrechamp/mobile
```

La sonde arrête de force le seul paquet Expo avant cinq démarrages et relève `am start -W TotalTime` puis `dumpsys meminfo TOTAL PSS` après cinq secondes. Elle remet `dumpsys gfxinfo` à zéro, enchaîne dix changements au toucher ou à la télécommande, contrôle chaque titre, les cinq fiches d’avance et le PID, puis relève les images rendues et le PSS. Le temps Android couvre l’affichage de l’activité. Le nouveau splash Expo maintient la fenêtre de lancement jusqu’au premier rendu du contenu React Native. Le jalon de démarrage peut donc se décaler par rapport à celui de la version de référence, qui n’utilise pas cette intégration. Pour isoler une régression de la fiche, mesurer directement son premier rendu utilisable dans les deux builds. La latence jusqu’au premier pixel de l’affiche et le téléchargement d’une image distante demandent d’autres mesures. La faible taille de l’échantillon, la charge du PC et le rendu émulé limitent les comparaisons.

Les [captures de référence TV](captures/rebrand-phase2/tv-fiche.png) et [téléphone](captures/rebrand-phase2/mobile-fiche.png) sont conservées, avec la [vidéo TV](captures/rebrand-phase2/tv-video.png) et la [vidéo téléphone](captures/rebrand-phase2/mobile-video.png).

## Mesures avant / après

Les deux séries vérifient dix changements de fiche, le réapprovisionnement à cinq fiches et la continuité du processus.

| Émulateur | Démarrage médian | Mémoire PSS médiane à +5 s | Durée des images au 95e percentile |
|---|---:|---:|---:|
| Téléphone | 337 → 632 ms | 90,9 → 97,3 Mio | 32 → 32 ms (24 puis 25 images) |
| TV | 301 → 532 ms | 75,1 → 81,4 Mio | 32 → 81 ms (11 images par série) |

La première campagne signale une hausse du temps d’affichage de l’activité et du PSS. Le résultat du 95e percentile TV provient de onze images par série, un échantillon trop petit pour qualifier la fluidité matérielle. Le profil TV a aussi nécessité un redémarrage de l’émulateur entre les deux séries. Le temps de décodage d’une image distante n’est pas isolé par cette fixture. Faire mesurer le rendu de la première fiche sur matériel réel en conditions comparables avant diffusion.

Un second relevé a réinstallé successivement la référence et le candidat sur chaque émulateur, sans changer de profil entre les cinq démarrages de chaque build. Les mesures de démarrage et de mémoire vont dans le même sens.

| Émulateur | Démarrage médian | PSS médian à +5 s |
|---|---:|---:|
| Téléphone | 380 → 563 ms | 86,9 → 97,9 Mio |
| TV | 259 → 494 ms | 75,1 → 81,0 Mio |

## Captures et parcours

- Android TV. Les raccourcis gauche, droite, haut et bas et la touche Lecture/Pause ont été rejoués. Le focus sur Regarder a été contrôlé au départ et au retour du lecteur. Le clip local a rendu sa première image en **1 077 ms** lors de cet essai. Le parcours vérifie aussi le bouton désactivé, la touche de lecture sans effet sur le film suivant, le changement FR/EN et la langue au redémarrage. La découpe se limite à un rayon de 12 dp côté intérieur. Le visuel portrait de secours reste entier. [Fiche](captures/contrechamp/tv-fiche.png) · [Vidéo](captures/contrechamp/tv-video.png) · [À propos](captures/contrechamp/tv-a-propos.png) · [Fiche EN](captures/contrechamp/tv-fiche-en.png)
- Téléphone en portrait. Ouverture tactile du clip local, retour à la fiche et passage au film suivant. À propos a été ouvert en français. Le passage à l’anglais, l’état du bouton de bande-annonce indisponible et la préférence après redémarrage ont été testés. Premier rendu vidéo observé à **982 ms** pour cet essai. [Fiche](captures/contrechamp/mobile-fiche.png) · [Vidéo](captures/contrechamp/mobile-video.png) · [À propos](captures/contrechamp/mobile-a-propos.png) · [Fiche EN](captures/contrechamp/mobile-fiche-en.png)
- Lisibilité et adaptation. À 140 % sur téléphone, le titre et les commandes Bande-annonce et Film suivant restent présents dans l’arbre d’accessibilité. Contrôle de la disposition tablette avec une taille de 1 200 × 1 600 pixels et une densité de 220 dpi sur l’émulateur mobile. [Grand texte](captures/contrechamp/mobile-grand-texte.png) · [Disposition tablette](captures/contrechamp/tablette-fiche.png)

## Tests et sécurité

| Périmètre | Résultat |
|---|---|
| Java unitaire | 102 tests réussis après reconstruction des APK Debug et instrumentation. |
| Java instrumenté sur clone Android TV local | 85 réussites sur 88. Le premier lancement groupé s’est interrompu, puis les six classes ont été exécutées individuellement. Les scénarios d’export local sans jeton, d’envoi Drive simulé, de confirmation et d’isolement des profils passent. |
| TypeScript et dépendances | `tsc --noEmit`, 9 tests et 0 alerte npm de production. La fixture Java v1, l’ignorance du jeton historique, la séparation langue/région et le lecteur indisponible font partie des assertions. |
| Configurations natives et packages | Prébuild et contrôle automatique des ressources Android/iOS pour mobile et TV. Les deux APK Release Android x86_64 portent le nom « Cineligia » et leurs identifiants d’origine. Le jeton local de test ne figure dans aucune des deux archives. |
| Apple | Nom, icônes, Top Shelf tvOS, écran de lancement et scheme vérifiés dans les projets générés. La compilation Xcode et l’exécution nécessitent un environnement macOS. |
| Appareils physiques et services distants | La campagne de phase 2 s’est déroulée sur PC et émulateurs. La restauration Drive réelle, la latence des images réseau, TalkBack/VoiceOver et les droits de diffusion demandent des vérifications complémentaires. |

Les trois assertions Java en échec sont `testHeldArrowClassifiesOnceAndHistoryPersists`, `testSeenOpinionSelectionMovesFocusToValidate` et `testUnsupportedPlatformIsNotShown`. Les deux premières concernent un dialogue et son focus avec la télécommande simulée. La troisième attend une ligne vide alors que la version Java y ajoute le texte « Indisponible sur vos plateformes ». Les sources et tests Java sont identiques à `ecaef1f`.

## Restant avant diffusion

- Qualifier l’interface, le lancement, les icônes en situation et les performances sur matériel cible, puis rejouer iOS et tvOS sur macOS.
- Porter la recherche, les favoris, les profils et la persistance complète selon la matrice de migration. Le prototype applique en mémoire les critères et exclusions d’un import v1. Drive reste au stade de sonde et les données Java sont une référence.
- Valider l’accès à TMDB sans secret distribué, les attributions, les visuels, les informations de disponibilité et les sources autorisées de bandes-annonces. Le lecteur officiel peut diffuser des annonces de son fournisseur. Vérifier la vidéo tvOS séparément.
- Confirmer le statut et le contact de l’éditeur, les droits sur le nom et le signe, les domaines et le dossier de confidentialité. [Liste de publication](../RELEASE_CHECKLIST.md) · [Plan de phase 3](../ROADMAP.md#plan-de-phase-3)
