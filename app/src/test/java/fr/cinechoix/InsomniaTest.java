package fr.cinechoix;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class InsomniaTest {
    private static final String URL="https://www.canalplus.com/cinema/maniac-cop/h/9641802_50780";
    private String fixture(String name)throws Exception{
        try(java.io.InputStream in=getClass().getResourceAsStream("/insomnia/"+name+".html")){
            return new String(in.readAllBytes(),StandardCharsets.UTF_8);
        }
    }
    @Test public void catalogueIncludesOnlyInsomniaFilmsWithTrustedLinks()throws Exception{
        List<ReplayCatalogue.Card> cards=Insomnia.parseCatalogue(fixture("catalogue"));
        assertEquals(1,cards.size());assertEquals("Maniac Cop",cards.get(0).title);assertEquals(URL,cards.get(0).url);
        assertTrue(Insomnia.parseCatalogue(fixture("catalogue").replace("/cinema/maniac-cop/","//evil.test/cinema/maniac-cop/")).isEmpty());
        assertTrue(Insomnia.parseCatalogue("<html>Maintenance</html>").isEmpty());
    }
    @Test public void includesServerRenderedCardsAbsentFromTheHydratedPageState(){
        String card="<a aria-label=\"L&#x27;échine du Diable, Film Horreur, Sur Insomnia\" href=\"/cinema/l-echine-du-diable/h/123_50780\">Film</a>";
        List<ReplayCatalogue.Card> cards=Insomnia.parseCatalogue(card);assertEquals(1,cards.size());assertEquals("L'échine du Diable",cards.get(0).title);
        assertTrue(Insomnia.parseCatalogue(card.replace("Sur Insomnia","Sur Canal VOD")).isEmpty());
        assertTrue(Insomnia.parseCatalogue(card.replace("/cinema/","https://evil.test/cinema/")).isEmpty());
    }
    @Test public void detailChecksInsomniaIdentityRightsAndTmdbMatch()throws Exception{
        ReplayCatalogue.Entry movie=Insomnia.parseDetails(fixture("detail"),URL);assertNotNull(movie);
        assertEquals(1988,movie.year);assertEquals("William Lustig",movie.director);
        assertTrue(movie.available(Instant.parse("2026-11-07T12:00:00Z")));
        assertFalse(movie.available(Instant.parse("2027-03-31T00:00:00Z")));
        JSONObject tmdb=new JSONObject().put("id",14240).put("title","Maniac Cop").put("release_date","1988-05-13")
            .put("credits",new JSONObject().put("crew",new JSONArray().put(new JSONObject().put("job","Director").put("name","William Lustig"))));
        assertTrue(movie.matches(tmdb));assertFalse(movie.matches(tmdb.put("release_date","2008-01-01")));
    }
    @Test public void rejectsOtherChannelsWrongFilmAndUntrustedUrls()throws Exception{
        String html=fixture("detail");
        assertNull(Insomnia.parseDetails(html.replace("Insomnia","Canal VOD"),URL));
        assertNull(Insomnia.parseDetails(html,URL.replace("9641802","99999")));
        assertNull(Insomnia.parseDetails(html,URL.replace("www.canalplus.com","www.canalplus.com.evil.test")));
        assertNull(Insomnia.parseDetails(html,URL.replace("https:","http:")));
    }
}
