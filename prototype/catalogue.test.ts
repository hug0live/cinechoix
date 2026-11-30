import {test} from "node:test";
import assert from "node:assert/strict";
import {movieOffer, rankMovies, searchLocal, searchMovies} from "./catalogue.ts";
import {providerIds} from "./libraryCopy.ts";

test("la recherche locale neutralise les accents et ignore une requête vide", () => {
  const films = [{id: 1, title:"Un été à vélo", overview:"", release_date:"2024", vote_average:7}];
  assert.deepEqual(searchLocal(films," ETE "), films);
  assert.deepEqual(searchLocal(films," "), []);
});

test("la recherche utilise TMDB avec paramètres encodés et ignore les résultats invalides", async (context) => {
  const fetch = context.mock.method(globalThis, "fetch", async () => Response.json({
    results:[null, {id:0,title:"Invalid"}, {id:42,title:"A & B"}],
  }));
  const results = await searchMovies("https://catalogue.example"," A & B ","en",new AbortController().signal);
  assert.equal(results.length,1);
  const url = new URL(String(fetch.mock.calls[0].arguments[0]));
  assert.equal(url.pathname,"/search/movie");
  assert.equal(url.searchParams.get("query"),"A & B");
  assert.equal(url.searchParams.get("language"),"en-US");
  assert.equal(url.searchParams.get("include_adult"),"false");
});

test("les offres conservent uniquement le lien TMDB du film et du pays demandé", async (context) => {
  const response = {results:{
    FR:{link:"https://www.themoviedb.org/movie/42/watch?locale=FR", flatrate:[{provider_id:8,provider_name:"Example",logo_path:"/logo.png"}],
      free:[{provider_id:8,provider_name:"Example",logo_path:"/logo.png"},{provider_id:119,provider_name:"Autre"}],
      rent:[{provider_name:"Location"}],ads:[{provider_name:"Publicité"}]},
    US:{link:"https://example.org/movie/42/watch", flatrate:[{provider_name:"Example"}]},
  }};
  context.mock.method(globalThis,"fetch",async () => Response.json(response));
  const signal = new AbortController().signal;
  assert.deepEqual((await movieOffer("https://catalogue.example",42,"FR",signal))?.providers,["Example","Autre"]);
  assert.deepEqual((await movieOffer("https://catalogue.example",42,"FR",signal,[8]))?.logos,
    [{name:"Netflix",url:"https://image.tmdb.org/t/p/w92/logo.png"}]);
  assert.equal(await movieOffer("https://catalogue.example",42,"FR",signal,[350]),undefined);
  assert.equal(await movieOffer("https://catalogue.example",42,"US",signal),undefined);
  assert.equal(await movieOffer("https://catalogue.example",420,"FR",signal),undefined);
});

test("les offres TV regroupent les variantes et les anciens choix de plateforme", async ({mock}) => {
  assert.deepEqual(providerIds([2100,119,337]),[119,9,2100,337]);
  mock.method(globalThis,"fetch",async()=>Response.json({results:{FR:{link:"https://www.themoviedb.org/movie/42/watch",
    flatrate:[{provider_id:2100,provider_name:"Prime Video with Ads",logo_path:"/ads.jpg"},
      {provider_id:119,provider_name:"Prime Video",logo_path:"/prime.jpg"},
      {provider_id:337,provider_name:"Disney+"}],
  }}}));
  const signal=new AbortController().signal;
  const offer=await movieOffer("https://catalogue.example",42,"FR",signal,[2100]);
  assert.deepEqual(offer?.logos,[{name:"Prime Video",url:"https://image.tmdb.org/t/p/w92/prime.jpg"}]);
});

test("classe les bonnes notes en tenant compte du nombre de votes et des goûts", () => {
  const films = [
    {id:1,title:"Peu de votes",overview:"",release_date:"",vote_average:10,vote_count:3,genre_ids:[35]},
    {id:2,title:"Mêmes notes",overview:"",release_date:"",vote_average:8,vote_count:700,genre_ids:[18]},
    {id:3,title:"Comédie",overview:"",release_date:"",vote_average:8,vote_count:700,genre_ids:[35]},
  ];
  const result = rankMovies(films,{entries:[
    {id:42,title:"Comédie précédente",status:"seen",liked:true,disliked:false,genres:[35]},
  ],undoId:0,undoEntry:null});
  assert.deepEqual(result.map(film=>film.id),[3,2,1]);
});

test("respecte les paliers Java avant les goûts et départage les scores égaux par récence", () => {
  const films = [
    {id:1,title:"Mieux noté",overview:"",release_date:"2010-01-01",vote_average:8.3,vote_count:900,genre_ids:[18]},
    {id:2,title:"Palier inférieur",overview:"",release_date:"2024-01-01",vote_average:7.7,vote_count:900,genre_ids:[35]},
    {id:3,title:"Comédie ancienne",overview:"",release_date:"2009-01-01",vote_average:8.1,vote_count:900,genre_ids:[35]},
    {id:4,title:"Comédie récente",overview:"",release_date:"2019-01-01",vote_average:8.1,vote_count:900,genre_ids:[35]},
  ];
  const entries = Array.from({length:6},(_,i)=>({
    id:10+i,title:"Comédie",status:"seen" as const,liked:true,disliked:false,genres:[35],
  }));
  assert.deepEqual(rankMovies(films,{entries,undoId:0,undoEntry:null}).map(film=>film.id),[4,3,1,2]);
});
