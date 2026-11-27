import assert from "node:assert/strict";
import {test} from "node:test";
import {mergeQueue, readBackup} from "./model.ts";

const backup = {app:"fr.cinechoix", version:1, filters:{region:"FR", runtime:0, minYear:0, maxYear:0, providers:[8], genres:[]},
  history:{entries:[{id:42,title:"Exemple",status:"seen",liked:true}],undoId:0,undoEntry:null}};

test("lit un export v1 et une sauvegarde Drive avec jeton optionnel", () => {
  const expected = {region:"FR",platforms:1,films:1};
  assert.deepEqual(readBackup(JSON.stringify(backup)), expected);
  assert.deepEqual(readBackup(JSON.stringify({...backup,tmdbToken:"fictif"})),expected);
  assert.throws(() => readBackup(JSON.stringify({...backup,version:2})));
});
test("garde l’ordre et déduplique les fiches reçues", () => {
  const film = (id:number) => ({id,title:"Test",overview:"",release_date:"",vote_average:0});
  assert.deepEqual(mergeQueue([film(1),film(2)],[film(2),film(3)]).map(x=>x.id),[1,2,3]);
});
