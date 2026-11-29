import {importBackup, type Criteria} from "./profiles.ts";

export type Film = {id: number; title: string; overview: string; release_date: string; vote_average: number;
  poster_path?: string; backdrop_path?: string; runtime?: number; director?: string; trailer?: string;
  genre_ids?: number[]; original_language?: string};
export function restoreBackup(input: string) {
  const {criteria, history} = importBackup(input);
  const excluded = new Set(history.entries.filter(entry => entry.liked || entry.status !== "").map(entry => entry.id));
  return {...criteria, filmCount: history.entries.length, excluded};
}

export function readBackup(input: string) {
  const data=restoreBackup(input);
  return {region:data.region,platforms:data.providers.length,films:data.filmCount};
}

export function discoverRoute(data?: Criteria, language:"fr"|"en"="fr") {
  const query=new URLSearchParams({language:language==="fr"?"fr-FR":"en-US",include_adult:"false",sort_by:"popularity.desc"});
  if(data){
    const providers=data.providers.filter(id=>id>0);
    if(providers.length){
      query.set("watch_region",data.region);query.set("with_watch_providers",providers.join("|"));
      query.set("with_watch_monetization_types","flatrate|free");
    }
    if(data.genres.length)query.set("with_genres",data.genres.join("|"));
    if(data.runtime>0)query.set("with_runtime.lte",String(data.runtime));
    if(data.minYear>0)query.set("primary_release_date.gte",`${data.minYear}-01-01`);
    if(data.maxYear>0)query.set("primary_release_date.lte",`${data.maxYear}-12-31`);
  }
  return `discover/movie?${query}`;
}

export const image = (path?: string, width = "w780") =>
  path && /^\/[\w.-]+$/.test(path) ? `https://image.tmdb.org/t/p/${width}${path}` : undefined;

export function catalogueEndpoint(value: string | undefined) {
  try {
    const url = new URL(value ?? "");
    if (url.protocol === "https:" && !url.username && !url.password && !url.search && !url.hash && url.pathname === "/")
      return url.origin;
  } catch {}
  return undefined;
}

export async function tmdb(endpoint: string, route: string, signal: AbortSignal) {
  const response = await fetch(`${endpoint}/${route}`, {signal});
  if (!response.ok) throw new Error(`TMDB · HTTP ${response.status}`);
  return response.json();
}

export async function details(endpoint: string, film: Film, signal: AbortSignal, language:"fr"|"en"="fr"): Promise<Film> {
  const original = film.original_language;
  const languages = [...new Set([language,original && /^[a-z]{2}$/.test(original) ? original : "en","fr","en"])];
  const result = await tmdb(endpoint, `movie/${film.id}?language=${language==="fr"?"fr-FR":"en-US"}&append_to_response=credits,videos&include_video_language=${languages.join(",")}`, signal);
  const videos = (Array.isArray(result.videos?.results) ? result.videos.results : []).filter((video: {site?:unknown;type?:unknown;official?:unknown;key?:unknown;iso_639_1?:unknown}) =>
    video?.site === "YouTube" && video.type === "Trailer" && video.official === true &&
    typeof video.key === "string" && /^[\w-]{11}$/.test(video.key));
  const trailer = languages.map(code=>videos.find((video: {iso_639_1?:unknown})=>video.iso_639_1===code)).find(Boolean) ?? videos[0];
  return {...film, ...result, director: result.credits?.crew?.find((person: {job: string}) => person.job === "Director")?.name,
    trailer: trailer?.key};
}

export function mergeQueue(active: Film[], incoming: Film[]) {
  const films = new Map(active.map(film => [film.id, film]));
  incoming.forEach(film => { if (!films.has(film.id)) films.set(film.id, film); });
  return [...films.values()];
}

export async function driveProbe(token: string) {
  const url = new URL("https://www.googleapis.com/drive/v3/files");
  url.searchParams.set("q", `trashed=false and appProperties has { key='cinechoixBackup' and value='1' }`);
  url.searchParams.set("fields", "files(id),nextPageToken");
  const response = await fetch(url.toString(), {headers: {Authorization: `Bearer ${token}`}});
  if (!response.ok) throw new Error(`Drive · HTTP ${response.status}`);
  const result = await response.json();
  return result.files?.length ?? 0;
}

export async function driveDeviceCode(clientId: string) {
  if (!/^[0-9]+-[\w-]+\.apps\.googleusercontent\.com$/.test(clientId)) throw new Error("ID client OAuth Google attendu");
  const response = await fetch("https://oauth2.googleapis.com/device/code", {
    method:"POST", headers:{"Content-Type":"application/x-www-form-urlencoded"},
    signal:AbortSignal.timeout(15000), redirect:"error",
    body:new URLSearchParams({client_id:clientId,scope:"https://www.googleapis.com/auth/drive.file"}).toString()
  });
  if (!response.ok) throw new Error(`Google OAuth · HTTP ${response.status}`);
  const result = await response.json();
  const url = new URL(String(result.verification_url));
  if (url.protocol!=="https:" || !["google.com","www.google.com","accounts.google.com"].includes(url.hostname))
    throw new Error("Adresse Google inattendue");
  return {url:url.toString(),userCode:String(result.user_code),deviceCode:String(result.device_code),
    interval:Number(result.interval)||5,expiresIn:Number(result.expires_in)};
}
