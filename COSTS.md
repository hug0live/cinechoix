# Coûts d’exploitation · Cineligia

Estimations au 28 novembre 2026, en USD hors taxes pour les services cotés en USD. Aucun achat ni compte payant engagé. Les coûts de développement, de support, d’appareils et de conseil juridique, ainsi que le prix du domaine, dépendent des choix futurs. Les quotas et droits sont à confirmer avant diffusion.

## Hypothèses et charge mensuelle

Un utilisateur actif réalise quatre sessions par mois, huit fiches affichées par session et une moyenne de deux appels découverte/recherche et huit requêtes de détail par session, après cache. Une fiche affiche en moyenne 1,5 image à 120 ko. Une session lance 1,5 vidéo de 90 secondes à 2 Mbit/s. On compte 30 jours par mois et des unités décimales. Le préchargement, les erreurs, le nombre de recherches et les offres peuvent augmenter les requêtes, tandis que les caches et formats adaptés réduisent les transferts. Le modèle double le trafic comme test de sensibilité.

| Actifs mensuels | Sessions | Requêtes catalogue | Moyenne / jour | Images TMDB | Vidéo fournisseur |
|---:|---:|---:|---:|---:|---:|
| 100 | 400 | 4 000 | 133 | 0,58 Go | 13,5 Go |
| 1 000 | 4 000 | 40 000 | 1 333 | 5,76 Go | 135 Go |
| 10 000 | 40 000 | 400 000 | 13 333 | 57,6 Go | 1 350 Go |
| 100 000 | 400 000 | 4 000 000 | 133 333 | 576 Go | 13 500 Go |

Les images et vidéos circulent entre appareils et fournisseurs lorsque leurs conditions l’autorisent. Elles ne transitent pas par l’infrastructure de Majoly. Les appels catalogue sont estimés avant cache partagé et sans API YouTube Data, l’application utilise des références de bande-annonces déjà fournies par le catalogue. Le service développeur TMDB peut rester gratuit pour un usage non commercial autorisé et attribué. Ses limites sont indicatives, autour de 40 requêtes/s. À 100 000 actifs, le modèle représente 1,54 requête/s en moyenne et environ 31 requêtes/s pour un pic 20 fois plus élevé. Doubler la charge dépasse ce repère en pointe. Mettre en place des plafonds, déduplication, temporisation avec aléa et dégradation catalogue, et obtenir confirmation de l’usage et des limites. [FAQ TMDB](https://developer.themoviedb.org/docs/faq) · [Limitation TMDB](https://developer.themoviedb.org/docs/rate-limiting)

## Budget d’exploitation par scénario

| Actifs mensuels | Accès direct autorisé, stockage local et site statique | Relais catalogue minimal, si requis | Sync future indicative, hors API et identité | IA future illustrative |
|---:|---|---|---|---:|
| 100 | 0 $/mois de service Majoly conditionnel | 0 $ si limites gratuites | 0,01 Go | 2 $/mois |
| 1 000 | 0 $/mois conditionnel | 0 $ si limites gratuites | 0,1 Go | 20 $/mois |
| 10 000 | 0 $/mois conditionnel | 0 $ si limites gratuites et absorption des pointes | 1 Go | 200 $/mois |
| 100 000 | 0 $/mois conditionnel à la capacité et à l’autorisation des fournisseurs | Environ 5 $/mois si un plan était autorisé, sinon le quota gratuit moyen est dépassé | 10 Go, limite de l’exemple de stockage gratuit avant rétention supplémentaire | 2 000 $/mois |

- **Relais de métadonnées.** Le relais de phase 4 cible Workers Free pour les essais sous réserve des conditions TMDB. Le plafond du gratuit rend le service indisponible à saturation. Aucun basculement payant prévu. Gratuit sous 100 000 requêtes/jour et 10 ms de CPU par appel. L’offre Standard à 5 $ inclut 10 millions d’appels et 30 millions de ms CPU. À 4 millions d’appels et 5 ms par appel, la charge estimée est 20 millions de ms CPU. À 8 millions et 5 ms, le même calcul donne environ 5,20 $/mois, hors autres produits et journaux. Les pics journaliers peuvent épuiser le gratuit plus tôt. Un mode zéro dépense doit borner la charge ou différer une expansion. Les autorisations TMDB priment sur le coût. [Tarifs Workers](https://developers.cloudflare.com/workers/platform/pricing/)
- **Stockage.** Hypothèse de 100 ko par actif avec huit lectures et quatre écritures mensuelles, soit 0,8 M lectures et 0,4 M écritures à 100 000 actifs. Illustration en R2 Standard avec 10 Go-mois, 1 M écritures de classe A et 10 M lectures de classe B inclus. Comptes inactifs, historique de versions, sauvegardes, identité, traitement, accès et conflits augmentent le coût. Le MVP utilise le stockage du terminal. Drive éventuel utilise le stockage du compte utilisateur. Le palier Standard de l’API REST a des quotas et un écrêtage, avec changement Scaled annoncé pour avril 2027. [R2](https://developers.cloudflare.com/r2/pricing/) · [Quotas Drive REST](https://developers.google.com/workspace/drive/api/guides/quotas)
- **IA éventuelle.** Sensibilité purement hypothétique à deux recommandations distantes par actif et à 0,01 $ par appel, sans fournisseur choisi ni engagement. Aucun coût IA pour le classement local du MVP.
- **Site et CI.** Un site statique simple est compatible avec une offre gratuite sous ses limites. Les runners standard GitHub hébergés sont gratuits pour les dépôts publics. Suivre les quotas, l’accès macOS et la rétention d’artefacts. Le domaine, son renouvellement et les services de support ne sont pas inclus. [Pages statiques](https://developers.cloudflare.com/pages/functions/pricing/) · [Facturation GitHub Actions](https://docs.github.com/en/billing/concepts/product-billing/github-actions/)
- **Distribution.** Play Console indique 25 $ à l’inscription. Apple Developer Program indique 99 $/an, tarif régional éventuel. Si aucun compte adapté n’existe, prévoir environ 124 $ la première année hors domaine, tests et taxes, puis 99 $/an avant frais annexes. Ces montants sont distincts de l’infrastructure mensuelle et n’autorisent aucun achat. [Google Play](https://support.google.com/googleplay/android-developer/answer/6112435) · [Apple Developer](https://developer.apple.com/help/account/membership/program-enrollment/)

Les licences commerciales TMDB, données de disponibilité partenaires et autorisations de bandes-annonces sont sur devis ou décision fournisseur. Elles ne figurent pas dans le budget gratuit. À chaque doublement durable du trafic, comparer la charge réelle au modèle, puis ajuster les quotas et le périmètre avant une dépense. [Contrats et droits](THIRD_PARTY_LICENSES.md)
