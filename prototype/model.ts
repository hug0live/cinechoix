export type Film = {id: number; title: string; overview: string; release_date: string; vote_average: number;
  poster_path?: string; backdrop_path?: string; runtime?: number; director?: string; trailer?: string};
const record = (value: unknown): value is Record<string, unknown> =>
  typeof value === "object" && value !== null && !Array.isArray(value);
const ids = (value: unknown) => Array.isArray(value) && value.every(x => Number.isInteger(x));
export function restoreBackup(input: string) {
  if (input.length > 2 * 1024 * 1024) throw new Error("Sauvegarde trop volumineuse");
  const x: unknown = JSON.parse(input);
  if (!record(x) || x.app !== "fr.cinechoix" || x.version !== 1 || !record(x.filters) || !record(x.history))
    throw new Error("Format CinéChoix v1 attendu");
  const {filters, history} = x;
  if (typeof filters.region !== "string" || !/^[A-Z]{2}$/.test(filters.region) ||
      !ids(filters.providers) || !ids(filters.genres) ||
      ![filters.runtime, filters.minYear, filters.maxYear].every(Number.isInteger) ||
      !Array.isArray(history.entries) || !Number.isInteger(history.undoId))
    throw new Error("Filtres ou historique invalides");
  const seen = new Set<number>();
  const excluded = new Set<number>();
  for (const item of history.entries) {
    if (!record(item) || typeof item.id !== "number" || !Number.isInteger(item.id) || item.id <= 0 ||
        seen.has(item.id) || typeof item.title !== "string" || typeof item.liked !== "boolean" ||
        !["", "seen", "rejected"].includes(String(item.status))) throw new Error("Entrée invalide");
    seen.add(item.id);
    if(item.liked || item.status==="seen" || item.status==="rejected")excluded.add(item.id);
  }
  const token = typeof x.tmdbToken==="string" && /^[A-Za-z0-9._-]+$/.test(x.tmdbToken) ? x.tmdbToken : undefined;
  return {region: filters.region, providers: filters.providers as number[], genres: filters.genres as number[],
    runtime: filters.runtime as number, minYear: filters.minYear as number, maxYear: filters.maxYear as number,
    filmCount:seen.size,excluded, token};
}

export function readBackup(input: string) {
  const data=restoreBackup(input);
  return {region:data.region,platforms:data.providers.length,films:data.filmCount};
}

export function discoverRoute(data?: ReturnType<typeof restoreBackup>) {
  const query=new URLSearchParams({language:"fr-FR",include_adult:"false",sort_by:"popularity.desc"});
  if(data){
    const providers=data.providers.filter(id=>id>0);
    if(providers.length){query.set("watch_region",data.region);query.set("with_watch_providers",providers.join("|"));}
    if(data.genres.length)query.set("with_genres",data.genres.join("|"));
    if(data.runtime>0)query.set("with_runtime.lte",String(data.runtime));
    if(data.minYear>0)query.set("primary_release_date.gte",`${data.minYear}-01-01`);
    if(data.maxYear>0)query.set("primary_release_date.lte",`${data.maxYear}-12-31`);
  }
  return `discover/movie?${query}`;
}

export const image = (path?: string, width = "w780") =>
  path && /^\/[\w.-]+$/.test(path) ? `https://image.tmdb.org/t/p/${width}${path}` : undefined;

export async function tmdb(token: string, route: string, signal: AbortSignal) {
  if (!/^[A-Za-z0-9._-]+$/.test(token)) throw new Error("Jeton TMDB invalide");
  const response = await fetch(`https://api.themoviedb.org/3/${route}`, {
    headers: {Authorization: `Bearer ${token}`}, signal
  });
  if (!response.ok) throw new Error(`TMDB · HTTP ${response.status}`);
  return response.json();
}

export async function details(token: string, film: Film, signal: AbortSignal): Promise<Film> {
  const result = await tmdb(token, `movie/${film.id}?language=fr-FR&append_to_response=credits,videos&include_video_language=fr,en`, signal);
  const trailer = result.videos?.results?.find((video: {site: string; type: string; key: string}) =>
    video.site === "YouTube" && video.type === "Trailer" && /^[\w-]{11}$/.test(video.key));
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
