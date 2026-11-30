import {verifyPin, type ProfilePin} from "./profilePin.ts";

export type Criteria = {region: string; providers: number[]; genres: number[];
  runtime: number; minYear: number; maxYear: number};
export type HistoryEntry = {id: number; title: string; status: "" | "seen" | "rejected";
  liked: boolean; disliked: boolean; genres: number[]};
export type History = {entries: HistoryEntry[]; undoId: number; undoEntry: HistoryEntry | null};
export type Profile = {id: string; name: string; criteria: Criteria; history: History; pin?: ProfilePin};
export type ProfileStore = {activeId: string; profiles: Profile[]};
type HistoryFilm = {id: number; title: string; genre_ids?: readonly number[]};

export const javaProviderIds: ReadonlySet<number> = new Set([
  8, 1796, 119, 9, 2100, 381, 337, 1899, 147, 531, 2303, 350, 234, -3, -2, 2670, -1,
]);
const javaIntMax = 2_147_483_647;
export const backupLimit = 2 * 1024 * 1024;
const record = (value: unknown): value is Record<string, unknown> =>
  typeof value === "object" && value !== null && !Array.isArray(value);
const integer = (value: unknown, min: number, max: number): value is number =>
  typeof value === "number" && Number.isInteger(value) && value >= min && value <= max;
const year = (value: unknown): value is number => value === 0 || integer(value, 1870, 2100);
const ids = (value: unknown, valid: (id: unknown) => boolean): value is number[] =>
  Array.isArray(value) && value.every(valid) && new Set(value).size === value.length;
const genreId = (id: unknown) => integer(id, 1, javaIntMax);

export function criteriaFrom(value: unknown): Criteria {
  if (!record(value)) throw new Error("Critères invalides.");
  const {region, providers, genres, runtime, minYear, maxYear} = value;
  if (typeof region !== "string" || !/^[A-Z]{2}$/.test(region) ||
      !ids(providers, id => typeof id === "number" && javaProviderIds.has(id)) || !ids(genres, genreId) ||
      !integer(runtime, 0, 1440) || !year(minYear) || !year(maxYear) ||
      (minYear > 0 && maxYear > 0 && minYear > maxYear)) throw new Error("Critères invalides.");
  return {region, providers: [...providers], genres: [...genres], runtime, minYear, maxYear};
}

function entryFrom(value: unknown, maxId: number): HistoryEntry {
  if (!record(value)) throw new Error("Film invalide.");
  const {id, title, status, liked} = value;
  const disliked = "disliked" in value ? value.disliked : false;
  const genres = "genres" in value ? value.genres : [];
  if (!integer(id, 1, maxId) || typeof title !== "string" ||
      (status !== "" && status !== "seen" && status !== "rejected") ||
      typeof liked !== "boolean" || typeof disliked !== "boolean" ||
      (disliked && (liked || status !== "seen")) || !ids(genres, genreId)) throw new Error("Film invalide.");
  return {id, title, status, liked, disliked, genres: [...genres]};
}

function historyFrom(value: unknown, maxId: number): History {
  if (!record(value) || !Array.isArray(value.entries) || !integer(value.undoId, 0, maxId))
    throw new Error("Historique invalide.");
  const entries = value.entries.map(entry => entryFrom(entry, maxId));
  const seen = new Set(entries.map(entry => entry.id));
  if (seen.size !== entries.length) throw new Error("Films en double.");
  const undoEntry = value.undoEntry === null ? null : entryFrom(value.undoEntry, maxId);
  if ((value.undoId > 0 && !seen.has(value.undoId)) || (undoEntry && undoEntry.id !== value.undoId))
    throw new Error("Annulation invalide.");
  return {entries, undoId: value.undoId, undoEntry};
}

function checkBackupSize(input: string) {
  let size = input.length;
  if (size <= backupLimit) {
    for (const character of input) {
      const code = character.codePointAt(0)!;
      size += code < 0x80 ? 0 : code < 0x800 ? 1 : 2;
      if (size > backupLimit) break;
    }
  }
  if (size > backupLimit) throw new Error("Sauvegarde trop volumineuse (2 Mio maximum).");
}

