# Contrechamp · fichiers de production

Le signe Cineligia associe deux plans arrondis, décalés en hauteur. La coupe oblique centrale reste ouverte. Le mot-symbole porte le nom sans accent, en Noto Sans Bold aux lettres rapprochées. Les courbes du [logo complet](../../prototype/assets/brand/logo.svg) figent son dessin. Le fichier se reproduit sans police installée. La police source est distribuée sous SIL Open Font License 1.1. [Noto](https://github.com/notofonts/latin-greek-cyrillic/blob/main/OFL.txt)

| Usage | Fichiers livrés et placement |
|---|---|
| En-tête et monochrome | [Signe vectoriel](../../prototype/assets/brand/mark.svg) et [version à teinter](../../prototype/assets/brand/mark-mono.svg). Les exports transparents de 512 px sont `mark.png` (glace sur nuit) et `mark-light.png` (ardoise sur papier). |
| Icône carrée | `icon.png` et `icon-light.png` sont opaques, en 1024 × 1024. Le lanceur iOS et l’icône Android classique utilisent la version nuit. |
| Icône adaptative Android / Android TV | `adaptive.png`, calque transparent de 1024 px, fournit le premier plan et le masque monochrome. Le système dessine le fond et applique son propre masque. |
| Bannière Android TV | [Bannière](../../prototype/assets/brand/tv-banner.png) 320 × 180. Le nom fait partie de l’image, en papier sur nuit. |
| Écran de lancement | Le module Expo Splash Screen place le signe au centre d’un fond nuit, à 100 unités logiques sur mobile et 160 sur TV. |
| Apple TV | `tv-front-*.png` et `tv-back-*.png` séparent signe et fond pour la parallaxe, aux trois formats 400 × 240, 800 × 480 et 1280 × 768. Les quatre `shelf-*.png` portent le mot-symbole en 1920 × 720 et 2320 × 720, chacun en 1× et 2×. |

La [configuration Expo](../../prototype/app.config.js) associe les fichiers aux cibles. Les deux applications Android et les deux bundles Apple conservent leurs identifiants historiques. Les lanceurs affichent **Cineligia**. Le nom technique Expo garde le projet, le produit et le scheme Xcode `CinChoixPrototype`. Le scheme de test reste `PrototypeSmoke`. [Galerie des ressources](../../prototype/assets/brand/)

## Lecture en petit

![Signe vu à 16, 24, 32, 48 et 64 pixels dans les deux polarités et sous deux masques](contrechamp-production.png)

Après réduction à 16, 20, 24, 32, 48 et 64 px, chacune des six images conserve deux surfaces disjointes au seuil d’opacité de 50 %. Sur le calque adaptatif, le pixel non transparent le plus éloigné du centre se trouve à 298 px, dans le rayon protégé de 313 px sur un plan de 1024 px. Le contraste du signe atteint 10,36:1 en glace `#BBD9E8` sur nuit `#182637`, et 6,94:1 en ardoise `#33546E` sur papier `#EDF0ED`. [Zone protégée Android](https://developer.android.com/develop/ui/compose/system/icon_design_adaptive)

## Ressemblance visuelle

Comparaison de silhouettes le 28 novembre 2026. Le rapprochement le plus plausible dans cet échantillon est le double D de Dolby, qui emploie également deux masses arrondies. Chez Dolby, les deux plans partagent une ligne de base, leurs courbes se faisant face. Chez Cineligia, le décalage vertical, les courbes extérieures et la coupe oblique centrale se lisent aussi en monochrome. [Signe Dolby](https://www.dolby.com/globalassets/logo/dolby_logo_white.svg)

Letterboxd utilise trois disques alignés. YouTube se reconnaît à son triangle dans un rectangle arrondi, Netflix à son N en ruban, Disney+ à l’écriture et à l’arc sur le nom. Aucun de ces motifs ne se retrouve dans le tracé retenu. Ce contrôle porte sur cinq identités. La recherche d’antériorités du nom et du signe, par territoire et par activité, reste ouverte avant diffusion. [Letterboxd](https://letterboxd.com/about/brand/) · [YouTube](https://brand.youtube/) · [Netflix](https://brand.netflix.com/en/assets/logos/) · [Disney+](https://press.disneyplus.com/about/disney-plus-logo-2024) · [INPI](https://data.inpi.fr/) · [TMview](https://www.tmdn.org/tmview/)

## Contrôle des ressources natives

Deux prébuilds locaux du modèle `expo-template-bare-minimum@56.0.38` ont produit les projets Android et Apple dans deux répertoires isolés, avec `EXPO_TV=0` puis `EXPO_TV=1`. Pour rejouer le contrôle sur ces répertoires, exécuter depuis la racine du dépôt :

```sh
rtk python3 prototype/verify-brand.py /chemin/du/prebuild-mobile
rtk python3 prototype/verify-brand.py /chemin/du/prebuild-tv
```

Les deux contrôles passent sur PC. Ils lisent les identifiants et les noms effectivement générés, le scheme Xcode, le storyboard et les ressources d’icône et de bannière. Sur tvOS, ils vérifient également les dix dimensions des calques et des images Top Shelf. La compilation Xcode et le rendu sur simulateur Apple du candidat demandent un hôte macOS.
