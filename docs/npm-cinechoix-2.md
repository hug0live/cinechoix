# Dépendances npm de CinéChoix 2.0

L’audit npm est passé de 13 signalements (2 élevés et 11 modérés) à **0** sur le graphe installé. Les 13 signalements initiaux provenaient de trois avis et de leur propagation aux dépendances parentes. Expo 56.0.24, React Native TV 0.85.3-3, React 19.2.3, le plugin TV 0.1.7 et la WebView 13.16.1 conservent leurs versions.

| Dépendance | Avant | Après | Avis |
| --- | --- | --- | --- |
| `glob` | 11.1.0 et 13.0.7 | 14.0.2 | Annulation incomplète d’un parcours de fichiers. [Avis du mainteneur](https://github.com/isaacs/node-glob/security/advisories/GHSA-3g3m-2fjr-6pw4) |
| `minimatch` | 10.2.6 | 11.0.1 | Consommation excessive lors du traitement de certains motifs. [Avis du mainteneur](https://github.com/isaacs/minimatch/security/advisories/GHSA-g3hv-75wg-m249) |
| `zod` | 3.25.76 | 4.6.6 | Validation de collections pouvant épuiser la mémoire. [Avis GHSA-mrhx-c7xc-m3w5](https://github.com/advisories/GHSA-mrhx-c7xc-m3w5) |

Les [overrides npm](https://docs.npmjs.com/files/package.json/#overrides) ciblent les plages vulnérables de `glob` et de `minimatch`, et `zod` sous `@expo/cli`. Les versions dépassent les plages majeures déclarées par certains outils. Les appels Expo de validation de plugin, de génération du schéma de commande et de validation des sorties ont été essayés avec des entrées valides et invalides. `npm audit fix --force` proposait aussi un saut vers Expo 58 et un retour à un plugin TV plus ancien. Les trois corrections ciblées permettent de conserver le couple Expo/RN TV actuel. [Référence Expo SDK 56](https://docs.expo.dev/versions/v56.0.0/)

## Reproduire

Depuis `prototype/` avec Node 24.

```sh
rtk npm ci
rtk npm audit
rtk npm audit --omit=dev
rtk npm run check
rtk npm test
```

La réinstallation propre, les deux audits, TypeScript et les six tests métier sont passés. La génération Expo et l’export Metro ont réussi sur Android mobile, Android TV, iOS et tvOS. Les deux APK Android Release intègrent `armeabi-v7a` et `arm64-v8a`. Leurs cartes source Metro ne contiennent aucun des trois modules corrigés. Les projets Xcode générés ciblent iPhone/iPad (`1,2`) et Apple TV (`3`). La CI macOS reste la preuve du build natif et de l’exécution sur les simulateurs Apple.

Lors de la prochaine mise à jour Expo, retirer chaque override que le paquet parent rend superflu. Après toute modification du lock, reproduire les deux audits, les quatre builds et les parcours TV et mobile avant distribution.
