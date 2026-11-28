import assert from "node:assert/strict";
import {test} from "node:test";
import {discoverRoute, mergeQueue, readBackup, restoreBackup} from "./model.ts";
import {copy, demoFilm, requestError, storedLanguage, trailerFor} from "./presentation.ts";

const backup = {app:"fr.cinechoix", version:1, filters:{region:"FR", runtime:0, minYear:0, maxYear:0, providers:[8], genres:[]},
  history:{entries:[{id:42,title:"Exemple",status:"seen",liked:true}],undoId:0,undoEntry:null}};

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
    assert.match(url,/^https:\/\/api\.themoviedb\.org\/3\/movie\/42\?/);
    assert.deepEqual(init.headers,{Authorization:"Bearer jeton-fictif"});
    return Response.json({runtime:99,videos:{results:[{site:"YouTube",type:"Trailer",key:"abcdefghijk"}]}});
  });
  const card = await details("jeton-fictif",
    {id:42,title:"Exemple",overview:"",release_date:"",vote_average:0},new AbortController().signal);
  assert.equal(card.runtime,99);
  assert.equal(card.trailer,"abcdefghijk");
  assert.equal(fetchMock.mock.callCount(),1);
});

test("Drive réutilise le marqueur des sauvegardes historiques", async ({mock}) => {
  const {driveProbe} = await import("./model.ts");
  mock.method(globalThis,"fetch", async (url: string, init: RequestInit) => {
    const request = new URL(url);
    assert.equal(request.origin,"https://www.googleapis.com");
    assert.match(request.searchParams.get("q") ?? "",/cinechoixBackup/);
    assert.deepEqual(init.headers,{Authorization:"Bearer jeton-fictif"});
    return Response.json({files:[{id:"demonstration"}]});
  });
  assert.equal(await driveProbe("jeton-fictif"),1);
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
  assert.equal(requestError(new Error("Jeton TMDB invalide"),copy.en),"Invalid TMDB token.");
  const restored=restoreBackup(JSON.stringify(backup));
  const route=new URL(discoverRoute(restored,"en"),"https://example.invalid/");
  assert.equal(route.searchParams.get("language"),"en-US");
  assert.equal(route.searchParams.get("watch_region"),"FR");
});

test("garde la commande de lecture inerte quand une bande-annonce est indisponible", () => {
  const film={id:1,title:"",overview:"",release_date:"",vote_average:0};
  assert.deepEqual(trailerFor(film,false,false),{type:"local"});
  assert.equal(trailerFor({...film,id:2},false,true),null);
  assert.equal(trailerFor(film,true,true),null);
  const youtube={...film,trailer:"0123456789A"};
  assert.equal(trailerFor(youtube,true,false),null);
  assert.deepEqual(trailerFor(youtube,true,true),{type:"youtube",id:"0123456789A"});
});
test("restaure la langue choisie et utilise le français en première installation", () => {
  assert.equal(storedLanguage("en"),"en");
  assert.equal(storedLanguage("fr"),"fr");
  assert.equal(storedLanguage(undefined),"fr");
  assert.equal(storedLanguage("damaged"),"fr");
});
