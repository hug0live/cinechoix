package fr.cinechoix;

import android.test.InstrumentationTestCase;
import java.time.Instant;
import org.json.JSONObject;

@SuppressWarnings("deprecation")
public class FranceTvAndroidTest extends InstrumentationTestCase {
    private String asset(String name)throws Exception{
        try(java.io.InputStream in=getInstrumentation().getContext().getAssets().open(name);
            java.util.Scanner reader=new java.util.Scanner(in,"UTF-8")){
            return reader.useDelimiter("\\A").next();
        }
    }
    public void testInsomniaPublicPagesAndOffsetDatesOnAndroidTv()throws Exception{
        java.util.List<ReplayCatalogue.Card> cards=Insomnia.parseCatalogue(asset("insomnia/catalogue.html"));
        assertEquals(1,cards.size());
        ReplayCatalogue.Entry movie=Insomnia.parseDetails(asset("insomnia/detail.html"),cards.get(0).url);
        assertNotNull(movie);assertEquals(1988,movie.year);
        assertTrue(movie.available(Instant.parse("2026-11-07T12:00:00Z")));
    }
    public void testCineOcsReplayRemainsAvailableAfterItsBroadcastOnAndroidTv()throws Exception{
        java.util.List<ReplayCatalogue.Card> cards=CineOcs.parseCatalogue(asset("cine-ocs/catalogue.html"));
        assertEquals(1,cards.size());
        ReplayCatalogue.Entry movie=CineOcs.parseDetails(asset("cine-ocs/detail.html"),cards.get(0).url);
        assertNotNull(movie);assertTrue(movie.available(Instant.parse("2026-11-07T12:00:00Z")));
    }
    public void testReplayDatesWithTimeZoneOffsetOnAndroidTv()throws Exception{
        JSONObject data=new JSONObject().put("title","Film").put("director","Réalisateur")
            .put("production",new JSONObject().put("year",1997))
            .put("rightBeginDate","2026-11-06T22:36:26+01:00")
            .put("rightEndDate","2026-11-13T22:36:26+01:00");
        FranceTv.Entry entry=new FranceTv.Entry(data,"https://www.france.tv/films/1-film.html");
        assertTrue("Le replay est disponible entre les dates france.tv avec décalage horaire",entry.available(Instant.parse("2026-11-07T12:00:00Z")));
        assertFalse(entry.available(Instant.parse("2026-11-06T21:36:25Z")));
        assertFalse(entry.available(Instant.parse("2026-11-13T21:36:26Z")));
        data.put("rightBeginDate","2026-11-06T21:36:26Z").put("rightEndDate","2026-11-13T21:36:26Z");
        assertTrue(new FranceTv.Entry(data,entry.url).available(Instant.parse("2026-11-07T12:00:00Z")));
        data.put("rightEndDate","bad-date");
        assertFalse(new FranceTv.Entry(data,entry.url).available(Instant.parse("2026-11-07T12:00:00Z")));
    }
}
