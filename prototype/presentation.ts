import type {Film} from "./model";

export type Language = "fr" | "en";
export const colors = {paper:"#EDF0ED", night:"#182637", slate:"#33546E", ice:"#BBD9E8"};
export const copy = {
  fr: {
    studio:"par Majoly", slogan:"Moins de recherche, plus de cinéma.", settings:"Réglages", about:"À propos",
    language:"Langue de l’interface", back:"Retour à la fiche", backSettings:"Retour aux réglages", credits:"Crédits",
    watch:"Regarder", open:"Ouvrir Netflix", trailer:"Bande-annonce", next:"Film suivant", undecided:"Indécis",
    seen:"Déjà vu", rejected:"Pas intéressé", confirm:"Valider", cancel:"Annuler", director:"Réalisation",
    unsavedLanguage:"La langue a changé pour cette session. L’enregistrement a échoué.", noSynopsis:"Synopsis indisponible.", rating:"Note",
    ahead:(n:number)=>n+" fiche(s) d’avance", playing:"Vidéo en cours", firstFrame:"Premier rendu vidéo",
    preloaded:"préchargé", onDemand:"à la demande", videoError:"Lecture du clip impossible.",
    catalog:"Catalogue", catalogueUnavailable:"Le catalogue en ligne est indisponible.", externalTrailer:"Bande-annonce sur YouTube", reload:"Relancer TMDB", load:"Charger les films TMDB",
    loading:"Chargement du catalogue…", empty:"Aucun film trouvé.", end:"File épuisée pour ce lot.",
    requested:"Ouverture de Netflix demandée.", unavailable:"Netflix ne peut pas être ouvert sur cet appareil.",
    legacy:"Sauvegarde CinéChoix v1", legacyInfo:"Importez les filtres et les exclusions d’une sauvegarde CinéChoix pour votre prochaine recherche.",
    json:"Sauvegarde JSON", paste:"Coller le JSON CinéChoix v1", restore:"Appliquer la sauvegarde",
    applied:(region:string,films:number,providers:number)=>`Sauvegarde v1 appliquée · ${region} · ${films} films · ${providers} plateformes`,
    invalidBackup:"Sauvegarde illisible. Vérifiez le JSON et le format CinéChoix v1.",
    players:"Lecture vidéo", preload:"Précharger le clip Blender", disablePreload:"Désactiver le préchargement Blender",
    tmdbCredit:"Ce produit utilise l’API TMDB, mais n’est ni approuvé ni certifié par TMDB.",
    blenderCredit:"Image et extrait réencodé de Big Buck Bunny, © 2008 Blender Foundation, sous licence CC BY 3.0.",
    data:"Données et images", videoCredit:"Film de démonstration",
    failed:"Demande impossible. Vérifiez la connexion et réessayez.",
    demo:"Démonstration", synopsis:"Un lapin géant et paisible se retrouve aux prises avec trois rongeurs malicieux.",
    sample:"Fiche fictive pour vérifier le passage au film suivant.", movies:["La ville après minuit","Le dernier départ","Un été en montagne","Les chemins de traverse","Le grand large","Un retour inattendu"],
    testMovie:"Film de test", details:"Détails du film",
  },
  en: {
    studio:"by Majoly", slogan:"Less searching. More watching.", settings:"Settings", about:"About",
    language:"Interface language", back:"Back to film", backSettings:"Back to settings", credits:"Credits",
    watch:"Watch", open:"Open Netflix", trailer:"Trailer", next:"Next movie", undecided:"Undecided",
    seen:"Already seen", rejected:"Not interested", confirm:"Confirm", cancel:"Cancel", director:"Directed by",
    unsavedLanguage:"The language changed for this session. The preference could not be saved.", noSynopsis:"Synopsis unavailable.", rating:"Rating",
    ahead:(n:number)=>n+(n===1?" movie ahead":" movies ahead"), playing:"Video playing", firstFrame:"First video frame",
    preloaded:"preloaded", onDemand:"on demand", videoError:"Unable to play this clip.",
    catalog:"Catalogue", catalogueUnavailable:"The live catalogue is unavailable.", externalTrailer:"Trailer on YouTube", reload:"Retry TMDB", load:"Load movies from TMDB",
    loading:"Loading movies…", empty:"No movies found.", end:"You’ve reached the end of this batch.",
    requested:"Requested to open Netflix.", unavailable:"Netflix could not be opened on this device.",
    legacy:"CinéChoix v1 backup", legacyInfo:"Import the filters and exclusions from a CinéChoix backup for your next search.",
    json:"JSON backup", paste:"Paste CinéChoix v1 JSON", restore:"Apply backup",
    applied:(region:string,films:number,providers:number)=>`Applied v1 backup · ${region} · ${films} movies · ${providers} providers`,
    invalidBackup:"This backup could not be read. Check the JSON and the CinéChoix v1 format.",
    players:"Video playback", preload:"Preload Blender clip", disablePreload:"Disable Blender preloading",
    tmdbCredit:"This product uses the TMDB API but is not endorsed or certified by TMDB.",
    blenderCredit:"Still and re-encoded clip from Big Buck Bunny, © 2008 Blender Foundation, licensed under CC BY 3.0.",
    data:"Data and images", videoCredit:"Demo movie",
    failed:"Request failed. Check your connection and try again.",
    demo:"Demo", synopsis:"A gentle giant rabbit finds himself up against three mischievous rodents.",
    sample:"A fictional movie for testing the transition to the next film.", movies:["The City After Midnight","The Last Departure","Summer in the Mountains","Side Roads","The Open Sea","An Unexpected Return"],
    testMovie:"Test movie", details:"Movie details",
  },
};
export type Copy = typeof copy.fr;
export function demoFilm(film: Film, t: Copy): Film {
  return {...film, title:film.id===1?"Big Buck Bunny":(t.movies[film.id-2] ?? `${t.testMovie} ${film.id}`),
    overview:film.id===1?t.synopsis:t.sample};
}
export function requestError(error:unknown,t:Copy) {
  const value=error instanceof Error?error.message:"";
  if(value==="Catalogue indisponible" || value==="TMDB · HTTP 503")return t.catalogueUnavailable;
  if(/^TMDB · HTTP \d{3}$/.test(value))return value;
  return t.failed;
}

export function trailerFor(film:Film, live:boolean, allowDemo=true) {
  if(allowDemo && !live && film.id===1)return {type:"local"} as const;
  if(live && film.trailer && /^[A-Za-z0-9_-]{11}$/.test(film.trailer))
    return {type:"youtube",url:`https://www.youtube.com/watch?v=${film.trailer}`} as const;
  return null;
}
export function storedLanguage(value:unknown):Language {
  return value==="en"?"en":"fr";
}
