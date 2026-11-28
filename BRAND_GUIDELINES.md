# Identité et rebranding · Cineligia

| Élément | Règle |
|---|---|
| Nom et signature | **Cineligia**, sans accent. Signature **par Majoly**. Français **Moins de recherche, plus de cinéma.** Anglais **Less searching. More watching.** |
| Ton | Phrases courtes, verbes d’action, vocabulaire cinématographique simple. « Regarder » s’applique au départ vers un service. « Bande-annonce », « Film suivant » et « À regarder » décrivent des actions distinctes. |
| Direction visuelle | Les propositions privilégient une hiérarchie courte, des surfaces sobres et une seule fiche de film. La palette, le signe et la typographie de production seront fixés avec la direction approuvée. |
| Logo et typographie | Vérifier le mot-symbole et le signe à petite taille. Prévoir des variantes monochromes, carrée et adaptative Android, puis une bannière TV. Documenter la licence et la source des polices et images retenues. |
| TV | Grands titres, forte lisibilité à distance. Focus entouré et visible même sur une affiche claire, retour prévisible après lecture ou application externe. Préserver la carte, le D-pad et les touches Lecture/Pause validés. |
| Mobile | Fiche portrait et version tablette adaptée, grandes cibles tactiles et texte redimensionnable. Mouvement bref et désactivable. Tester contrastes, lecteur d’écran, lisibilité et navigation clavier/télécommande indépendamment de la couleur. |

## Directions proposées

| Direction | Parti pris | Lisibilité à vérifier |
|---|---|---|
| **A · Seuil** | Composition éditoriale, titre à empattements, palette bordeaux, encre et papier. Une lecture qui commence par le titre et laisse un espace net à l’image. | Conserver un titre distinct à distance et contenir les longs titres en français et en anglais. |
| **B · Cadence** | Composition contemporaine sans empattements. Crème, encre et lime assourdie. Signe de trois barres qui reprend le rythme de la typographie. | Distinguer le focus à distance de la couleur d’accent et garder le signe clair dans une petite icône. |
| **C · Contrechamp** | Typographie humaniste, gamme minérale bleu nuit et bleu ardoise. Une composition qui équilibre l’image et les actions. | Contrôler le contraste des libellés et du focus sur une interface sombre et sur une affiche claire. |

Les planches mettent en regard le logotype, l’icône, la palette, la typographie et les aperçus mobile/TV. Ce sont des propositions de présentation. La validation d’une direction déclenche les essais d’intégration sur l’application. [Voir les trois directions](docs/identite/index.html)

Les visuels de démonstration et de store devront disposer de droits propres. Les logos des fournisseurs suivent leurs chartes. [Droits des contenus](THIRD_PARTY_LICENSES.md)

## Plan des changements de marque

1. **Surfaces visibles et textes.** Examiner le nom Expo, l’en-tête, toutes les chaînes FR, l’écran de démarrage, icône, bannière, splash, texte d’import et crédits dans `prototype/app.config.js` et `prototype/App.tsx`. Préparer FR/EN et un écran À propos. Dans Java, relever le label dans `app/src/main/AndroidManifest.xml`, les en-têtes et messages dans `MainActivity.java` et les ressources `drawable*`. Conserver les binaires Java et les références historiques comme base comparative. Éprouver le nom sur lanceurs TV/mobile et vérifier le nom de scheme sélectionné dans Xcode.
2. **Site, support et stores.** Adapter titres, métadonnées, textes, alternative linguistique, navigation, conditions et vie privée des pages `website/` selon le build candidat. Créer les fiches stores et captures lorsque le produit est représentatif. Identifier l’éditeur légal et une adresse de support maîtrisée. Majoly est le nom du studio indépendant. L’identité légale de l’éditeur reste à établir avant publication. Selon le compte Apple, le nom public peut être le nom légal personnel ou un nom commercial enregistré pour une organisation. Le slogan anglais tient dans les 30 caractères du sous-titre Apple. [Nom développeur Apple](https://developer.apple.com/help/app-store-connect/create-an-app-record/set-your-developer-name/) · [Fiche Apple](https://developer.apple.com/app-store/product-page/)
3. **Domaines et mentions.** `majoly.app` et `cineligia.majoly.app` sont des cibles. Le 28 novembre 2026, le DNS a répondu NXDOMAIN et le RDAP du registre a renvoyé 404 pour le domaine parent. Ces résultats ne démontrent ni le prix, ni la disponibilité commerciale ou juridique, ni la propriété. Vérifier dénomination et ressemblances dans les territoires visés avant toute diffusion. Après maîtrise du domaine, déployer HTTPS et les liens de support et de confidentialité. Le TLD `.app` impose HTTPS. [Registre .app](https://www.iana.org/domains/root/db/app.html) · [Google Registry](https://www.registry.google/domains/app/) · [INPI](https://www.inpi.fr/ressources/propriete-intellectuelle/rechercher-une-marque-base-marques) · [TMview](https://www.euipo.europa.eu/en/trade-marks/before-applying/availability) · [OMPI](https://www.wipo.int/en/web/global-brand-database/index)
4. **Identité de distribution.** Examiner la réservation de `app.majoly.cineligia`, les signatures, consoles et OAuth après une preuve de migration. Séparer label, slug Expo, namespace, application ID, bundle ID, projet Drive, identité du lecteur et domaine. Un identifiant de distribution adopté devient durable. [Impacts techniques](ARCHITECTURE.md)

Les docs de publication pointeront vers le site uniquement après vérification de la possession, du TLS et de l’adresse de contact. Les noms historiques des formats, dossiers de test et captures sont indexés dans l’[audit](AUDIT.md).

[Inventaire de remplacement et identifiants à préserver](docs/PHASE2_REBRANDING.md)
