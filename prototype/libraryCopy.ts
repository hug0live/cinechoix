const fr = {
  search:"Recherche", searchHint:"Titre du film", submit:"Rechercher", searching:"Recherche en cours…",
  favorites:"Favoris", add:"Ajouter aux favoris", remove:"Retirer des favoris", noFavorites:"Ajoutez un film depuis sa fiche.",
  profiles:"Profils et critères", profileName:"Nom du nouveau profil", addProfile:"Créer le profil", family:"Famille",
  addProfileAction:"Ajouter un profil", renameProfile:"Renommer le profil", newName:"Nom du profil", locked:"PIN requis",
  chooseProfile:"Choisir un profil", badProfileName:"Choisissez un nom de profil unique, sur une seule ligne.",
  managePin:"Gérer le PIN du profil", currentPin:"PIN actuel", newPin:"Nouveau PIN à quatre chiffres",
  confirmPin:"Confirmer le nouveau PIN", removePin:"Supprimer le PIN", badPin:"PIN incorrect.", erasePinDigit:"Effacer un chiffre",
  pinMismatch:"Saisissez deux fois le même PIN à quatre chiffres.", pinSaved:"Protection du profil mise à jour.",
  criteria:"Critères du profil", region:"Pays (code à deux lettres)", runtime:"Durée maximale (min, 0 = sans limite)",
  minYear:"À partir de l’année (0 = sans limite)", maxYear:"Jusqu’à l’année (0 = sans limite)",
  platforms:"Plateformes", genres:"Genres", save:"Enregistrer les critères", saved:"Critères enregistrés.",
  savePlatforms:"Enregistrer les plateformes", platformsHint:"Sans sélection, toutes les plateformes disponibles sont affichées.",
  noSelectedOffer:"Indisponible sur vos plateformes.",
  tvPlatforms:"Plateformes de streaming", tvCriteria:"Préférences et critères", tvProfiles:"Profils et PIN",
  tvBackup:"Sauvegarde et restauration", tvActions:"Actions du film", tvActionHint:"Menu / OK long · Actions",
  readSynopsis:"Lire le synopsis", backActions:"Retour aux actions",
  badCriteria:"Vérifiez les critères saisis.", pending:"Préparation du profil…", diskError:"Les données locales sont inaccessibles.",
  retry:"Réessayer", importTitle:"Remplacer les données du profil ?", importBody:"Les critères et l’historique actuels seront remplacés.",
  saveArchive:"Enregistrer le fichier JSON", archiveSaved:"Fichier de sauvegarde enregistré.",
  chooseFile:"Ouvrir un fichier JSON", share:"Partager le JSON", exportJson:"Afficher le JSON de sauvegarde",
  exportError:"Impossible de préparer la sauvegarde.", undo:"Annuler le dernier classement", undone:"Classement annulé.",
  like:"Aimé", dislike:"Pas aimé", neutral:"Pas d’avis", returnDiscovery:"Revenir à la découverte",
  offer:"Voir les offres", checkingOffer:"Recherche des offres…", noOffer:"Aucune offre indiquée pour ce pays.",
  source:"Disponibilités fournies par JustWatch via TMDB.", demoWatch:"Voir le film Blender",
  trailerUnavailable:"Impossible d’ouvrir la bande-annonce sur cet appareil.",
  externalVideoInfo:"Les bandes-annonces s’ouvrent sur YouTube, qui peut diffuser ses propres annonces.",
};
const en: typeof fr = {
  search:"Search", searchHint:"Movie title", submit:"Search movies", searching:"Searching…",
  favorites:"Favorites", add:"Add to favorites", remove:"Remove from favorites", noFavorites:"Add a movie from its details screen.",
  profiles:"Profiles and filters", profileName:"New profile name", addProfile:"Create profile", family:"Family",
  addProfileAction:"Add profile", renameProfile:"Rename profile", newName:"Profile name", locked:"PIN required",
  chooseProfile:"Choose a profile", badProfileName:"Choose a unique profile name on one line.",
  managePin:"Manage profile PIN", currentPin:"Current PIN", newPin:"New four-digit PIN",
  confirmPin:"Confirm new PIN", removePin:"Remove PIN", badPin:"Incorrect PIN.", erasePinDigit:"Erase a digit",
  pinMismatch:"Enter the same four-digit PIN twice.", pinSaved:"Profile protection updated.",
  criteria:"Profile filters", region:"Country (two-letter code)", runtime:"Maximum length (min, 0 = unlimited)",
  minYear:"From year (0 = unlimited)", maxYear:"To year (0 = unlimited)",
  platforms:"Streaming services", genres:"Genres", save:"Save filters", saved:"Filters saved.",
  savePlatforms:"Save streaming services", platformsHint:"With no selection, all available services are shown.",
  noSelectedOffer:"Unavailable on your streaming services.",
  tvPlatforms:"Streaming services", tvCriteria:"Preferences and filters", tvProfiles:"Profiles and PIN",
  tvBackup:"Backup and restore", tvActions:"Film actions", tvActionHint:"Menu / hold OK · Actions",
  readSynopsis:"Read synopsis", backActions:"Back to actions",
  badCriteria:"Check the filters you entered.", pending:"Loading profile…", diskError:"Local data is unavailable.",
  retry:"Try again", importTitle:"Replace this profile’s data?", importBody:"This replaces the current filters and history.",
  saveArchive:"Save JSON backup", archiveSaved:"Backup file saved.",
  chooseFile:"Open a JSON file", share:"Share JSON", exportJson:"Show backup JSON",
  exportError:"Could not prepare the backup.", undo:"Undo last rating", undone:"Rating undone.",
  like:"Liked it", dislike:"Disliked it", neutral:"No opinion", returnDiscovery:"Back to discovery",
  offer:"See streaming offers", checkingOffer:"Checking availability…", noOffer:"No offer was found for this country.",
  source:"Availability provided by JustWatch via TMDB.", demoWatch:"Watch the Blender film",
  trailerUnavailable:"Unable to open the trailer on this device.",
  externalVideoInfo:"Trailers open on YouTube, which may show its own ads.",
};
export const libraryCopy = {fr, en};

export const services = [
  [8,"Netflix",1796],[119,"Prime Video",9,2100],[381,"Canal+"],[337,"Disney+"],[1899,"HBO Max"],
  [147,"M6+"],[531,"Paramount+",2303],[350,"Apple TV"],[234,"Arte"],[2670,"Novo19"],
] as const;

export function serviceGroup(provider:number) {
  return services.find(([id,,...aliases])=>id===provider || aliases.some(alias=>alias===provider));
}

export function providerIds(selected:readonly number[]) {
  return [...new Set(selected.flatMap(provider=>{
    const group=serviceGroup(provider);
    if(!group)return [provider];
    const [id,,...aliases]=group;
    return [id,...aliases];
  }))];
}

export const categories = [
  [28,"Action","Action"],[12,"Aventure","Adventure"],[16,"Animation","Animation"],[35,"Comédie","Comedy"],
  [80,"Crime","Crime"],[99,"Documentaire","Documentary"],[18,"Drame","Drama"],[10751,"Famille","Family"],
  [14,"Fantastique","Fantasy"],[36,"Histoire","History"],[27,"Horreur","Horror"],[10402,"Musique","Music"],
  [9648,"Mystère","Mystery"],[10749,"Romance","Romance"],[878,"Science-fiction","Science fiction"],
  [53,"Thriller","Thriller"],[10752,"Guerre","War"],[37,"Western","Western"],
] as const;
