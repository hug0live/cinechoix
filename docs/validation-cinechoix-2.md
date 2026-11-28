# Validation de CinéChoix 2.0

Les APK de test gardent des identifiants distincts et une signature de test.
La Philips utilise Android 11 (API 30) avec `armeabi-v7a`. Garder son Java
installé. L’iPhone, l’iPad, Android TV/Google TV et Android mobile/tablette
constituent le périmètre public. Le build tvOS reste vérifié en CI.

## Exécuter sur le matériel

Se placer dans `prototype/`. Relever les numéros d’appareil dans ADB et
attendre que la TV soit disponible. Les APK de la révision `f0def29`
sont dans `artifacts/phase3/latest/`. La première séance physique utilise
les APK de `880d6dd` et le même chemin lecteur sur Android.

```bash
rtk adb devices -l
rtk adb -s SERIAL_TV install -r artifacts/phase3/latest/cinechoix-prototype-tv-arm.apk
rtk adb -s SERIAL_PHONE install -r artifacts/phase3/latest/cinechoix-prototype-mobile-arm.apk
rtk python3 benchmark-android.py SERIAL_TV --runs 5
rtk python3 benchmark-android.py SERIAL_PHONE --prototype fr.cinechoix.prototype --runs 5
rtk python3 smoke-android.py SERIAL_TV tv artifacts/phase3/tv --physical --soak-seconds 1800
rtk python3 smoke-android.py SERIAL_PHONE mobile artifacts/phase3/mobile --physical --soak-seconds 1800
rtk python3 smoke-android.py SERIAL_PHONE mobile artifacts/phase3/youtube --physical --youtube-trials 10
```

### Comparaison contrôlée

Le script de démarrage alterne cinq lancements à froid par version. Il relève
le premier affichage Android et le PSS après cinq secondes. Java peut commencer
sur le sélecteur de profils alors que RN affiche une fixture. Consigner cette
mesure séparément du temps de démarrage jusqu’à la première fiche interactive.

Pour le test de contenu, préparer un profil de test et les mêmes paramètres
TMDB, pays, filtres, réseau, définition et fréquence. Noter les identifiants TMDB
et YouTube des films dans chaque client. Si l’ordre diffère, retenir les paires
observées avec les mêmes identifiants et exclure les autres de la comparaison.
Alterner Java et RN, séparer le cache froid du cache chaud et éviter de
forcer l’arrêt d’un autre service sur la TV. À terme, fournir au Java de test
et au domaine TypeScript le même catalogue d’entrée et la même file, sans
remplacer l’application Java installée.

