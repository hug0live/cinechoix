package fr.cinechoix;
import java.util.*;
import java.util.regex.*;
import org.json.*;

class CanalCatalogue extends ReplayCatalogue {
    private final String channel;
    CanalCatalogue(int provider,String label,String home,Reader reader,String channel){super(provider,label,home,reader);this.channel=key(channel);}
    @Override List<Card> readCards(String html){return parseCatalogue(html,channel);}
    @Override Entry readEntry(String html,String url){return parseDetails(html,url,channel);}
    static String url(String value){
        String url=value.startsWith("/")?"https://www.canalplus.com"+value:value;
        return url.matches("https://www\\.canalplus\\.com/(?:cinema|telefilms)/[a-z0-9-]+/h/[0-9]+_[0-9]+")?url:"";
    }
    static List<Card> parseCatalogue(String html,String channel){
        Map<String,Card> cards=new LinkedHashMap<>();
        for(JSONObject object:records(html)){
            JSONObject logo=object.optJSONObject("logo"),footer=object.optJSONObject("footer"),linker=object.optJSONObject("linkerData");
            JSONObject link=linker==null?null:linker.optJSONObject("mainOnClick");
            if(logo==null || !key(logo.optString("alt")).equals(channel) || footer==null || link==null)continue;
            String url=url(link.optString("path")),title=footer.optString("title"),type=footer.optString("subtitle");
            if(!url.isEmpty() && !title.isEmpty() && (type.startsWith("Film ") || type.startsWith("Téléfilm ")))cards.putIfAbsent(url,new Card(title,url));
        }
        Matcher anchors=Pattern.compile("<a\\b[^>]*>",Pattern.DOTALL).matcher(html);
        while(anchors.find()){
            Map<String,String> attributes=new HashMap<>();
            Matcher attr=Pattern.compile("(?:^|\\s)(href|aria-label)=\"([^\"]*)\"").matcher(anchors.group());
            while(attr.find())attributes.put(attr.group(1),text(attr.group(2)));
            String label=attributes.getOrDefault("aria-label",""),url=url(attributes.getOrDefault("href",""));
            int type=Math.max(label.lastIndexOf(", Film "),label.lastIndexOf(", Téléfilm "));
            int sur=label.indexOf(", Sur ",Math.max(0,type));
            String brand=sur<0?"":label.substring(sur+6).split(",",2)[0];
            if(key(brand).equals(channel) && type>0 && !url.isEmpty())cards.putIfAbsent(url,new Card(label.substring(0,type),url));
        }
        return new ArrayList<>(cards.values());
    }
    private static String text(String value){
        Matcher entities=Pattern.compile("&#(x[0-9a-fA-F]{1,6}|[0-9]{1,7});").matcher(value);StringBuffer decoded=new StringBuffer();
        while(entities.find()){
            String digits=entities.group(1);int point=Integer.parseInt(digits.startsWith("x")?digits.substring(1):digits,digits.startsWith("x")?16:10);
            entities.appendReplacement(decoded,Matcher.quoteReplacement(Character.isValidCodePoint(point)?new String(Character.toChars(point)):""));
        }
        entities.appendTail(decoded);
        return decoded.toString().replace("&quot;","\"").replace("&apos;","'").replace("&lt;","<").replace("&gt;",">").replace("&amp;","&");
    }
    static Entry parseDetails(String html,String expectedUrl,String channel){
        if(url(expectedUrl).isEmpty())return null;
        JSONObject detail=null;
        String contentId=expectedUrl.substring(expectedUrl.lastIndexOf('/')+1);
        for(JSONObject object:records(html))if(object.optString("contentID").equals(contentId) && key(object.optString("altLogoChannel")).equals(channel) && object.optInt("productionYear")>=1870){detail=object;break;}
        if(detail==null)return null;
        Matcher schemas=Pattern.compile("<script[^>]*type=\"application/ld\\+json\"[^>]*>(.*?)</script>",Pattern.DOTALL).matcher(html);
        while(schemas.find())try{
            JSONObject movie=new JSONObject(schemas.group(1));
            if(!movie.optString("@type").equals("Movie") || !expectedUrl.equals(url(movie.optString("url"))))continue;
            JSONObject director=movie.optJSONObject("director"),video=movie.optJSONObject("video");
            if(director==null || director.optString("name").isEmpty() || video==null)continue;
            if(detail.has("availabilityEndDate") && detail.optLong("availabilityEndDate")<=0)continue;
            String start=detail.optLong("uploadDate")>0?java.time.Instant.ofEpochMilli(detail.optLong("uploadDate")).toString():video.optString("uploadDate");
            String end=detail.optLong("availabilityEndDate")>0?java.time.Instant.ofEpochMilli(detail.optLong("availabilityEndDate")).toString():video.optString("expires");
            if(start.isEmpty() || end.isEmpty())continue;
            JSONObject normalized=new JSONObject().put("title",movie.optString("name")).put("director",director.getString("name"))
                .put("production",new JSONObject().put("year",detail.getInt("productionYear")))
                .put("rightBeginDate",start).put("rightEndDate",end);
            return new Entry(normalized,expectedUrl);
        }catch(JSONException ignored){ }
        return null;
    }
    // shortcut: état public Canal+ non contractuel ; aucune évaluation du JavaScript de la page.
    private static List<JSONObject> records(String html){
        List<JSONObject> records=new ArrayList<>();
        Matcher state=Pattern.compile("window\\.REACT_QUERY_STATE\\s*=\\s*").matcher(html);
        if(state.find())try{walk(new JSONTokener(html.substring(state.end())).nextValue(),records,0);}catch(JSONException ignored){ }
        return records;
    }
}
