import {image, tmdb, type Film} from "./model.ts";
import type {History} from "./profiles.ts";
import type {Language} from "./presentation.ts";
import {providerIds, serviceGroup} from "./libraryCopy.ts";

const normalise = (text: string) => text.normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();

export function searchLocal(films: Film[], query: string) {
  const term = normalise(query.trim());
  return term ? films.filter(film => normalise(film.title).includes(term)).slice(0, 20) : [];
}

export async function searchMovies(endpoint: string, query: string, language: Language, signal: AbortSignal) {
  const params = new URLSearchParams({
    query: query.trim(), language: language === "fr" ? "fr-FR" : "en-US", include_adult: "false",
  });
  const response = await tmdb(endpoint, `search/movie?${params}`, signal);
  return movieResults(response.results);
}

export function movieResults(results: unknown): Film[] {
  if (!Array.isArray(results)) return [];
  return results.filter(film => Number.isSafeInteger(film?.id) && film.id > 0 && film.id <= 2_147_483_647 && typeof film.title === "string");
}

export async function movieOffer(endpoint: string, id: number, country: string, signal: AbortSignal, selected?: readonly number[]) {
  const data = await tmdb(endpoint, `movie/${id}/watch/providers`, signal);
  const offer = data.results?.[country];
  if (!offer || typeof offer.link !== "string") return undefined;
  let link: URL;
  try { link = new URL(offer.link); }
  catch { return undefined; }
  const prefix = `/movie/${id}`;
  if (link.origin !== "https://www.themoviedb.org" ||
      !(link.pathname === prefix || link.pathname.startsWith(prefix + "-") || link.pathname.startsWith(prefix + "/")))
    return undefined;
  const allowed=selected?.length ? new Set(providerIds(selected)) : undefined;
  const logos = new Map<string, {name:string;url?:string;preferred:boolean}>();
  for (const kind of ["flatrate","free"]) {
    if (!Array.isArray(offer[kind])) continue;
    for (const item of offer[kind]) {
      if (typeof item?.provider_name !== "string" || !item.provider_name.trim() ||
          (allowed && !allowed.has(item.provider_id))) continue;
      const service=selected ? serviceGroup(item.provider_id) : undefined;
      const name=service?.[1] ?? item.provider_name;
      const url = typeof item.logo_path === "string" ? image(item.logo_path,"w92") : undefined;
      const previous=logos.get(name);
      const preferred=service?.[0]===item.provider_id;
      if (!previous?.url || (url && preferred && !previous.preferred)) logos.set(name,{name,url,preferred});
    }
  }
  return logos.size ? {url: link.href, providers:[...logos.keys()],
    logos:[...logos.values()].map(({name,url})=>({name,url}))} : undefined;
}

export function rankMovies(films: Film[], history: History) {
  const affinity = new Map<number, number>();
  for (const entry of history.entries) {
    const weight = entry.liked ? 3 : entry.disliked ? -3 : entry.status === "rejected" ? -1 : 0;
    for (const genre of entry.genres) {
      affinity.set(genre, (affinity.get(genre) ?? 0) + weight / entry.genres.length);
    }
  }
  const ranked = films.map((film: Film & {vote_count?: number}) => {
    const votes = film.vote_count ?? 0;
    const rating = film.vote_average;
    const score = votes > 0 && Number.isFinite(rating) && rating >= 0 && rating <= 10
      ? (rating * votes + 6.5 * 100) / (votes + 100)
      : 6.5;
    const genres = film.genre_ids ?? [];
    const fit = genres.reduce((sum, id) => sum + (affinity.get(id) ?? 0), 0) / Math.max(1, genres.length);
    return {film, score, fit, band: Math.round(score * 2)};
  });
  ranked.sort((a, b) => b.band - a.band || b.fit - a.fit || b.score - a.score ||
    (b.film.release_date ?? "").localeCompare(a.film.release_date ?? ""));
  return ranked.map(item => item.film);
}
