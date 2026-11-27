# Validation de CinéChoix 2.0

Les APK de test gardent des identifiants distincts et une signature de test.
La Philips utilise Android 11 (API 30) avec `armeabi-v7a`. Garder son Java
installé. L’iPhone, l’iPad, Android TV/Google TV et Android mobile/tablette
constituent le périmètre public. Le build tvOS reste vérifié en CI.

## Exécuter sur le matériel

Se placer dans `prototype/`. Utiliser les numéros affichés par ADB plutôt qu’un
appareil sélectionné par défaut, et attendre que la TV soit disponible.

```bash
rtk adb devices -l
rtk adb -s SERIAL_TV install -r artifacts/phase3/cinechoix-prototype-tv-arm.apk
rtk adb -s SERIAL_PHONE install -r artifacts/phase3/cinechoix-prototype-mobile-arm.apk
rtk python3 benchmark-android.py SERIAL_TV --runs 5
rtk python3 benchmark-android.py SERIAL_PHONE --prototype fr.cinechoix.prototype --runs 5
rtk python3 smoke-android.py SERIAL_TV tv artifacts/phase3/tv --physical --soak-seconds 1800
rtk python3 smoke-android.py SERIAL_PHONE mobile artifacts/phase3/mobile --physical --soak-seconds 1800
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

Le prototype affiche le temps entre la demande d’ouverture et le premier
événement officiel `PLAYING`. Il compte les échanges WebView et IFrame. Il
ne mesure pas le premier pixel physique. Répéter dix fois par condition et
noter séparément erreurs, demande de connexion, publicité ou autoplay
bloqué. Sur le même clip, employer la capture optique pour comparer Java et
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
adapter les paquets au téléphone. Le prototype comporte un bouton d’ouverture de Netflix,
tandis que l’intégration multi-fournisseur et la sélection par film restent
dans la matrice de port.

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
