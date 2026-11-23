package fr.cinechoix;

import java.io.IOException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.text.Normalizer;
import java.util.*;
import org.json.*;

abstract class ReplayCatalogue {
    final int provider;final String label,home;
    private final Reader reader;
    private List<Card> cards;
    private Instant loaded=Instant.EPOCH;
    private final Map<String,Entry> entries=new HashMap<>();
    ReplayCatalogue(int provider,String label,String home,Reader reader){this.provider=provider;this.label=label;this.home=home;this.reader=reader;}
    abstract List<Card> readCards(String html);
    abstract Entry readEntry(String html,String url);
    interface Reader {String read(String url)throws IOException;}
    static final class Card {
        final String title,url;
        Card(String title,String url){this.title=title;this.url=url;}
    }
    static final class Entry {
        final String title,url,director,start,end;final int year;
        Entry(JSONObject data,String url){
            title=data.optString("title");this.url=url;director=data.optString("director");
            start=data.optString("rightBeginDate");end=data.optString("rightEndDate");
            JSONObject production=data.optJSONObject("production");year=production==null?0:production.optInt("year");
        }
        boolean available(Instant now){
            try{return !now.isBefore(OffsetDateTime.parse(start).toInstant()) && now.isBefore(OffsetDateTime.parse(end).toInstant());}
            catch(java.time.format.DateTimeParseException e){return false;}
        }
        boolean matches(JSONObject movie){
            if(movie.optInt("id")<=0 || !sameTitle(movie) || !movie.optString("release_date").startsWith(year+"-"))return false;
            JSONObject credits=movie.optJSONObject("credits");JSONArray crew=credits==null?null:credits.optJSONArray("crew");
            if(crew!=null)for(int i=0;i<crew.length();i++){
                JSONObject person=crew.optJSONObject(i);
                if(person!=null && person.optString("job").equals("Director") && key(person.optString("name")).equals(key(director)))return true;
            }
            return false;
        }
        boolean sameTitle(JSONObject movie){return key(title).equals(key(movie.optString("title"))) || key(title).equals(key(movie.optString("original_title")));}
    }
    List<Card> catalogue()throws IOException{
        if(cards==null || Instant.now().isAfter(loaded.plusSeconds(900))){
            List<Card> fresh=readCards(reader.read(home));
            if(fresh.isEmpty())throw new IOException("Le catalogue "+label.toLowerCase(Locale.ROOT)+" est indisponible. Réessayez plus tard.");
            cards=fresh;entries.clear();loaded=Instant.now();
        }
        return cards;
    }
    Entry details(Card card,boolean refresh)throws IOException{
        if(refresh || !entries.containsKey(card.url)){
            Entry entry=readEntry(reader.read(card.url),card.url);
            entries.put(card.url,entry);
        }
        return entries.get(card.url);
    }
    Entry find(JSONObject movie,boolean refresh)throws IOException{
        for(Card card:catalogue())if(key(card.title).equals(key(movie.optString("title"))) || key(card.title).equals(key(movie.optString("original_title")))){
            Entry entry=details(card,refresh);
            if(entry!=null && entry.available(Instant.now()) && entry.matches(movie))return entry;
        }
        return null;
    }
    static String key(String value){return Normalizer.normalize(value,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");}
    static void walk(Object value,List<JSONObject> records,int depth){
        if(depth>40)return;
        if(value instanceof JSONObject){
            JSONObject object=(JSONObject)value;records.add(object);
            for(Iterator<String> keys=object.keys();keys.hasNext();)walk(object.opt(keys.next()),records,depth+1);
        }else if(value instanceof JSONArray){
            JSONArray array=(JSONArray)value;for(int i=0;i<array.length();i++)walk(array.opt(i),records,depth+1);
        }
    }
}
