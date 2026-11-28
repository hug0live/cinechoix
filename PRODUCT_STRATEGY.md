# Stratégie produit · Cineligia

**Cineligia**, par **Majoly**, aide à choisir un film sur les plateformes dont on dispose. Son nom associe cinéma à l’idée de choisir, inspirée du latin *eligere*. Slogan international **Less searching. More watching.** La séance commence par quelques propositions lisibles et finit par un choix assumé.

## Proposition et cible

Cineligia s’adresse aux personnes qui hésitent entre plusieurs films au moment de regarder. Sur TV, la fiche est lisible à distance, navigable à la télécommande et utilisable sans perdre le focus au retour d’une bande-annonce. Sur mobile, le même parcours privilégie le toucher, la fiche en portrait et la recherche rapide. La recherche reste disponible lorsqu’un titre est déjà connu. La file en arrière-plan maintient la fluidité sans afficher simultanément des dizaines de propositions.

Le lancement est gratuit et non commercial. L’ensemble du produit disponible est accessible gratuitement, sans achat, abonnement, affiliation rémunérée, paiement, écran Premium ni publicité rémunérée par Majoly. Les publicités éventuellement présentées par le lecteur officiel relèvent de son fournisseur. Les fonctions locales déjà utiles, dont favoris et profils lorsqu’ils sont repris, restent gratuites. [Périmètre gratuit](FEATURES_FREE.md)

Le noyau est internationalisable. Le premier périmètre recommandé est FR et EN dans un petit nombre de territoires dont les offres et droits sont vérifiés. Langue de l’interface, pays du catalogue et langue des vidéos sont des paramètres distincts. Android TV, Google TV, Android mobile/tablette, iPhone et iPad constituent les cibles publiques. tvOS a son critère indépendant. Le Web arrive après la validation de l’usage natif.

## Mesurer la capacité à choisir

| Indicateur | Définition et source |
|---|---|
| Téléchargements, actifs et fréquence | Statistiques natives des stores quand disponibles. Consigner leur définition et la couverture par plateforme. Pour l’usage local, une session démarre au premier écran utilisable et s’arrête après sortie ou inactivité définie. |
| Rétention J1, J7, J30 | Cohortes par date de première utilisation, plateforme et version. Les définitions et seuils de confidentialité des stores restent distincts. |
| Découverte | Nombre de fiches distinctes affichées par session. La mise en cache et les doublons ne comptent pas. |
| Bandes-annonces | Demande de lecture, démarrage confirmé et indisponibilité, comptés séparément lorsque le lecteur l’autorise. Une WebView ouverte ne constitue pas une lecture. |
| Films sélectionnés | Action Regarder ou sélection explicite d’un titre. Ouverture, arrivée sur la fiche partenaire et visionnage réel sont des faits distincts. |
| Temps pour choisir | Délai en premier plan entre fiche utilisable initiale et sélection explicite. Publier médiane, p90 et proportion de sessions sans sélection pour éviter de masquer les abandons. Comparer à un parcours sans aide sur le même équipement pendant les essais. |
| Satisfaction | Question volontaire après une session de test et entretiens courts. Relever les causes de refus et les obstacles à la navigation. |
| Qualité | Taux de crash et ANR via Android vitals et diagnostics Apple. Latence fiche/lecteur, PSS et transitions mesurés pendant les essais, par modèle, version et conditions. |

Démarrer avec données des stores, protocoles de test et compteurs locaux consultables ou partageables volontairement sous forme agrégée. Aucun export automatique pour le MVP. Si l’usage justifie une collecte centralisée plus tard, documenter sa base légale et son consentement selon le cas, les finalités, les rétentions et l’effacement. Les mesures de produit ne nécessitent ni historique titre par titre, ni identifiant publicitaire, ni profilage inter-applications. [Rétention Apple](https://developer.apple.com/help/app-store-connect-analytics/engagement/app-retention) · [Qualité et audience Google Play](https://support.google.com/googleplay/android-developer/answer/10770882)

La validation se joue d’abord sur la vitesse de choix, la satisfaction et le retour volontaire sur plusieurs semaines. L’exploration d’une offre ultérieure reste documentaire et dépend d’une preuve d’usage et de droits compatibles. [Feuille de route](ROADMAP.md) · [Exploration Cineligia Plus](FEATURES_PREMIUM_ROADMAP.md)
