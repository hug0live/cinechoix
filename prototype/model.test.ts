import assert from "node:assert/strict";
import {test} from "node:test";
import {catalogueEndpoint, discoverRoute, mergeQueue, readBackup, restoreBackup} from "./model.ts";
import {copy, demoFilm, requestError, storedLanguage, trailerFor} from "./presentation.ts";
import {activeProfile, classifyFilm, createProfile, decodeProfiles, encodeProfiles, excludedFilms,
  exportBackup, importBackup, initialProfiles, selectProfile, setFavorite, undoClassification,
  updateProfile, updateProfileHistory} from "./profiles.ts";

const backup = {app:"fr.cinechoix", version:1, filters:{region:"FR", runtime:0, minYear:0, maxYear:0, providers:[8], genres:[]},
  history:{entries:[{id:42,title:"Exemple",status:"seen",liked:true}],undoId:0,undoEntry:null}};

test("configure une origine HTTPS sans identifiants ni paramètres", () => {
  assert.equal(catalogueEndpoint("https://catalogue.example/"),"https://catalogue.example");
  for (const value of [undefined,"http://catalogue.example","https://user:password@catalogue.example",
    "https://catalogue.example/?key=synthetic","https://catalogue.example/path"])
    assert.equal(catalogueEndpoint(value),undefined);
});

test("lit les sauvegardes v1 sans réactiver un jeton Drive historique", () => {
  const expected = {region:"FR",platforms:1,films:1};
  assert.deepEqual(readBackup(JSON.stringify(backup)), expected);
  const legacy = JSON.stringify({...backup,tmdbToken:"fictif"});
  assert.deepEqual(readBackup(legacy),expected);
  assert.deepEqual(restoreBackup(legacy),restoreBackup(JSON.stringify(backup)));
  assert.throws(() => readBackup(JSON.stringify({...backup,version:2})));
});
test("garde l’ordre et déduplique les fiches reçues", () => {
  const film = (id:number) => ({id,title:"Test",overview:"",release_date:"",vote_average:0});
  assert.deepEqual(mergeQueue([film(1),film(2)],[film(2),film(3)]).map(x=>x.id),[1,2,3]);
});

test("récupère la fiche TMDB et conserve uniquement la référence YouTube", async ({mock}) => {
  const {details} = await import("./model.ts");
  const fetchMock = mock.method(globalThis,"fetch", async (url: string, init: RequestInit) => {
    assert.match(url,/^https:\/\/catalogue\.example\/movie\/42\?/);
    assert.equal(init.headers,undefined);
    return Response.json({runtime:99,genres:[{id:12}],credits:{cast:[
      {id:7,name:"Exemple Acteur",profile_path:"/portrait.jpg"},
      {id:8,name:null},{id:9,name:"Sans photo",profile_path:"https://invalid.example/a.jpg"},
    ]},videos:{results:[{site:"YouTube",type:"Trailer",key:"unofficial1",official:false},
      {site:"YouTube",type:"Trailer",key:"abcdefghijk",official:true,iso_639_1:"fr"}]}});
  });
  const card = await details("https://catalogue.example",
    {id:42,title:"Exemple",overview:"",release_date:"",vote_average:0},new AbortController().signal);
  assert.equal(card.runtime,99);
  assert.equal(card.trailer,"abcdefghijk");
  assert.deepEqual(card.genre_ids,[12]);
  assert.deepEqual(card.cast,[
    {id:7,name:"Exemple Acteur",profile_path:"/portrait.jpg"},{id:9,name:"Sans photo",profile_path:undefined},
  ]);
  assert.equal(fetchMock.mock.callCount(),1);
});

test("Drive réutilise le marqueur des sauvegardes historiques", async ({mock}) => {
  const {driveProbe} = await import("./legacy-drive.ts");
  mock.method(globalThis,"fetch", async (url: string, init: RequestInit) => {
    const request = new URL(url);
    assert.equal(request.origin,"https://www.googleapis.com");
    assert.match(request.searchParams.get("q") ?? "",/cinechoixBackup/);
    assert.deepEqual(init.headers,{Authorization:"Bearer jeton-fictif"});
    return Response.json({files:[{id:"demonstration"}]});
  });
  assert.equal(await driveProbe("jeton-fictif"),1);
});

