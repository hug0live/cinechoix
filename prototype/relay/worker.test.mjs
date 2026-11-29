import assert from 'node:assert/strict';
import {test} from 'node:test';
import worker from './worker.mjs';

const allow = {limit:async () => ({success:true})};
const QUOTA = {getByName: () => ({reserve: async () => true})};
const env = {QUOTA,TMDB_TOKEN:'synthetic-secret', LIMIT:allow, BUDGET:allow};
const request = (path, init) => new Request(`https://catalogue.example${path}`, {
  headers:{'CF-Connecting-IP':'192.0.2.1', Authorization:'untrusted', Cookie:'untrusted'}, ...init,
});

test('le relais envoie uniquement les en-têtes serveur à TMDB', async ({mock}) => {
  const upstream = mock.method(globalThis,'fetch', async (url, options) => {
    assert.equal(String(url), 'https://api.themoviedb.org/3/search/movie?query=A%26B&language=fr-FR&include_adult=false');
    assert.deepEqual(options.headers, {Authorization:'Bearer synthetic-secret', Accept:'application/json','User-Agent':'Cineligia (Majoly)'});
    assert.equal(options.redirect, 'manual');
    assert.equal(options.cache, 'no-store');
    return Response.json({results:[]}, {headers:{'Set-Cookie':'internal=1'}});
  });
  const response = await worker.fetch(request('/search/movie?query=A%26B&language=fr-FR&include_adult=false'), env);
  assert.equal(response.status,200);
  assert.equal(response.headers.get('set-cookie'),null);
  assert.equal(response.headers.get('cache-control'),'no-store');
  assert.deepEqual(await response.json(),{results:[]});
  assert.equal(upstream.mock.callCount(),1);
});

test('refuse une redirection TMDB sans transmettre sa destination', async ({mock}) => {
  const upstream = mock.method(globalThis,'fetch', async () => Response.redirect('https://other.example'));
  const response = await worker.fetch(request('/movie/42'),env);
  assert.equal(response.status,503);
  assert.equal(response.headers.get('location'),null);
  assert.equal(upstream.mock.callCount(),1);
});

test('refuse les routes, paramètres et méthodes non autorisés avant tout appel', async ({mock}) => {
  const upstream = mock.method(globalThis,'fetch', async () => { throw new Error('Unexpected upstream call'); });
  assert.equal((await worker.fetch(request('/account'),env)).status,404);
  for (const path of ['/movie/42?api_key=x', '/movie/42?language=en-US&language=fr-FR',
    '/discover/movie?include_adult=true', '/discover/movie?page=501', '/search/movie?query='])
    assert.equal((await worker.fetch(request(path),env)).status,400);
  assert.equal((await worker.fetch(request('/movie/42',{method:'POST'}),env)).status,405);
  assert.equal((await worker.fetch(request('/movie/42'),{...env,LIMIT:{limit:async () => ({success:false})}})).status,429);
  assert.equal((await worker.fetch(request('/movie/42'),{...env,TMDB_TOKEN:''})).status,503);
  assert.equal(upstream.mock.callCount(),0);
});

test('masque les erreurs TMDB et conserve le signal de quota', async ({mock}) => {
  mock.method(globalThis,'fetch', async () => new Response('synthetic-secret',{status:401}));
  const response = await worker.fetch(request('/movie/42'),env);
  assert.equal(response.status,503);
  assert.doesNotMatch(await response.text(), /synthetic-secret/);
  mock.restoreAll();
  mock.method(globalThis,'fetch', async () => new Response(null,{status:429}));
  assert.equal((await worker.fetch(request('/movie/42'),env)).status,429);
});

test('le budget du point de présence refuse les appels amont de différentes IP', async ({mock}) => {
  const upstream = mock.method(globalThis,'fetch', async () => { throw new Error('Unexpected upstream call'); });
  const budget = {limit:async ({key}) => {
    assert.equal(key,'catalogue');
    return {success:false};
  }};
  for (const ip of ['192.0.2.1','192.0.2.2']) {
    const call = request('/movie/42',{headers:{'CF-Connecting-IP':ip}});
    const limiter = {limit:async ({key}) => {
      assert.equal(key,ip);
      return {success:true};
    }};
    assert.equal((await worker.fetch(call,{...env,LIMIT:limiter,BUDGET:budget})).status,429);
  }
  assert.equal(upstream.mock.callCount(),0);
});

test('une panne de limitation coupe les appels TMDB', async ({mock}) => {
  const upstream = mock.method(globalThis,'fetch', async () => { throw new Error('Unexpected upstream call'); });
  const budget = {limit:async () => {throw new Error('binding unavailable');}};
  assert.equal((await worker.fetch(request('/movie/42'),{...env,BUDGET:budget})).status,503);
  assert.equal(upstream.mock.callCount(),0);
});

test('le quota global bloque TMDB même lorsque les compteurs par point de présence acceptent', async ({mock}) => {
  const upstream = mock.method(globalThis,'fetch', async () => { throw new Error('Unexpected upstream call'); });
  const quota = {getByName: (name) => {
    assert.equal(name, 'tmdb');
    return {reserve: async () => false};
  }};
  assert.equal((await worker.fetch(request('/movie/42'),{...env,QUOTA:quota})).status,429);
  assert.equal(upstream.mock.callCount(),0);
});
