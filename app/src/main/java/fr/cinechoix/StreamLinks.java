package fr.cinechoix;
import java.net.URI;
import java.util.Locale;
import org.json.*;

final class StreamLinks {
    static String providerKey(String name){
        String key=name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");
        return key.equals("amazonprimevideo")?"primevideo":key;
    }
    static String select(JSONObject response,int movieId,String provider,String packageName){
        if(response.has("errors"))return "";
        JSONObject data=response.optJSONObject("data");
        JSONObject titles=data==null?null:data.optJSONObject("popularTitles");
        JSONArray edges=titles==null?null:titles.optJSONArray("edges");
        if(edges==null)return "";
        for(int i=0;i<edges.length();i++){
            JSONObject edge=edges.optJSONObject(i),node=edge==null?null:edge.optJSONObject("node");
            JSONObject content=node==null?null:node.optJSONObject("content");
            JSONObject ids=content==null?null:content.optJSONObject("externalIds");
            if(ids==null || ids.optInt("tmdbId",-1)!=movieId)continue;
            JSONArray offers=node.optJSONArray("offers");if(offers==null)continue;
            for(int j=0;j<offers.length();j++){
                JSONObject offer=offers.optJSONObject(j);if(offer==null)continue;
                String kind=offer.optString("monetizationType"),key=providerKey(provider);
                if(!"FLATRATE".equals(kind) && !((key.equals("arte") || key.equals("novo19") || key.equals("m6")) && (kind.equals("FREE") || kind.equals("ADS"))))continue;
                JSONObject service=offer.optJSONObject("package");
                if(service==null || !providerKey(provider).equals(providerKey(service.optString("clearName"))))continue;
                String link=validated(offer.optString("standardWebURL"),packageName,key);if(!link.isEmpty())return link;
            }
        }
        return "";
    }
    // shortcut: seuls les domaines vérifiés sont acceptés ; repli manuel pour les autres.
    private static String validated(String value,String packageName,String provider){
        try{
            URI uri=new URI(value);String host=uri.getHost(),path=uri.getPath();
            if(!"https".equals(uri.getScheme()) || uri.getUserInfo()!=null || uri.getPort()!=-1 || uri.getFragment()!=null || host==null || path==null)return "";
            if(provider.equals("m6") && packageName.equals("fr.m6.m6replay") && host.equals("www.m6.fr") && path.matches("/[a-z0-9-]+-p_[0-9]+"))return value;
            if(packageName.equals("com.apple.atve.androidtv.appletv") && host.equals("tv.apple.com") && path.matches("/[a-z]{2}/movie/[^/]+/umc\\.cmc\\.[A-Za-z0-9]+"))return value;
            if(provider.equals("arte") && (packageName.equals("tv.arte.plus7") || packageName.isEmpty()) && host.equals("www.arte.tv") && path.matches("/fr/videos/[0-9]{6}-[0-9]{3}-[A-Z]/[^/]+/"))return value;
            if(provider.equals("novo19") && (packageName.isEmpty() || packageName.equals(Platform.Service.NOVO.androidPackage)) && host.equals("novo19.ouest-france.fr") && path.matches("/details/[a-z0-9-]+"))return value;
            if((packageName.equals("com.netflix.ninja") || packageName.equals("com.netflix.mediaclient")) && host.equals("www.netflix.com") && path.matches("/title/[0-9]+"))return value;
            if((packageName.equals("com.cbs.ca") || packageName.equals("com.cbs.ott")) && host.equals("www.paramountplus.com") && path.matches("/movies/[^/]+/[A-Za-z0-9_-]+/?"))return value;
            if((packageName.equals("com.amazon.amazonvideo.livingroom") || packageName.equals("com.amazon.avod.thirdpartyclient")) && (host.equals("app.primevideo.com") || host.equals("www.primevideo.com")) && (path.equals("/detail") || path.startsWith("/detail/")))
                return "https://app.primevideo.com"+uri.getRawPath()+(uri.getRawQuery()==null?"":"?"+uri.getRawQuery());
        }catch(java.net.URISyntaxException e){return "";}
        return "";
    }
}
