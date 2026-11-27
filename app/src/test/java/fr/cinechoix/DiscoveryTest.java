package fr.cinechoix;

import org.junit.Test;
import java.io.IOException;
import java.util.*;
import static org.junit.Assert.*;

public class DiscoveryTest {
    Movie film(int id) {
        Movie m = new Movie(id, "Film " + id);
        m.release = "2020-01-01"; m.runtime = 110; m.genres.add(18);
        m.providers.add(new Movie.Provider(8, "Netflix"));
        return m;
    }
    Movie.Filters filters() {
        Movie.Filters f = new Movie.Filters(); f.providers.add(8); return f;
    }
    @Test public void onlySelectedSubscriptionOffersPass() {
        Movie m=film(1); Movie.Filters f=filters();
        assertTrue(m.matches(f, "2026-11-05"));
        m.providers.clear(); m.providers.add(new Movie.Provider(9,"Prime Video"));
        assertFalse(m.matches(f,"2026-11-05"));
    }
    @Test public void unknownRuntimeCannotPassAMaximumAndFiltersAreStrict() {
        Movie m=film(1); Movie.Filters f=filters(); f.maxRuntime=120; f.minYear=2010; f.maxYear=2022; f.genres.add(18);
        assertTrue(m.matches(f,"2026-11-05"));
        m.runtime=0; assertFalse(m.matches(f,"2026-11-05"));
        m.runtime=130; assertFalse(m.matches(f,"2026-11-05"));
        m.runtime=110; m.release="2009-01-01"; assertFalse(m.matches(f,"2026-11-05"));
        m.release="2020-01-01"; m.genres.clear(); assertFalse(m.matches(f,"2026-11-05"));
    }
    @Test public void adultFutureAndUnknownReleaseAreExcluded() {
        Movie m=film(1); Movie.Filters f=filters();
        m.adult=true; assertFalse(m.matches(f,"2026-11-05"));
        m.adult=false; m.release="2026-11-06"; assertFalse(m.matches(f,"2026-11-05"));
        m.release=""; assertFalse(m.matches(f,"2026-11-05"));
    }
    static class Source implements Suggestions.Source {
        int page=0, failures=0; boolean failDetails=false;
        public Suggestions.Page discover(int n,Movie.Filters f) {
            page=n; Movie m=new Movie(n,"Film "+n); return new Suggestions.Page(Collections.singletonList(m),3);
        }
        public Suggestions.Page recommendations(int id,int n) { return new Suggestions.Page(Collections.singletonList(new Movie(1,"Film 1")),1); }
        public Movie details(int id,Movie.Filters f) throws IOException {
            if(failDetails && failures++==0)throw new IOException("offline");
            Movie m=new Movie(id,"Film "+id); m.release="2020-01-01";m.providers.add(new Movie.Provider(8,"Netflix")); return m;
        }
    }
    @Test public void filteredPagesDoNotPretendTheCatalogueIsExhausted() throws Exception {
        Source s=new Source(); Suggestions engine=new Suggestions(s,new History());
        Set<Integer> excluded=new HashSet<>(Arrays.asList(1,2));
        List<Movie> first=engine.next(filters(),excluded,"2026-11-05",4);
        List<Movie> all=new ArrayList<>(first);
        engine.acknowledge();
        for(int i=0;i<4 && !engine.exhausted();i++){all.addAll(engine.next(filters(),excluded,"2026-11-05",4));engine.acknowledge();}
        assertEquals(1,all.size());assertEquals(3,all.get(0).id);assertEquals(3,s.page);
    }
    @Test public void failedDetailCanBeRetriedWithoutLosingTheFilm() throws Exception {
        Source s=new Source();s.failDetails=true; Suggestions engine=new Suggestions(s,new History());
        try { engine.next(filters(),Collections.emptySet(),"2026-11-05",4);fail("network error expected"); } catch(IOException expected) { }
        List<Movie> movies=engine.next(filters(),Collections.emptySet(),"2026-11-05",4);
        assertEquals(1,movies.get(0).id);
    }
    @Test public void mergesRecommendationsAndDiscoveryWithoutDuplicates() throws Exception {
        Source s=new Source();History history=new History();history.like(99,"Favori");Suggestions engine=new Suggestions(s,history);
        List<Movie> all=new ArrayList<>();
        for(int i=0;i<5 && !engine.exhausted();i++){all.addAll(engine.next(filters(),Collections.emptySet(),"2026-11-05",4));engine.acknowledge();}
        assertEquals(3,all.size());assertEquals("Parce que vous aimez Favori",all.get(0).reason);
        assertEquals(3,new HashSet<>(Arrays.asList(all.get(0).id,all.get(1).id,all.get(2).id)).size());
    }
    @Test public void heldKeysAndAnOldReleaseCannotClassifyTheNextCard() {
        RemoteKeys keys=new RemoteKeys();
        assertTrue(keys.down(21,0)); assertFalse(keys.down(21,1));
        assertFalse(keys.down(22,0)); keys.up(21);
        assertTrue(keys.down(22,0));keys.up(21); assertFalse(keys.down(22,0));
        keys.up(22); assertTrue(keys.down(21,0));
    }
    @Test public void windowFocusLossReleasesAKeyWhoseUpWentToAnotherWindow(){
        RemoteKeys keys=new RemoteKeys();assertTrue(keys.down(19,0));keys.reset();
        assertFalse(keys.down(22,1));assertTrue(keys.down(22,0));
    }
    @Test public void undeliveredBatchRemainsAvailableUntilAcknowledged() throws Exception {
        Suggestions engine=new Suggestions(new Source(),new History());
        List<Movie> first=engine.next(filters(),Collections.emptySet(),"2026-11-05",4);
        assertEquals(first.get(0).id,engine.next(filters(),Collections.emptySet(),"2026-11-05",4).get(0).id);
        engine.acknowledge();assertEquals(3,engine.next(filters(),Collections.emptySet(),"2026-11-05",4).get(0).id);
    }
    @Test public void interruptionAfterASuccessDoesNotDropTheResult() throws Exception {
        Source source=new Source(){
            boolean once=true;
            public Movie details(int id,Movie.Filters f)throws IOException{
                Movie m=super.details(id,f);if(once){once=false;Thread.currentThread().interrupt();}return m;
            }
        };
        Suggestions engine=new Suggestions(source,new History());
        try{engine.next(filters(),Collections.emptySet(),"2026-11-05",4);}catch(IOException expected){}finally{Thread.interrupted();}
        assertEquals(1,engine.next(filters(),Collections.emptySet(),"2026-11-05",4).get(0).id);
    }
}
