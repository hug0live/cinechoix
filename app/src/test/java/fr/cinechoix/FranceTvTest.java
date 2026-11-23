package fr.cinechoix;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class FranceTvTest {
    static final String URL="https://www.france.tv/films/films-drame/8981998-des-hommes-d-influence.html";
    private String fixture(String name)throws Exception{
        try(java.io.InputStream in=getClass().getResourceAsStream("/france-tv/"+name+".html")){
            return new String(in.readAllBytes(),StandardCharsets.UTF_8);
        }
    }
    private JSONObject movie()throws Exception{
        return new JSONObject().put("id",586).put("title","Des hommes d’influence").put("release_date","1997-12-25")
            .put("credits",new JSONObject().put("crew",new JSONArray().put(new JSONObject().put("job","Director").put("name","Barry Levinson"))));
    }
    @Test public void readsSplitOfficialPageDataAndExcludesPartnerCards()throws Exception{
        List<FranceTv.Card> cards=FranceTv.parseCatalogue(fixture("catalogue"));
        assertEquals(1,cards.size());assertEquals("Des hommes d'influence",cards.get(0).title);assertEquals(URL,cards.get(0).url);
        assertTrue(FranceTv.parseCatalogue("<html>Maintenance</html>").isEmpty());
    }
    @Test public void validatesAvailabilityWindowAndFilmIdentity()throws Exception{
        FranceTv.Entry film=FranceTv.parseDetails(fixture("detail"),URL);assertNotNull(film);
        assertTrue(film.available(Instant.parse("2026-11-07T12:00:00Z")));
        assertFalse(film.available(Instant.parse("2026-11-01T12:00:00Z")));
        assertFalse(film.available(Instant.parse("2026-11-13T21:36:26Z")));
        assertTrue(film.matches(movie()));
        assertFalse(film.matches(movie().put("release_date","2010-12-25")));
        assertFalse(film.matches(movie().put("title","Un autre film")));
        assertFalse(film.matches(movie().put("credits",new JSONObject())));
        assertFalse(film.matches(movie().put("credits",new JSONObject().put("crew",new JSONArray().put(new JSONObject().put("job","Actor").put("name","Barry Levinson"))))));
    }
    @Test public void rejectsForeignUrlsHiddenOffersAndInvalidDates()throws Exception{
        String html=fixture("detail");
        assertNull(FranceTv.parseDetails(html,URL.replace("www.france.tv","www.france.tv.evil.test")));
        assertNull(FranceTv.parseDetails(html,URL.replace("https:","http:")));
        assertNull(FranceTv.parseDetails(html,URL.replace("8981998","99999")));
        assertNull(FranceTv.parseDetails(html.replace("\\\"visible\\\":true","\\\"visible\\\":false"),URL));
        assertNull(FranceTv.parseDetails(html.replace("\\\"offer\\\":\\\"francetv\\\"","\\\"offer\\\":\\\"arte\\\""),URL));
        FranceTv.Entry invalid=FranceTv.parseDetails(html.replace("2026-11-13T22:36:26+01:00","bad-date"),URL);
        assertTrue(invalid==null || !invalid.available(Instant.now()));
    }
    @Test public void refreshBeforeOpeningRejectsAReplayRemovedSinceDiscovery()throws Exception{
        String catalog=fixture("catalogue"),detail=fixture("detail").replace("2026-11-06T22:36:26+01:00","2000-01-01T00:00:00Z").replace("2026-11-13T22:36:26+01:00","2100-01-01T00:00:00Z");
        int[] reads={0};boolean[] removed={false};
        FranceTv source=new FranceTv(url->{
            if(url.equals("https://www.france.tv/films/"))return catalog;
            reads[0]++;return removed[0]?detail.replace("\\\"visible\\\":true","\\\"visible\\\":false"):detail;
        });
        assertNotNull(source.find(movie(),false));assertNotNull(source.find(movie(),false));assertEquals(1,reads[0]);
        removed[0]=true;assertNull(source.find(movie(),true));assertEquals(2,reads[0]);
    }
    @Test public void unavailableCatalogueCanBeRetriedAndUntrustedCardsAreExcluded()throws Exception{
        String catalog=fixture("catalogue");int[] requests={0};
        FranceTv source=new FranceTv(url->requests[0]++==0?"<html>Maintenance</html>":catalog);
        try{source.catalogue();fail("La panne doit être signalée");}catch(java.io.IOException expected){assertTrue(expected.getMessage().contains("france.tv"));}
        assertEquals(1,source.catalogue().size());
        assertTrue(FranceTv.parseCatalogue(catalog.replace("/films/films-drame/","//evil.test/films/films-drame/")).isEmpty());
    }
    @Test public void checksAnotherReplayWhenTheFirstHasTheSameTitleButWrongYear()throws Exception{
        String catalog=fixture("catalogue"),detail=fixture("detail").replace("2026-11-06T22:36:26+01:00","2000-01-01T00:00:00Z").replace("2026-11-13T22:36:26+01:00","2100-01-01T00:00:00Z");
        String duplicate=catalog.replace("8981998","99999");
        String wrong=detail.replace("8981998","99999").replace("1997","2010");
        FranceTv source=new FranceTv(url->url.equals("https://www.france.tv/films/")?duplicate+catalog:url.contains("99999")?wrong:detail);
        FranceTv.Entry result=source.find(movie(),false);assertNotNull(result);assertEquals(URL,result.url);
    }
}
