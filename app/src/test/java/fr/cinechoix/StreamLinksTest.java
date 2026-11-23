package fr.cinechoix;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class StreamLinksTest {
    private JSONObject response(int id,String provider,String kind,String url)throws Exception{
        JSONObject offer=new JSONObject().put("monetizationType",kind).put("standardWebURL",url).put("package",new JSONObject().put("clearName",provider));
        JSONObject node=new JSONObject().put("content",new JSONObject().put("externalIds",new JSONObject().put("tmdbId",String.valueOf(id)))).put("offers",new JSONArray().put(offer));
        return new JSONObject().put("data",new JSONObject().put("popularTitles",new JSONObject().put("edges",new JSONArray().put(new JSONObject().put("node",node)))));
    }
    @Test public void opensExactNetflixTitle()throws Exception{
        assertEquals("https://www.netflix.com/title/70131314",StreamLinks.select(response(27205,"Netflix","FLATRATE","https://www.netflix.com/title/70131314"),27205,"Netflix","com.netflix.ninja"));
    }
    @Test public void primeUsesTvDomainAndAcceptsProviderAlias()throws Exception{
        assertEquals("https://app.primevideo.com/detail/ABC123",StreamLinks.select(response(42,"Amazon Prime Video","FLATRATE","https://www.primevideo.com/detail/ABC123"),42,"Amazon Prime Video","com.amazon.amazonvideo.livingroom"));
        assertEquals("https://app.primevideo.com/detail?gti=amzn1.dv.gti.123",StreamLinks.select(response(42,"Prime Video","FLATRATE","https://app.primevideo.com/detail?gti=amzn1.dv.gti.123"),42,"Amazon Prime Video","com.amazon.amazonvideo.livingroom"));
    }
    @Test public void opensParamountMovieInItsOwnApp()throws Exception{
        String url="https://www.paramountplus.com/movies/godfather/gUufhVPlJy5i5HLTbS8li1LruEeMH_3x?searchReferral=";
        assertEquals(url,StreamLinks.select(response(238,"Paramount Plus","FLATRATE",url),238,"Paramount Plus","com.cbs.ca"));
        assertEquals(url,StreamLinks.select(response(238,"Paramount Plus","FLATRATE",url),238,"Paramount Plus","com.cbs.ott"));
        assertEquals("",StreamLinks.select(response(238,"Paramount+ Amazon Channel","FLATRATE",url),238,"Paramount Plus","com.cbs.ca"));
        for(String bad:new String[]{"https://www.paramountplus.com.evil.test/movies/godfather/123","https://www.paramountplus.com/account/delete","http://www.paramountplus.com/movies/godfather/123"})
            assertEquals("",StreamLinks.select(response(238,"Paramount Plus","FLATRATE",bad),238,"Paramount Plus","com.cbs.ca"));
    }
    @Test public void opensNewServicesOnlyWithTheirOwnOffersAndTrustedLinks()throws Exception{
        String apple="https://tv.apple.com/fr/movie/matchbox--le-film/umc.cmc.31qa8j1tn2cnpyk3fx43w928d";
        assertEquals(apple,StreamLinks.select(response(42,"Apple TV","FLATRATE",apple),42,"Apple TV","com.apple.atve.androidtv.appletv"));
        String arte="https://www.arte.tv/fr/videos/042694-000-A/the-game/";
        assertEquals(arte,StreamLinks.select(response(42,"Arte","FREE",arte),42,"Arte","tv.arte.plus7"));
        assertEquals(arte,StreamLinks.select(response(42,"Arte","FREE",arte),42,"Arte",""));
        String novo="https://novo19.ouest-france.fr/details/imperium";
        assertEquals(novo,StreamLinks.select(response(42,"Novo 19","ADS",novo),42,"Novo 19",""));
        assertEquals(novo,StreamLinks.select(response(42,"Novo 19","ADS",novo),42,"Novo 19","com.ouestfrance.novoplus"));
        assertEquals("",StreamLinks.select(response(42,"Novo 19","ADS",novo),42,"Novo 19","com.netflix.ninja"));
        for(String name:new String[]{"Cine+ OCS Amazon Channel "}){
            String prime="https://app.primevideo.com/detail?gti=amzn1.dv.gti.123";
            assertEquals(prime,StreamLinks.select(response(42,name,"FLATRATE",prime),42,name,"com.amazon.amazonvideo.livingroom"));
        }
        assertEquals("",StreamLinks.select(response(42,"Apple TV Store","RENT",apple),42,"Apple TV","com.apple.atve.androidtv.appletv"));
        assertEquals("",StreamLinks.select(response(42,"Netflix","FREE","https://www.netflix.com/title/123"),42,"Netflix","com.netflix.ninja"));
        assertEquals("",StreamLinks.select(response(42,"Arte","FREE",novo),42,"Arte",""));
        for(String bad:new String[]{"https://www.arte.tv.evil.test/fr/videos/042694-000-A/the-game/","https://www.arte.tv/account/delete","https://novo19.ouest-france.fr/account/delete"})
            assertEquals("",StreamLinks.select(response(42,"Arte","FREE",bad),42,"Arte",""));
    }
    @Test public void opensM6FreeAdSupportedAndSubscriptionMoviesInM6App()throws Exception{
        String url="https://www.m6.fr/lage-de-glace-p_28614";
        for(String kind:new String[]{"ADS","FREE","FLATRATE"})
            assertEquals(url,StreamLinks.select(response(425,"M6+",kind,url),425,"M6+","fr.m6.m6replay"));
        for(String kind:new String[]{"RENT","BUY"})
            assertEquals("",StreamLinks.select(response(425,"M6+",kind,url),425,"M6+","fr.m6.m6replay"));
        assertEquals("",StreamLinks.select(response(99,"M6+","ADS",url),425,"M6+","fr.m6.m6replay"));
        assertEquals("",StreamLinks.select(response(425,"M6plus Amazon Channel","ADS",url),425,"M6+","fr.m6.m6replay"));
        assertEquals("",StreamLinks.select(response(425,"M6+","ADS",url),425,"M6+","com.wbd.stream"));
        for(String bad:new String[]{"https://www.m6.fr.evil.test/lage-de-glace-p_28614","http://www.m6.fr/lage-de-glace-p_28614","https://www.m6.fr/account/delete","https://www.m6.fr/lage-de-glace-p_noid","https://www.m6.fr:8443/lage-de-glace-p_28614","https://www.m6.fr@evil.test/lage-de-glace-p_28614"})
            assertEquals("",StreamLinks.select(response(425,"M6+","ADS",bad),425,"M6+","fr.m6.m6replay"));
    }
    @Test public void rejectsWrongMovieRentalsAndOtherSubscriptions()throws Exception{
        assertEquals("",StreamLinks.select(response(99,"Netflix","FLATRATE","https://www.netflix.com/title/70131314"),27205,"Netflix","com.netflix.ninja"));
        assertEquals("",StreamLinks.select(response(42,"Amazon Prime Video","RENT","https://app.primevideo.com/detail/ABC123"),42,"Amazon Prime Video","com.amazon.amazonvideo.livingroom"));
        assertEquals("",StreamLinks.select(response(42,"Paramount+ Amazon Channel","FLATRATE","https://app.primevideo.com/detail/ABC123"),42,"Amazon Prime Video","com.amazon.amazonvideo.livingroom"));
        assertEquals("",StreamLinks.select(response(42,"Netflix Standard with Ads","FLATRATE","https://www.netflix.com/title/70131314"),42,"Netflix","com.netflix.ninja"));
    }
    @Test public void rejectsUntrustedAndMalformedUrls()throws Exception{
        for(String url:new String[]{"https://www.netflix.com.evil.test/title/123","http://www.netflix.com/title/123","https://evil.test/title/123","https://www.netflix.com@evil.test/title/123","https://www.netflix.com:8443/title/123","https://www.netflix.com/title/no-id","intent://anything"})
            assertEquals("",StreamLinks.select(response(42,"Netflix","FLATRATE",url),42,"Netflix","com.netflix.ninja"));
        assertEquals("",StreamLinks.select(new JSONObject(),42,"Netflix","com.netflix.ninja"));
        assertEquals("",StreamLinks.select(response(42,"Netflix","FLATRATE","https://www.netflix.com/title/123").put("errors",new JSONArray().put("incomplete")),42,"Netflix","com.netflix.ninja"));
    }
}
