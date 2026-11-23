package fr.cinechoix;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.junit.Test;
import static org.junit.Assert.*;

public class CineOcsTest {
    private String fixture(String name)throws Exception{
        try(java.io.InputStream in=getClass().getResourceAsStream("/cine-ocs/"+name+".html")){
            return new String(in.readAllBytes(),StandardCharsets.UTF_8);
        }
    }
    @Test public void readsCineOcsCardsWithoutTreatingSubscriptionPromptsAsUnavailability()throws Exception{
        java.util.List<ReplayCatalogue.Card> cards=CineOcs.parseCatalogue(fixture("catalogue"));
        assertEquals(1,cards.size());assertEquals("Dracula",cards.get(0).title);
        assertTrue(Insomnia.parseCatalogue(fixture("catalogue")).isEmpty());
    }
    @Test public void replayRightsTakePrecedenceOverTheAlreadyFinishedBroadcast()throws Exception{
        String url=CineOcs.parseCatalogue(fixture("catalogue")).get(0).url;
        ReplayCatalogue.Entry movie=CineOcs.parseDetails(fixture("detail"),url);assertNotNull(movie);
        assertEquals(2025,movie.year);assertEquals("Luc Besson",movie.director);
        assertTrue("La diffusion est terminée mais le replay est encore disponible",movie.available(Instant.parse("2026-11-07T12:00:00Z")));
        assertFalse(movie.available(Instant.parse("2027-01-01T00:00:00Z")));
        assertNull(CineOcs.parseDetails(fixture("detail").replace("CINE+OCS","Canal VOD"),url));
        assertNull(CineOcs.parseDetails(fixture("detail"),url.replace("29533005","99999")));
    }
}
