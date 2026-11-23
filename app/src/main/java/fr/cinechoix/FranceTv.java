package fr.cinechoix;
import java.util.*;
import java.util.regex.*;
import org.json.*;

final class FranceTv extends ReplayCatalogue {
    static final int PROVIDER=-1;
    FranceTv(Reader reader){super(PROVIDER,"France.tv","https://www.france.tv/films/",reader);}
    @Override List<Card> readCards(String html){return parseCatalogue(html);}
    @Override Entry readEntry(String html,String url){return parseDetails(html,url);}
    static String url(String value){
        String url=value.startsWith("/")?"https://www.france.tv"+value:value;
        return url.matches("https://www\\.france\\.tv/(?:[a-z0-9-]+/)+[0-9]+-[a-z0-9-]+\\.html")?url:"";
    }
    static List<Card> parseCatalogue(String html){
        Map<String,Card> found=new LinkedHashMap<>();
        for(JSONObject record:records(html)){
            JSONObject category=record.optJSONObject("category");String url=url(record.optString("url")),title=record.optString("title");
            if(record.optString("type").equals("video") && record.optString("channel").equals("francetv") && category!=null && category.optString("id").equals("cinema") && !url.isEmpty() && !title.isEmpty())
                found.putIfAbsent(url,new Card(title,url));
        }
        return new ArrayList<>(found.values());
    }
    static Entry parseDetails(String html,String expectedUrl){
        if(url(expectedUrl).isEmpty())return null;
        for(JSONObject record:records(html)){
            if(!expectedUrl.equals(url(record.optString("url"))) || !record.optString("type").equals("video") || !record.optBoolean("visible") || !record.optString("offer").equals("francetv"))continue;
            Entry entry=new Entry(record,expectedUrl);
            if(!entry.title.isEmpty() && !entry.director.isEmpty() && entry.year>=1870 && !entry.start.isEmpty() && !entry.end.isEmpty())return entry;
        }
        return null;
    }
    // shortcut: données publiques Next.js non contractuelles ; adapter si france.tv change ses pages.
    private static List<JSONObject> records(String html){
        StringBuilder stream=new StringBuilder();
        Matcher scripts=Pattern.compile("self\\.__next_f\\.push\\((\\[.*?)\\)</script>",Pattern.DOTALL).matcher(html);
        while(scripts.find())try{
            JSONArray chunk=new JSONArray(scripts.group(1));
            if(chunk.optInt(0)==1 && chunk.opt(1) instanceof String)stream.append(chunk.getString(1));
        }catch(JSONException ignored){ }
        List<JSONObject> records=new ArrayList<>();
        for(String line:stream.toString().split("\n")){
            int colon=line.indexOf(':');if(colon<0)continue;String value=line.substring(colon+1);
            if(!value.startsWith("[") && !value.startsWith("{"))continue;
            try{walk(new JSONTokener(value).nextValue(),records,0);}catch(JSONException ignored){ }
        }
        return records;
    }
}
