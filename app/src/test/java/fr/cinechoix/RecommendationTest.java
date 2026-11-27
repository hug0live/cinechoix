package fr.cinechoix;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class RecommendationTest {
    private Movie movie(int id,double rating,int votes,int year,int... genres){
        Movie m=new Movie(id,"Film "+id);m.release=year+"-01-01";m.rating=rating;m.votes=votes;m.runtime=100;
        for(int genre:genres)m.genres.add(genre);m.providers.add(new Movie.Provider(8,"Netflix"));return m;
    }
    private Movie.Filters filters(){Movie.Filters f=new Movie.Filters();f.providers.add(8);return f;}
    private static class Source implements Suggestions.Source {
        final List<Movie> discovery,related;
        Source(List<Movie> discovery,List<Movie> related){this.discovery=discovery;this.related=related;}
        public Suggestions.Page discover(int page,Movie.Filters f){return new Suggestions.Page(page==1?discovery:Collections.emptyList(),1);}
        public Suggestions.Page recommendations(int seed,int page){return new Suggestions.Page(related,1);}
        public Movie details(int id,Movie.Filters f){for(Movie m:discovery)if(m.id==id)return m;for(Movie m:related)if(m.id==id)return m;throw new AssertionError("Film inconnu "+id);}
    }
    private List<Integer> ids(List<Movie> films){List<Integer> ids=new ArrayList<>();for(Movie m:films)ids.add(m.id);return ids;}
    @Test public void sharedFilmEntersTheQueueEvenWhenAbsentFromDiscovery()throws Exception{
        Movie shared=movie(7,7,1000,2020);
        shared.providers.clear();
        Source source=new Source(Collections.singletonList(movie(8,9,1000,2020)),Collections.emptyList()){
            @Override public Movie details(int id,Movie.Filters f){return id==7?shared:super.details(id,f);}
        };
        Map<Integer,String> shares=Collections.singletonMap(7,"alice");
        Suggestions engine=new Suggestions(source,new History(),shares);
        List<Movie> first=engine.next(filters(),Collections.emptySet(),"2026-11-13",2);
        assertEquals(Arrays.asList(7,8),ids(first));
        assertEquals("alice",first.get(0).sharedBy);
        History history=new History();history.classify(shared,"seen",false);
        assertEquals(Collections.singletonList(8),ids(new Suggestions(source,history,shares)
            .next(filters(),Collections.emptySet(),"2026-11-13",2)));
    }
    @Test public void fillsFiveSlotsThenLoadsOnlyTheReplacement()throws Exception{
        List<Movie> films=new ArrayList<>();for(int i=1;i<=7;i++)films.add(movie(i,7,1000,2020));
        List<Integer> checked=new ArrayList<>();
        Source source=new Source(films,Collections.emptyList()){
            @Override public Movie details(int id,Movie.Filters f){checked.add(id);return super.details(id,f);}
        };
        Suggestions engine=new Suggestions(source,new History());
        assertEquals(Arrays.asList(1,2,3,4,5),ids(engine.next(filters(),Collections.emptySet(),"2026-11-13",5)));
        engine.acknowledge();
        assertEquals(Collections.singletonList(6),ids(engine.next(filters(),Collections.emptySet(),"2026-11-13",1)));
        assertEquals(Arrays.asList(1,2,3,4,5,6),checked);
    }
    @Test public void cataloguePagesKeepGenresForPersonalRanking()throws Exception{
        org.json.JSONObject json=new org.json.JSONObject("{\"id\":1,\"title\":\"Film\",\"genre_ids\":[18,27]}");
        Movie decoded=Catalogue.decode(json,new org.json.JSONObject(),"FR");
        assertEquals(new HashSet<>(Arrays.asList(18,27)),decoded.genres);
    }
    @Test public void absentOrMalformedRatingIsNotTreatedAsZeroWithManyVotes()throws Exception{
        org.json.JSONObject json=new org.json.JSONObject("{\"id\":1,\"title\":\"Film\",\"release_date\":\"2020-01-01\",\"vote_count\":100}");
        for(Object rating:new Object[]{null,org.json.JSONObject.NULL,"illisible"}){
            json.put("vote_average",rating);Movie m=Catalogue.decode(json,new org.json.JSONObject(),"FR");
            m.providers.add(new Movie.Provider(8,"Netflix"));
            assertTrue("Une note absente reste éligible",m.matches(filters(),"2026-11-13"));assertEquals(6.5,m.score(),0);
        }
    }
    @Test public void lowQualityRequiresBothABadRatingAndEnoughVotes(){
        Movie m=movie(1,3.99,100,2020);assertFalse(m.matches(filters(),"2026-11-13"));
        m.votes=99;assertTrue(m.matches(filters(),"2026-11-13"));
        m.votes=100;m.rating=4;assertTrue(m.matches(filters(),"2026-11-13"));
        m.votes=0;m.rating=0;assertTrue(m.matches(filters(),"2026-11-13"));
        m.votes=100;m.rating=Double.NaN;assertTrue(m.matches(filters(),"2026-11-13"));assertEquals(6.5,m.score(),0);
        m.rating=-1;assertTrue(m.matches(filters(),"2026-11-13"));assertEquals(6.5,m.score(),0);
    }
    @Test public void weightedRatingThenNewestYearBreakEqualPreferences()throws Exception{
        List<Movie> films=Arrays.asList(movie(1,9,1,2026),movie(2,7,1000,2000),movie(3,7,1000,2025),movie(4,3,100,2026));
        Suggestions engine=new Suggestions(new Source(films,Collections.emptyList()),new History());
        assertEquals(Arrays.asList(3,2,1),ids(engine.next(filters(),Collections.emptySet(),"2026-11-13",4)));
    }
    @Test public void prioritizesWellRatedFilmsAndUsesFeedbackForCloseScores()throws Exception{
        History history=new History();history.like(movie(91,7,100,2020,27));
        history.classify(movie(92,7,100,2020,18),"seen",false);
        history.classify(movie(93,7,100,2020,35),"rejected",null);
        List<Movie> films=Arrays.asList(movie(4,8,1000,2020,18),movie(3,8,1000,2020,35),movie(2,8,1000,2020,99),movie(1,5,1000,2020,27));
        Movie related=movie(5,7.9,1000,2020,27);
        Suggestions engine=new Suggestions(new Source(films,Collections.singletonList(related)),history);
        List<Movie> first=engine.next(filters(),Collections.emptySet(),"2026-11-13",4);
        assertEquals(Arrays.asList(5,2,3,4),ids(first));
        assertEquals("Parce que vous aimez Film 91",first.get(0).reason);
    }
    @Test public void blendsBothSourcesBeforePickingTheFirstFour()throws Exception{
        History h=new History();h.like(99,"Favori ancien");
        List<Movie> related=Arrays.asList(movie(1,5,1000,2020),movie(2,5,1000,2020),movie(3,5,1000,2020),movie(4,5,1000,2020));
        List<Movie> discovery=Arrays.asList(movie(5,8,1000,2020),movie(1,5,1000,2020));
        Suggestions engine=new Suggestions(new Source(discovery,related),h);
        assertEquals(Arrays.asList(5,1,2,3),ids(engine.next(filters(),Collections.emptySet(),"2026-11-13",4)));
    }
    @Test public void neutralLegacyHistoryDoesNotBecomeADislike()throws Exception{
        History h=new History("{\"entries\":[{\"id\":99,\"title\":\"Ancien\",\"status\":\"seen\",\"liked\":false,\"genres\":[18]}]}");
        List<Movie> films=Arrays.asList(movie(1,7,1000,2021,18),movie(2,7,1000,2020,27));
        assertEquals(Arrays.asList(1,2),ids(new Suggestions(new Source(films,Collections.emptyList()),h).next(filters(),Collections.emptySet(),"2026-11-13",4)));
    }
    @Test public void historyAndCriteriaStillExcludeFilmsDespiteHighAffinity()throws Exception{
        History h=new History();Movie favourite=movie(99,9,1000,2020,18);h.like(favourite);h.classify(movie(1,9,1000,2020,18),"seen",true);h.classify(movie(2,9,1000,2020,18),"rejected",null);
        Movie wrong=movie(3,9,1000,2020,18);wrong.runtime=130;
        Movie.Filters f=filters();f.maxRuntime=120;
        List<Movie> films=Arrays.asList(favourite,movie(1,9,1000,2020,18),movie(2,9,1000,2020,18),wrong,movie(4,6,1000,2020,18));
        assertEquals(Collections.singletonList(4),ids(new Suggestions(new Source(films,Collections.emptyList()),h).next(f,h.excluded(),"2026-11-13",4)));
    }
    @Test public void newFeedbackReranksPendingFilmsWithoutRestartingDiscovery()throws Exception{
        List<Movie> films=new ArrayList<>();for(int i=1;i<=8;i++)films.add(movie(i,7,1000,2020,i==6 || i==8?27:18));
        List<Integer> pages=new ArrayList<>();
        Source source=new Source(films,Collections.emptyList()){
            @Override public Suggestions.Page discover(int page,Movie.Filters f){pages.add(page);return super.discover(page,f);}
        };
        History h=new History();Suggestions engine=new Suggestions(source,h);
        assertEquals(Arrays.asList(1,2,3,4),ids(engine.next(filters(),Collections.emptySet(),"2026-11-13",4)));engine.acknowledge();
        h.classify(films.get(0),"seen",false);engine.update(h);
        assertEquals(Arrays.asList(6,8,5,7),ids(engine.next(filters(),Collections.emptySet(),"2026-11-13",4)));
        assertEquals(Collections.singletonList(1),pages);
    }
}
