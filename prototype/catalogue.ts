import {tmdb, type Film} from "./model.ts";
import type {History} from "./profiles.ts";
import type {Language} from "./presentation.ts";

const normalise = (text: string) => text.normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();

export function searchLocal(films: Film[], query: string) {
  const term = normalise(query.trim());
  return term ? films.filter(film => normalise(film.title).includes(term)).slice(0, 20) : [];
}

export async function searchMovies(token: string, query: string, language: Language, signal: AbortSignal) {
  const params = new URLSearchParams({
    query: query.trim(), language: language === "fr" ? "fr-FR" : "en-US", include_adult: "false",
  });
  const response = await tmdb(token, `search/movie?${params}`, signal);
  return movieResults(response.results);
}

export function movieResults(results: unknown): Film[] {
  if (!Array.isArray(results)) return [];
  return results.filter(film => Number.isSafeInteger(film?.id) && film.id > 0 && film.id <= 2_147_483_647 && typeof film.title === "string");
}

export async function movieOffer(token: string, id: number, country: string, signal: AbortSignal) {
  const data = await tmdb(token, `movie/${id}/watch/providers`, signal);
  const offer = data.results?.[country];
  if (!offer || typeof offer.link !== "string") return undefined;
  let link: URL;
  try { link = new URL(offer.link); }
  catch { return undefined; }
  const prefix = `/movie/${id}`;
  if (link.origin !== "https://www.themoviedb.org" ||
      !(link.pathname === prefix || link.pathname.startsWith(prefix + "-") || link.pathname.startsWith(prefix + "/")))
    return undefined;
  const providers = [...new Set(["flatrate", "free", "ads", "rent", "buy"].flatMap(kind =>
    Array.isArray(offer[kind]) ? offer[kind].map((item: {provider_name?: unknown}) => item?.provider_name)
      .filter((name: unknown): name is string => typeof name === "string") : []))];
  return providers.length ? {url: link.href, providers} : undefined;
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
