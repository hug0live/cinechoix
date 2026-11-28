import {File, Paths} from "expo-file-system";
import {decodeProfiles, encodeProfiles, initialProfiles, type ProfileStore} from "./profiles";

type Generation = {slot: number; revision: number};
type Snapshot = Generation & {store: ProfileStore};
const profileFile = (slot: number) => new File(Paths.document, `profiles-${slot}.json`);
let latest: Generation | null | undefined;
let pending = Promise.resolve();

function runInOrder<T>(operation: () => Promise<T>): Promise<T> {
  const result = pending.then(operation);
  pending = result.then(() => {}, () => {});
  return result;
}

async function readLatest(): Promise<Snapshot | null> {
  const files = [profileFile(0), profileFile(1)];
  const results = await Promise.allSettled(files.map(async (file, slot): Promise<Snapshot | null> => {
    if (!file.exists) return null;
    const {revision, data} = JSON.parse(await file.text());
    if (!Number.isSafeInteger(revision) || revision < 1 || typeof data !== "string")
      throw new Error("Version de profils invalide.");
    return {slot, revision, store: decodeProfiles(data)};
  }));
  const snapshots = results.flatMap(result => result.status === "fulfilled" && result.value ? [result.value] : []);
  if (snapshots.length) return snapshots.reduce((newest, value) => value.revision > newest.revision ? value : newest);
  if (results.some(result => result.status === "rejected")) throw new Error("Données de profils illisibles.");
  return null;
}

export function loadProfiles(): Promise<ProfileStore> {
  return runInOrder(async () => {
    const snapshot = await readLatest();
    latest = snapshot && {slot: snapshot.slot, revision: snapshot.revision};
    return snapshot?.store ?? initialProfiles();
  });
}

export async function saveProfiles(store: ProfileStore): Promise<void> {
  const data = encodeProfiles(store);
  return runInOrder(async () => {
    const before = latest === undefined ? await readLatest() : latest;
    const slot = before?.slot === 0 ? 1 : 0;
    const revision = (before?.revision ?? 0) + 1;
    const staging = new File(Paths.document, "profiles-staging.json");
    staging.create({overwrite: true});
    staging.write(JSON.stringify({revision, data}));
    // La dernière génération valide reste disponible pendant le remplacement de l’autre fichier.
    await staging.move(profileFile(slot), {overwrite: true});
    latest = {slot, revision};
  });
}