function checkBackupDepth(input: string) {
  let depth = 0;
  let quoted = false;
  for (let index = 0; index < input.length; index++) {
    const character = input[index];
    if (character === '"') quoted = !quoted;
    else if (quoted) {
      if (character === "\\") index++;
    } else if (character === "{" || character === "[") {
      if (++depth > 32) throw new Error("Sauvegarde trop imbriquée.");
    } else if (character === "}" || character === "]") depth--;
  }
}

export function importBackup(input: string): Pick<Profile, "criteria" | "history"> {
  checkBackupSize(input);
  checkBackupDepth(input);
  const value: unknown = JSON.parse(input);
  if (!record(value) || value.app !== "fr.cinechoix" || value.version !== 1)
    throw new Error("Format CinéChoix v1 attendu.");
  return {criteria: criteriaFrom(value.filters), history: historyFrom(value.history, javaIntMax)};
}

export function exportBackup(profile: Pick<Profile, "criteria" | "history">): string {
  const {entries, undoId, undoEntry} = profile.history;
  const history = historyFrom({entries: entries.filter(entry => entry.id <= javaIntMax),
    undoId: undoId <= javaIntMax ? undoId : 0, undoEntry: undoId <= javaIntMax ? undoEntry : null}, javaIntMax);
  const output = JSON.stringify({app: "fr.cinechoix", version: 1, filters: criteriaFrom(profile.criteria), history});
  checkBackupSize(output);
  return output;
}

export function emptyCriteria(): Criteria {
  return {region: "FR", providers: [], genres: [], runtime: 0, minYear: 0, maxYear: 0};
}

function blankProfile(id: string, name: string): Profile {
  return {id, name, criteria: emptyCriteria(), history: {entries: [], undoId: 0, undoEntry: null}};
}

export function initialProfiles(): ProfileStore {
  return {activeId: "default", profiles: [blankProfile("default", "Famille")]};
}

function profileById(store: ProfileStore, id: string): Profile {
  const profile = store.profiles.find(profile => profile.id === id);
  if (!profile) throw new Error("Profil inconnu.");
  return profile;
}

export function activeProfile(store: ProfileStore): Profile {
  return profileById(store, store.activeId);
}

function profileName(value: string): string {
  const name = value.trim().normalize("NFC");
  if (!name || name.length > 40 || /[\u0000-\u001f\u007f-\u009f\u2028\u2029]/.test(name))
    throw new Error("Choisissez un nom de 1 à 40 caractères, sur une seule ligne.");
  return name;
}

export function createProfile(store: ProfileStore, value: string): ProfileStore {
  const name = profileName(value);
  if (store.profiles.some(profile => profile.name.toLowerCase() === name.toLowerCase()))
    throw new Error("Ce nom de profil existe déjà.");
  let number = store.profiles.length;
  while (store.profiles.some(profile => profile.id === `profile-${number}`)) number++;
  const id = `profile-${number}`;
  return {activeId: id, profiles: [...store.profiles, blankProfile(id, name)]};
}

export function renameProfile(store:ProfileStore,id:string,value:string):ProfileStore {
  if(id==="default" || store.activeId!==id)throw new Error("Profil non modifiable.");
  const name=profileName(value);
  if(store.profiles.some(profile=>profile.id!==id && profile.name.toLowerCase()===name.toLowerCase()))
    throw new Error("Ce nom de profil existe déjà.");
  return {...store,profiles:store.profiles.map(profile=>profile.id===id ? {...profile,name} : profile)};
}

export class IncorrectPin extends Error {}

export async function selectProfile(store: ProfileStore, id: string, code = ""): Promise<ProfileStore> {
  const profile = profileById(store, id);
  if (profile.pin && !await verifyPin(profile.pin,code)) throw new IncorrectPin();
  return {...store, activeId: id};
}

export async function setProfilePin(store: ProfileStore, id: string, code: string, pin: ProfilePin | undefined) {
  if (store.activeId !== id) throw new Error("Profil inactif.");
  await selectProfile(store,id,code);
  return {...store, profiles:store.profiles.map(profile=>profile.id===id ? {...profile,pin} : profile)};
}

export function updateProfile(store: ProfileStore, id: string,
  changes: Partial<Pick<Profile, "criteria" | "history">>): ProfileStore {
  const before = profileById(store, id);
  const profile = {...before,
    criteria: changes.criteria ? criteriaFrom(changes.criteria) : before.criteria,
    history: changes.history ? historyFrom(changes.history, Number.MAX_SAFE_INTEGER) : before.history};
  return {...store, profiles: store.profiles.map(item => item.id === id ? profile : item)};
}