La sonde de stabilité vérifie 50 titres distincts dans l’ordre et la
reconstitution des cinq fiches après chaque changement. Elle relève le PSS et
le PID initialement, tous les cinq changements et à la fin. Une hausse constante
après stabilisation mérite une deuxième série, puis un profilage du tas et des
processus du lecteur. Le PSS seul ne prouve pas une fuite. Ajouter navigation,
lecture et retour, mise en arrière-plan et reprise au parcours manuel sur
chaque appareil. Garder les captures, mesures et logs locaux.
[Mesures Android via dumpsys](https://developer.android.com/tools/dumpsys).

Pour comparer la fluidité, enregistrer `adb shell dumpsys gfxinfo PAQUET
framestats` après remise à zéro et le même nombre de transitions. Mesurer
séparément le délai physique **touche → nouveau titre visible** avec une
caméra à 120 ou 240 ips filmant une référence d’entrée synchronisée et l’écran.
Ne pas déduire ce délai du percentile de rendu ou d’un sondage UIAutomator.

### Lecteur et applications externes

Le prototype Android affiche le temps entre la demande d’ouverture et le premier
événement officiel `PLAYING`. Il compte les échanges WebView et IFrame. Il
ne mesure pas le premier pixel physique. Répéter dix fois par condition et
noter séparément erreurs, demande de connexion, publicité ou autoplay
bloqué. La sonde Android relève aussi le PSS et le nombre de WebView
trois secondes après chaque fermeture. Sur le même clip, employer la capture optique pour comparer Java et
RN jusqu’au premier pixel. Le lecteur s’ouvre sur action utilisateur, reste
visible et conserve ses commandes. Aucun flux YouTube n’est téléchargé ou
préchargé par l’application.
[Événements de l’API YouTube](https://developers.google.com/youtube/iframe_api_reference) ·
[Règles d’intégration YouTube](https://developers.google.com/youtube/terms/required-minimum-functionality).

Pour Prime Video, vérifier d’abord l’accueil, puis un lien `/detail/…` dont
l’identifiant est vérifié sur Prime Video, avec l’origine `app.primevideo.com`
et le paquet TV `com.amazon.amazonvideo.livingroom`. Consigner le paquet
au premier plan, l’arrivée sur la fiche du titre, une éventuelle demande de
connexion et la lecture comme quatre observations distinctes. Refaire pour
Netflix et les autres fournisseurs installés. Pour tester Android mobile,
adapter les paquets au téléphone. Le prototype comporte un bouton d’ouverture de Netflix. La matrice de port
couvre l’intégration multi-fournisseur et la sélection par film.

### Restauration Drive

```bash
rtk node --experimental-strip-types probe-integrations.ts drive FICHIER_CLIENT_OAUTH_LOCAL
```

La sonde affiche un code à saisir sur le site Google. Après consentement, elle
échange le code, liste les fichiers de sauvegarde et lit le plus récent. Elle
affiche uniquement des compteurs et la présence éventuelle du jeton TMDB.
La vérification de mise en production exige aussi de restaurer la bonne
sauvegarde dans un profil vierge, retrouver les filtres et avis puis lancer
un appel TMDB. Vérifier avec le même projet OAuth que les fichiers Java et
leurs métadonnées sont visibles. Les identifiants, secrets et sauvegardes
restent locaux.

## Résultats observés

| Essai | Statut | Preuve ou limite |
|---|---|---|
| Installation Philips ARM 32 bits | Réussi | ADB a installé l’APK Release de `880d6dd`. Les paquets `fr.cinechoix` et `fr.cinechoix.prototype.tv` coexistent. L’installation a réussi en veille, puis le prototype a démarré quand la TV était disponible. |
| Installation smartphone physique | Non exécuté | Aucun téléphone physique n’était connecté à ADB. L’APK Release est fourni avec les deux ABI ARM. |
| Comparaison Java/RN à contenu identique sur matériel | Non exécuté | Aucun parcours interactif n’a été exécuté sur la Philips en veille. Les chiffres de phase 2 restent ceux d’émulateurs sur des écrans initiaux différents. |
| Latence YouTube officielle Android mobile | Réussi sur émulateur | Dix lectures du même clip. Premier essai 10 915 ms. Neuf essais suivants entre 1 518 ms et 4 256 ms, médiane 2 114 ms. Mesure de demande → événement `PLAYING`. Mesure optique et téléphone physique à faire. |
| Prime Video sur Philips | Partiel | Le lien ciblé a ouvert Prime Video en 942 ms selon `am start -W`. Le paquet Prime était au premier plan après 9 secondes. Le titre n’était pas visible dans l’arbre d’accessibilité. [Film utilisé](https://www.primevideo.com/detail/0L8V88NU7CFYRKM857QDN2O5B4) |
| Google Drive | Partiel | Le service a émis un code d’appareil. Le dernier code a expiré avant l’obtention d’un jeton. La lecture et la restauration d’une sauvegarde Drive réelle restent à vérifier. |
| Dépendances | Réussi | Audit npm passé de 13 alertes à zéro. Les deux APK ARM ont compilé avec les overrides, ainsi que les deux cibles Apple sur macOS. [Détail](npm-cinechoix-2.md) |
| XCTest et lecteur local Apple | Réussi | Les parcours iPhone et tvOS passent sur deux révisions après suppression du double lancement par `simctl` puis XCTest. Sur la dernière révision, le clip local atteint la première image en 1 087 ms sur iPhone et 1 092 ms sur tvOS. [Dernière CI macOS](https://github.com/hug0live/cinechoix/actions/runs/46131320764) |
| Lecture YouTube officielle sur iOS | Partiel | Ouverture de la WebView et retour vérifiés en CI. Le lecteur avec événements est resté blanc. Le lecteur intégré direct de la dernière révision affiche la demande de connexion YouTube sur le simulateur distant. Lecture et latence restent à vérifier sur iPhone et iPad physiques. [Documentation WebView](https://github.com/react-native-webview/react-native-webview/blob/master/docs/Reference.md#source) |
| Endurance de l’émulateur Android TV | Réussi | 50 titres et cinq fiches d’avance vérifiés avec le même PID. 1 802 secondes cumulées sur l’horloge monotone, avec une suspension du PC entre deux points. PSS de départ 79 425 Kio, PSS final 78 845 Kio. |
| Endurance de la Philips | En cours | Parcours de 30 minutes et 50 changements sur la TV physique lancé le 28 novembre. |
