# Sauvegardes historiques et jetons TMDB

## Périmètre constaté

Le Java appelait `Backup.encodeDrive` avec le jeton TMDB du profil lors d’une sauvegarde manuelle, ou après l’enregistrement d’un jeton si le profil était connecté à Drive. Le champ `tmdbToken` figurait en clair dans ce JSON. Un fichier restait soumis aux droits du Drive et aux partages du compte. La présence possible d’un jeton dans une archive établit un risque d’exposition, sans démontrer un accès non autorisé. L’export local standard excluait déjà ce champ. Les jetons Google du device flow n’étaient pas sérialisés par cet encodeur.

Le prototype savait lire le champ historique et pouvait l’appliquer au catalogue en mémoire après import. Drive dans le prototype reste une sonde de code d’appareil et de listing, sans écriture.

## Correction

- L’encodeur Java produit un seul format v1 avec marqueur `fr.cinechoix`, filtres et historique. Le client Drive relit et reconstruit le document à partir de ces champs avant l’envoi. Cela écarte aussi les propriétés supplémentaires d’un JSON historique fourni au client.
- Les deux lecteurs Java et TypeScript gardent la compatibilité avec les archives v1 contenant `tmdbToken`. Ils ignorent ce champ, et la restauration préserve la configuration locale. Un utilisateur sans jeton local pourra le saisir après restauration. Les profils, métadonnées Drive, signatures, identifiants et clients OAuth existants restent en place.
- La sauvegarde automatique du Java peut encore enregistrer critères et historique lorsque le profil est déjà connecté et que le jeton local est configuré. L’authentification Google reste dans la requête Google et dans la session, séparée du JSON.
- La notice Drive et le README décrivent désormais la différence entre les nouveaux fichiers et les archives. Les builds standard sont générés sans fichier OAuth privé. L’injection historique de configuration dans les builds Java locaux reste un point à isoler avant diffusion publique.

## Archives et rotation

Le correctif ne lit ni ne supprime des archives de comptes réels. Un utilisateur ayant partagé un fichier, transféré son contenu hors de son Drive ou constaté un accès inattendu doit renouveler ou révoquer le jeton TMDB concerné avec TMDB, révoquer l’ancien accès et saisir le nouveau jeton sur ses appareils. Pour ses anciens fichiers, il peut créer et vérifier une nouvelle sauvegarde, contrôler les partages et traiter ensuite les anciens fichiers et copies selon ses besoins. En l’absence de partage ou de signe d’accès, vérifier les droits et envisager une rotation si la provenance des copies est incertaine. Aucun renouvellement n’est automatisé dans cette branche. La révocation Google n’est pertinente que si le compte ou son autorisation Google est aussi compromis.

[Résultats des tests et captures](PHASE2_REBRANDING.md).