test("renommer son profil conserve le profil et ses données", async () => {
  const {renameProfile} = await import("./profiles.ts");
  const store=createProfile(initialProfiles(),"Alex");
  const previous=activeProfile(store);
  assert.throws(()=>renameProfile(store,previous.id,"Famille"));
  assert.throws(()=>renameProfile(store,"default","Autre"));
  const updated=renameProfile(store,previous.id,"  Camille ");
  assert.deepEqual(activeProfile(updated),{...previous,name:"Camille"});
});

test("restaure les critères et écarte les films classés du catalogue", async () => {
  const {restoreBackup,discoverRoute}=await import("./model.ts");
  const restored=restoreBackup(JSON.stringify({...backup,filters:{...backup.filters,providers:[8,-1],runtime:90}}));
  const route=new URL(discoverRoute(restored),"https://example.invalid/");
  assert.equal(route.searchParams.get("with_watch_providers"),"8");
  assert.equal(route.searchParams.get("with_runtime.lte"),"90");
  assert.equal(restored.excluded.has(42),true);
});

test("importe une sauvegarde produite par l’encodeur Java", async () => {
  const {readFile}=await import("node:fs/promises");
  const {URL: NodeURL}=await import("node:url");
  const {restoreBackup}=await import("./model.ts");
  const data=restoreBackup(await readFile(new NodeURL("./fixtures/java-backup-v1.json",import.meta.url),"utf8"));
  assert.equal(data.runtime,120);
  assert.deepEqual(data.providers,[8]);
  assert.equal(data.excluded.has(550),true);
});


test("localise les fiches de démonstration et les erreurs sans modifier la région de la sauvegarde", () => {
  const film={id:2,title:"",overview:"",release_date:"2024-01-01",vote_average:7.2};
  assert.equal(demoFilm(film, copy.fr).title,"La ville après minuit");
  assert.equal(demoFilm(film, copy.en).title,"The City After Midnight");
  assert.equal(demoFilm({...film,id:8}, copy.en).title,"Test movie 8");
  assert.equal(requestError(new Error("Catalogue indisponible"),copy.en),"The live catalogue is unavailable.");
  const restored=restoreBackup(JSON.stringify(backup));
  const route=new URL(discoverRoute(restored,"en"),"https://example.invalid/");
  assert.equal(route.searchParams.get("language"),"en-US");
  assert.equal(route.searchParams.get("watch_region"),"FR");
});

test("garde la commande de lecture inerte quand une bande-annonce est indisponible", () => {
  const film={id:1,title:"",overview:"",release_date:"",vote_average:0};
  assert.deepEqual(trailerFor(film,false),{type:"local"});
  assert.equal(trailerFor(film,false,false),null);
  assert.equal(trailerFor({...film,id:2},false),null);
  assert.equal(trailerFor(film,true),null);
  const youtube={...film,trailer:"0123456789A"};
  assert.deepEqual(trailerFor(youtube,true),{type:"youtube",url:"https://www.youtube.com/watch?v=0123456789A"});
  assert.deepEqual(trailerFor(youtube,true,false),trailerFor(youtube,true));
});
test("restaure la langue choisie et utilise le français en première installation", () => {
  assert.equal(storedLanguage("en"),"en");
  assert.equal(storedLanguage("fr"),"fr");
  assert.equal(storedLanguage(undefined),"fr");
  assert.equal(storedLanguage("damaged"),"fr");
});

test("isole les profils et retrouve le profil actif, les favoris et les critères après relecture", async () => {
  const family = initialProfiles();
  const second = createProfile(family, "  E\u0301lodie  ");
  const profile = activeProfile(second);
  assert.equal(profile.name, "Élodie");
  assert.throws(() => createProfile(second, "éLODIE"));
  assert.throws(() => createProfile(second, "Deux\nlignes"));
  const history = setFavorite(profile.history, {id: 42, title: "Favori", genre_ids: [18]}, true);
  const criteria = {...profile.criteria, region: "BE", genres: [18]};
  const saved = updateProfile(second, profile.id, {history, criteria});
  const restored = decodeProfiles(encodeProfiles(saved));
  assert.equal(activeProfile(restored).id, profile.id);
  assert.equal(activeProfile(restored).criteria.region, "BE");
  assert.deepEqual(activeProfile(restored).history.entries, [
    {id: 42, title: "Favori", status: "", liked: true, disliked: false, genres: [18]},
  ]);
  assert.equal(activeProfile(await selectProfile(restored, "default")).criteria.region, "FR");
  assert.deepEqual(activeProfile(await selectProfile(restored, "default")).history.entries, []);
});

