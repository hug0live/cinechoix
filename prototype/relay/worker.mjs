const language = /^(fr-FR|en-US)$/;
const ids = /^(?:[1-9]\d{0,9})(?:[|,][1-9]\d{0,9}){0,39}$/;
const discover = {
  language, include_adult: /^false$/, sort_by: /^popularity\.desc$/, watch_region: /^[A-Z]{2}$/,
  with_watch_providers: ids, with_watch_monetization_types: /^flatrate\|free$/, with_genres: ids,
  'with_runtime.lte': /^[1-9]\d{0,3}$/, 'primary_release_date.gte': /^\d{4}-01-01$/,
  'primary_release_date.lte': /^\d{4}-12-31$/, page: /^(?:[1-9]\d?|[1-4]\d\d|500)$/,
};
const search = {language, include_adult: /^false$/, query: /^[^\p{Cc}]{1,120}$/u};
const details = {language, append_to_response: /^credits,videos$/, include_video_language: /^[a-z]{2}(?:,[a-z]{2}){1,2}$/};
const failure = (status) => new Response(null, {status, headers:{'Cache-Control':'no-store'}});

export default {
  async fetch(request, env) {
    if (request.method !== 'GET') return failure(405);
    if (request.url.length > 2048) return failure(400);
    const {pathname, searchParams} = new URL(request.url);
    const movie = /^\/movie\/([1-9]\d{0,9})(\/watch\/providers)?$/.exec(pathname);
    const rules = pathname === '/discover/movie' ? discover : pathname === '/search/movie' ? search :
      movie && Number(movie[1]) <= 2_147_483_647 ? (movie[2] ? {} : details) : undefined;
    if (!rules) return failure(404);
    const target = new URL(`https://api.themoviedb.org/3${pathname}`);
    for (const [name, value] of searchParams) {
      if (!Object.hasOwn(rules,name) || rules[name].exec(value)?.[0] !== value || target.searchParams.has(name)) return failure(400);
      target.searchParams.set(name,value);
    }
    if (rules === search && !target.searchParams.get('query')?.trim()) return failure(400);
    if (rules === search || rules === discover) target.searchParams.set('include_adult','false');
    if (!env.TMDB_TOKEN) return failure(503);
    try {
      const key = request.headers.get('CF-Connecting-IP') || 'unknown';
      if (!(await env.LIMIT.limit({key})).success || !(await env.BUDGET.limit({key:'catalogue'})).success)
        return failure(429);
      if (!(await env.QUOTA.getByName('tmdb').reserve())) return failure(429);
      const upstream = await fetch(target, {
        headers:{Authorization:`Bearer ${env.TMDB_TOKEN}`,Accept:'application/json','User-Agent':'Cineligia (Majoly)'}, redirect:'manual',
        signal:AbortSignal.timeout(8000), cache:'no-store',
      });
      if (!upstream.ok) {
        await upstream.body?.cancel();
        return failure([404,429].includes(upstream.status) ? upstream.status : 503);
      }
      if (!/^application\/json\b/i.test(upstream.headers.get('Content-Type') ?? '')) {
        await upstream.body?.cancel();
        return failure(502);
      }
      return new Response(upstream.body, {headers:{'Content-Type':'application/json','Cache-Control':'no-store'}});
    } catch {
      return failure(503);
    }
  },
};