export function updateProfileHistory(store: ProfileStore, id: string, update: (history: History) => History) {
  return updateProfile(store,id,{history:update(profileById(store,id).history)});
}

function storeFrom(value: unknown): ProfileStore {
  if (!record(value) || value.version !== 1 || typeof value.activeId !== "string" || !Array.isArray(value.profiles))
    throw new Error("Données de profils invalides.");
  const profiles: Profile[] = value.profiles.map(profile => {
    if (!record(profile) || typeof profile.id !== "string" || !/^[A-Za-z0-9_-]{1,64}$/.test(profile.id) ||
        typeof profile.name !== "string") throw new Error("Profil invalide.");
    const name = profileName(profile.name);
    const pin = profile.pin;
    if (pin !== undefined && (!record(pin) || typeof pin.salt !== "string" || !/^[0-9a-f]{32}$/.test(pin.salt) ||
        typeof pin.hash !== "string" || !/^[0-9a-f]{64}$/.test(pin.hash))) throw new Error("PIN enregistré invalide.");
    return {id: profile.id, name: profile.id === "default" && name === "Principal" ? "Famille" : name,
      pin: pin && {salt:pin.salt as string,hash:pin.hash as string},
      criteria: criteriaFrom(profile.criteria), history: historyFrom(profile.history, Number.MAX_SAFE_INTEGER)};
  });
  const profileIds = new Set(profiles.map(profile => profile.id));
  const names = new Set(profiles.map(profile => profile.name.toLowerCase()));
  if (profileIds.size !== profiles.length || names.size !== profiles.length || !profileIds.has("default") ||
      !profileIds.has(value.activeId)) throw new Error("Données de profils invalides.");
  return {activeId: value.activeId, profiles};
}

export const encodeProfiles = (store: ProfileStore) => JSON.stringify({version: 1, ...storeFrom({...store, version: 1})});
export const decodeProfiles = (input: string) => storeFrom(JSON.parse(input));

function filmGenres(film: HistoryFilm, previous?: HistoryEntry) {
  return film.genre_ids?.length ? [...new Set(film.genre_ids)] : previous?.genres ?? [];
}

export function classifyFilm(history: History, film: HistoryFilm, status: "seen" | "rejected", opinion?: boolean): History {
  const {id, title} = film;
  const previous = history.entries.find(entry => entry.id === id);
  const entry: HistoryEntry = {id, title, status, liked: opinion ?? previous?.liked ?? false,
    disliked: status === "seen" && (opinion === undefined ? previous?.disliked ?? false : !opinion),
    genres: filmGenres(film, previous)};
  return {entries: [...history.entries.filter(item => item.id !== id), entry], undoId: id, undoEntry: previous ?? null};
}

export function setFavorite(history: History, film: HistoryFilm, liked: boolean): History {
  const {id, title} = film;
  const previous = history.entries.find(entry => entry.id === id);
  if (!liked && !previous?.liked) return history;
  const entry: HistoryEntry = {id, title, status: previous?.status ?? "", liked,
    disliked: liked ? false : previous?.disliked ?? false, genres: filmGenres(film, previous)};
  let entries = history.entries.map(item => item.id === id ? entry : item);
  if (!previous) entries.push(entry);
  if (!liked && !entry.status) entries = entries.filter(item => item.id !== id);
  if (history.undoId !== id) return {...history, entries};
  if (!liked && !entry.status) return {entries, undoId: 0, undoEntry: null};
  const undoEntry = liked || history.undoEntry?.status
    ? {...entry, status: history.undoEntry?.status ?? ""} : null;
  return {...history, entries, undoEntry};
}

export function undoClassification(history: History): History {
  if (!history.undoId) return history;
  const entries = history.entries.filter(entry => entry.id !== history.undoId);
  if (history.undoEntry) entries.push(history.undoEntry);
  return {entries, undoId: 0, undoEntry: null};
}

export function excludedFilms(history: History): Set<number> {
  return new Set(history.entries.filter(entry => entry.status !== "").map(entry => entry.id));
}