test("l’annulation restaure le classement, l’avis et les genres précédents", () => {
  const history = activeProfile(initialProfiles()).history;
  const film = {id: 42, title: "Exemple", genre_ids: [18]};
  const disliked = classifyFilm(history, film, "seen", false);
  const rejected = classifyFilm(disliked, {...film, genre_ids: [16]}, "rejected");
  assert.deepEqual([...excludedFilms(rejected)], [42]);
  const restored = undoClassification(rejected);
  assert.deepEqual(restored.entries, [{id: 42, title: "Exemple", status: "seen",
    liked: false, disliked: true, genres: [18]}]);
  assert.equal(restored.undoId, 0);
  assert.deepEqual(undoClassification(restored), restored);
  const liked = setFavorite(restored, film, true);
  assert.equal(liked.entries[0].disliked, false);
  assert.deepEqual(setFavorite(liked, film, false).entries[0], {...restored.entries[0], disliked: false});
});

test("l’archive Java conserve les données et l’annulation, écarte secrets et films de démonstration", async () => {
  const {readFile} = await import("node:fs/promises");
  const {URL: NodeURL} = await import("node:url");
  const fixture = JSON.parse(await readFile(new NodeURL("./fixtures/java-backup-v1.json", import.meta.url), "utf8"));
  const loaded = importBackup(JSON.stringify({...fixture, tmdbToken: "secret-synthetique"}));
  assert.deepEqual(loaded.history.entries, [
    {id: 550, title: "Film de test", status: "seen", liked: false, disliked: false, genres: []},
  ]);
  assert.deepEqual(undoClassification(loaded.history).entries, []);
  const demo = {id: 3_000_000_001, title: "Démo"};
  const history = setFavorite(loaded.history, demo, true);
  const profile = {...activeProfile(initialProfiles()), ...loaded, history, tmdbToken: "secret-synthetique"};
  const encoded = exportBackup(profile);
  assert.deepEqual(JSON.parse(encoded), fixture);
  assert.deepEqual(importBackup(encoded), loaded);
  const reviewDemo = exportBackup({...profile, history: classifyFilm(history, demo, "seen")});
  assert.equal(importBackup(reviewDemo).history.undoId, 0);
  const stored = encodeProfiles({activeId: "default", profiles: [profile]});
  assert.doesNotMatch(stored, /secret-synthetique/);
  assert.equal(activeProfile(decodeProfiles(stored)).history.entries[1].id, demo.id);
});

test("l’import refuse les critères, avis, annulations, tailles et profondeurs non conformes", () => {
  const invalid = [
    {...backup, filters: {...backup.filters, providers: [42]}},
    {...backup, filters: {...backup.filters, genres: [18, 18]}},
    {...backup, filters: {...backup.filters, runtime: 1441}},
    {...backup, filters: {...backup.filters, minYear: 2025, maxYear: 2000}},
    {...backup, history: {...backup.history, undoId: 43}},
    {...backup, history: {...backup.history, entries: [{...backup.history.entries[0], disliked: true}]}},
    {...backup, history: {...backup.history, entries: [backup.history.entries[0], backup.history.entries[0]]}},
    {...backup, extra: "é".repeat(1024 * 1024)},
  ];
  assert.doesNotThrow(() => importBackup(JSON.stringify({...backup, extra: "a[\\\"{}"})));
  for (const value of invalid) assert.throws(() => importBackup(JSON.stringify(value)));
  const nested = `${"[".repeat(32)}null${"]".repeat(32)}`;
  assert.throws(() => importBackup(JSON.stringify(backup).replace(/}$/, `,"extra":${nested}}`)));
  assert.throws(() => importBackup(JSON.stringify(backup).replace(/}$/, `,"extra":${nested},"extra":0}`)));
});

test("une action mise en file conserve son profil après un changement de profil actif", async () => {
  const store = createProfile(initialProfiles(), "Alex");
  const owner = activeProfile(store).id;
  const switched = await selectProfile(store, "default");
  const updated = updateProfileHistory(switched, owner, history =>
    setFavorite(history, {id:42,title:"Exemple"}, true));
  assert.deepEqual(activeProfile(updated).history.entries, []);
  assert.equal(activeProfile(await selectProfile(updated, owner)).history.entries[0].id, 42);
});
