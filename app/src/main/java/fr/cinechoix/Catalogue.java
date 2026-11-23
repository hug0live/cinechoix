package fr.cinechoix;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;

final class Catalogue implements Suggestions.Source {
    private final String token;
    private final ReplayCatalogue[] localCatalogues;
    private volatile HttpsURLConnection connection;
    Catalogue(String token){
        this.token=token.trim().replaceFirst("(?i)^Bearer +","");
        ReplayCatalogue.Reader reader=url->new String(download(url,false,4*1024*1024),StandardCharsets.UTF_8);
        localCatalogues=new ReplayCatalogue[]{new FranceTv(reader),new Insomnia(reader),new CineOcs(reader)};
    }
    void cancel(){HttpsURLConnection c=connection;if(c!=null)c.disconnect();}
    static String httpError(int status){
        if(status==401 || status==403)return "Le jeton TMDB est refusé. Vérifiez le jeton de lecture API dans les réglages.";
        if(status==429)return "Limite de requêtes TMDB atteinte. Réessayez plus tard.";
        return "Le catalogue est indisponible (HTTP "+status+"). Réessayez plus tard.";
    }
    private byte[] download(String address,boolean auth,int limit)throws IOException{
        return download(address,auth,limit,null);
    }
    private byte[] download(String address,boolean auth,int limit,byte[] body)throws IOException{
        if(Thread.currentThread().isInterrupted())throw new IOException("Recherche annulée.");
        HttpsURLConnection c=(HttpsURLConnection)new URL(address).openConnection();
        connection=c;c.setConnectTimeout(8000);c.setReadTimeout(10000);c.setInstanceFollowRedirects(false);
        boolean html=address.startsWith("https://www.france.tv/") || address.startsWith("https://www.canalplus.com/");
        c.setRequestProperty("Accept",auth || body!=null?"application/json":html?"text/html":"image/*");
        // Les pages publiques Canal+ refusent le User-Agent Java/Android par défaut.
        if(html)c.setRequestProperty("User-Agent",address.startsWith("https://www.canalplus.com/")?"Mozilla/5.0":"CineChoix/"+BuildConfig.VERSION_NAME);
        if(auth){
            if(!token.matches("[A-Za-z0-9._-]+")){c.disconnect();throw new IOException("Configurez votre jeton de lecture API TMDB dans les réglages.");}
            c.setRequestProperty("Authorization","Bearer "+token);
        }
        try{
            if(body!=null){
                c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");c.setFixedLengthStreamingMode(body.length);
                try(OutputStream out=c.getOutputStream()){out.write(body);}
            }
            int status=c.getResponseCode();if(status!=200)throw new IOException(auth?httpError(status):"Le site du catalogue est indisponible (HTTP "+status+"). Réessayez plus tard.");
            if(c.getContentLengthLong()>limit)throw new IOException("Réponse du catalogue trop volumineuse.");
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buffer=new byte[8192];int n;
                while((n=in.read(buffer))!=-1){
                    if(Thread.currentThread().isInterrupted())throw new IOException("Recherche annulée.");
                    if(out.size()+n>limit)throw new IOException("Réponse du catalogue trop volumineuse.");out.write(buffer,0,n);
                }
                return out.toByteArray();
            }
        }catch(SocketTimeoutException e){throw new IOException("Le catalogue ne répond pas. Vérifiez la connexion puis réessayez.");}
        catch(UnknownHostException | ConnectException e){throw new IOException("Connexion au catalogue impossible. Vérifiez Internet.");}
        finally{c.disconnect();if(connection==c)connection=null;}
    }
    JSONObject get(String path,String... params)throws IOException{
        StringBuilder url=new StringBuilder("https://api.themoviedb.org/3/").append(path).append("?language=fr-FR");
        for(int i=0;i<params.length;i+=2)url.append('&').append(params[i]).append('=').append(URLEncoder.encode(params[i+1],"UTF-8"));
        try{return new JSONObject(new String(download(url.toString(),true,4*1024*1024),StandardCharsets.UTF_8));}
        catch(JSONException e){throw new IOException("Réponse du catalogue illisible.");}
    }
    static Movie decode(JSONObject detail,JSONObject availability,String region){
        Movie m=new Movie(detail.optInt("id"),detail.optString("title","Titre indisponible"));
        m.overview=detail.optString("overview");m.poster=detail.optString("poster_path","");m.backdrop=detail.optString("backdrop_path","");m.release=detail.optString("release_date");
        m.runtime=detail.optInt("runtime");m.rating=detail.optDouble("vote_average",Double.NaN);m.votes=Math.max(0,detail.optInt("vote_count"));m.adult=detail.optBoolean("adult");
        JSONObject videos=detail.optJSONObject("videos");JSONArray trailers=videos==null?null:videos.optJSONArray("results");int best=0;
        if(trailers!=null)for(int i=0;i<trailers.length();i++){
            JSONObject video=trailers.optJSONObject(i);if(video==null)continue;
            String key=video.optString("key"),language=video.optString("iso_639_1");
            if(!video.optString("site").equals("YouTube") || !video.optString("type").equals("Trailer") || !key.matches("[A-Za-z0-9_-]{11}"))continue;
            String name=Normalizer.normalize(video.optString("name"),Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+"," ").trim();
            boolean vostfr=name.contains("vostfr") || name.contains("vost fr") || name.contains("sous titre fr") || name.contains("sous titree fr") || name.contains("sous titres francais");
            int category=vostfr?2:language.equals("fr")?3:language.equals("en")?1:0,score=category*2;if(score==0)continue;
            if(video.optBoolean("official"))score++;
            if(score>best){best=score;m.trailer=key;m.trailerLanguage=category;}
        }
        JSONArray genres=detail.optJSONArray("genres");
        JSONArray genreIds=detail.optJSONArray("genre_ids");
        if(genreIds!=null)for(int i=0;i<genreIds.length();i++)if(genreIds.optInt(i)>0)m.genres.add(genreIds.optInt(i));
        if(genres!=null)for(int i=0;i<genres.length();i++){JSONObject g=genres.optJSONObject(i);if(g!=null){m.genres.add(g.optInt("id"));String name=g.optString("name");if(!name.isEmpty())m.genreLabels.add(name);}}
        JSONObject credits=detail.optJSONObject("credits");JSONArray cast=credits==null?null:credits.optJSONArray("cast");
        JSONArray crew=credits==null?null:credits.optJSONArray("crew");
        if(crew!=null){
            Set<String> directors=new LinkedHashSet<>();
            for(int i=0;i<crew.length();i++){
                JSONObject member=crew.optJSONObject(i);
                if(member==null || member.isNull("name") || !"Director".equals(member.optString("job")))continue;
                String name=member.optString("name","").trim();
                if(!name.isEmpty())directors.add(name);
            }
            m.directors=String.join(", ",directors);
        }
        if(cast!=null)for(int i=0;i<cast.length() && m.cast.size()<4;i++){
            JSONObject actor=cast.optJSONObject(i);if(actor==null)continue;String name=actor.optString("name").trim(),photo=actor.optString("profile_path");
            if(!name.isEmpty() && !profileUrl(photo).isEmpty())m.cast.add(new Movie.Actor(name,photo));
        }
        JSONObject results=availability.optJSONObject("results");JSONObject country=results==null?null:results.optJSONObject(region);
        Set<Integer> added=new HashSet<>();
        for(String type:new String[]{"flatrate","free","ads"}){
            JSONArray offers=country==null?null:country.optJSONArray(type);
            if(offers!=null)for(int i=0;i<offers.length();i++){
                JSONObject p=offers.optJSONObject(i);if(p==null)continue;
                int id=p.optInt("provider_id");Platform.Service service=Platform.service(id);
                if(service!=null && (type.equals("flatrate") || Platform.hasFreeOffers(id)) && added.add(id))
                    m.providers.add(new Movie.Provider(id,p.optString("provider_name",service.label)));
            }
        }
        return m;
    }
    private Suggestions.Page page(JSONObject data){
        List<Movie> movies=new ArrayList<>();JSONArray items=data.optJSONArray("results");
        if(items!=null)for(int i=0;i<items.length();i++){JSONObject item=items.optJSONObject(i);if(item!=null)movies.add(decode(item,new JSONObject(),"FR"));}
        return new Suggestions.Page(movies,data.optInt("total_pages",0));
    }
    static String join(Set<Integer> ids){List<Integer> sorted=new ArrayList<>(ids);Collections.sort(sorted);StringBuilder out=new StringBuilder();for(int id:sorted){if(out.length()>0)out.append('|');out.append(id);}return out.toString();}
    static Set<Integer> tmdbProviders(Movie.Filters f){Set<Integer> ids=new HashSet<>(f.providers);ids.removeIf(id->id<0);return ids;}
    private boolean localSelected(Movie.Filters f,ReplayCatalogue source){return f.region.equals("FR") && f.providers.contains(source.provider);}
    @Override public Suggestions.Page discover(int page,Movie.Filters f)throws IOException{
        Set<Integer> providers=tmdbProviders(f);List<Movie> movies=new ArrayList<>();int total=0;IOException failure=null;
        if(!providers.isEmpty()){
            try{Suggestions.Page result=tmdbDiscover(page,f,providers);movies.addAll(result.movies);total=result.totalPages;}
            catch(IOException e){failure=e;}
        }
        for(ReplayCatalogue source:localCatalogues)if(localSelected(f,source)){
            try{Suggestions.Page result=localDiscover(page,source);movies.addAll(result.movies);total=Math.max(total,result.totalPages);}
            catch(IOException e){if(failure==null)failure=e;}
        }
        if(failure!=null && movies.isEmpty())throw failure;
        return new Suggestions.Page(movies,total);
    }
    private Suggestions.Page tmdbDiscover(int page,Movie.Filters f,Set<Integer> providers)throws IOException{
        List<String> params=new ArrayList<>(Arrays.asList("page",String.valueOf(page),"watch_region",f.region,"with_watch_providers",join(providers),"with_watch_monetization_types",providers.stream().anyMatch(Platform::hasFreeOffers)?"flatrate|free|ads":"flatrate","include_adult","false","sort_by","popularity.desc"));
        if(!f.genres.isEmpty())Collections.addAll(params,"with_genres",join(f.genres));
        if(f.maxRuntime>0)Collections.addAll(params,"with_runtime.lte",String.valueOf(f.maxRuntime));
        if(f.minYear>0)Collections.addAll(params,"primary_release_date.gte",f.minYear+"-01-01");
        if(f.maxYear>0)Collections.addAll(params,"primary_release_date.lte",f.maxYear+"-12-31");
        return page(get("discover/movie",params.toArray(new String[0])));
    }
    private Suggestions.Page localDiscover(int page,ReplayCatalogue source)throws IOException{
        List<ReplayCatalogue.Card> cards=source.catalogue();List<Movie> movies=new ArrayList<>();
        for(int i=(page-1)*2;i<Math.min(cards.size(),page*2);i++){
            ReplayCatalogue.Entry entry=source.details(cards.get(i),false);
            if(entry==null || !entry.available(java.time.Instant.now()))continue;
            JSONObject found=get("search/movie","query",entry.title,"primary_release_year",String.valueOf(entry.year),"include_adult","false");
            JSONArray results=found.optJSONArray("results");
            if(results!=null)for(int j=0;j<results.length();j++){
                JSONObject movie=results.optJSONObject(j);
                if(movie!=null && entry.sameTitle(movie) && movie.optString("release_date").startsWith(entry.year+"-"))movies.add(decode(movie,new JSONObject(),"FR"));
            }
        }
        return new Suggestions.Page(movies,(cards.size()+1)/2);
    }
    @Override public Suggestions.Page recommendations(int seed,int page)throws IOException{return page(get("movie/"+seed+"/recommendations","page",String.valueOf(page)));}
    @Override public Movie details(int id,Movie.Filters f)throws IOException{
        JSONObject detail=get("movie/"+id,"append_to_response","credits,videos","include_video_language","fr,en");
        Movie movie=decode(detail,get("movie/"+id+"/watch/providers"),f.region);IOException failure=null;
        for(ReplayCatalogue source:localCatalogues)if(localSelected(f,source))try{
            if(source.find(detail,false)!=null)movie.providers.add(new Movie.Provider(source.provider,source.label));
        }catch(IOException e){failure=e;}
        if(failure!=null && movie.providers.stream().noneMatch(p->f.providers.contains(p.id)))throw failure;
        return movie;
    }
    String streamLink(Movie movie,String provider,String packageName,String region)throws IOException{
        for(ReplayCatalogue source:localCatalogues)if(provider.equals(source.label)){
            if(!region.equals("FR") || !(packageName.isEmpty() || Platform.matches(provider,packageName)))return "";
            ReplayCatalogue.Entry entry=source.find(get("movie/"+movie.id,"append_to_response","credits"),true);
            return entry==null?"":entry.url;
        }
        try{
            // shortcut: interface publique JustWatch non officielle ; repli manuel si elle change.
            String query="query($country:Country!,$filter:TitleFilter!){popularTitles(country:$country,filter:$filter,first:10){edges{node{... on Movie{content(country:$country,language:fr){externalIds{tmdbId}} offers(country:$country,platform:WEB){monetizationType standardWebURL package{clearName}}}}}}}";
            JSONObject filter=new JSONObject().put("searchQuery",movie.title).put("objectTypes",new JSONArray().put("MOVIE"));
            JSONObject variables=new JSONObject().put("country",region).put("filter",filter);
            byte[] body=new JSONObject().put("query",query).put("variables",variables).toString().getBytes(StandardCharsets.UTF_8);
            JSONObject response=new JSONObject(new String(download("https://apis.justwatch.com/graphql",false,1024*1024,body),StandardCharsets.UTF_8));
            return StreamLinks.select(response,movie.id,provider,packageName);
        }catch(JSONException e){throw new IOException("Lien du film indisponible.");}
    }
    List<Movie> search(String title)throws IOException{
        return page(get("search/movie","query",title,"include_adult","false")).movies;
    }
    static List<Movie.Provider> decodeProviders(JSONObject data){
        JSONArray list=data.optJSONArray("results");Map<Platform.Service,Movie.Provider> out=new EnumMap<>(Platform.Service.class);
        if(list!=null)for(int i=0;i<list.length();i++){
            JSONObject p=list.optJSONObject(i);if(p==null)continue;
            int id=p.optInt("provider_id");Platform.Service service=Platform.service(id);
            if(service!=null && (!out.containsKey(service) || id==service.id))out.put(service,new Movie.Provider(id,service.label));
        }
        return new ArrayList<>(out.values());
    }
    List<Movie.Provider> providers(String region)throws IOException{
        List<Movie.Provider> providers=decodeProviders(get("watch/providers/movie","watch_region",region));
        if(region.equals("FR"))for(ReplayCatalogue source:localCatalogues)providers.add(new Movie.Provider(source.provider,source.label));
        return providers;
    }
    LinkedHashMap<Integer,String> genres()throws IOException{
        JSONArray list=get("genre/movie/list").optJSONArray("genres");LinkedHashMap<Integer,String> out=new LinkedHashMap<>();
        if(list!=null)for(int i=0;i<list.length();i++){JSONObject g=list.optJSONObject(i);if(g!=null)out.put(g.optInt("id"),g.optString("name"));}return out;
    }
    LinkedHashMap<String,String> regions()throws IOException{
        JSONArray list=get("watch/providers/regions").optJSONArray("results");TreeMap<String,String> byName=new TreeMap<>();
        if(list!=null)for(int i=0;i<list.length();i++){
            JSONObject p=list.optJSONObject(i);if(p==null)continue;String id=p.optString("iso_3166_1");
            String name=new Locale("",id).getDisplayCountry(Locale.FRENCH);byName.put(name.isEmpty()?id:name,id);
        }
        LinkedHashMap<String,String> out=new LinkedHashMap<>();for(Map.Entry<String,String> entry:byName.entrySet())out.put(entry.getValue(),entry.getKey());return out;
    }
    private static String imageUrl(String path,String size){return path!=null && path.matches("/[A-Za-z0-9_-]+\\.(jpg|png|webp)")?"https://image.tmdb.org/t/p/"+size+path:"";}
    static String posterUrl(String path){return imageUrl(path,"w342");}
    static String profileUrl(String path){return imageUrl(path,"w185");}
    byte[] poster(String path)throws IOException{String url=posterUrl(path);return url.isEmpty()?new byte[0]:download(url,false,2*1024*1024);}
    byte[] backdrop(String path)throws IOException{String url=imageUrl(path,"w1280");return url.isEmpty()?new byte[0]:download(url,false,2*1024*1024);}
    byte[] profile(String path)throws IOException{String url=profileUrl(path);return url.isEmpty()?new byte[0]:download(url,false,1024*1024);}
}
