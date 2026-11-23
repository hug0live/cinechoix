package fr.cinechoix;
import org.junit.Test;
import org.json.JSONObject;
import org.json.JSONArray;
import java.util.*;
import static org.junit.Assert.*;

public class DataTest {
    @Test public void neutralOpinionPreservesKnownFeedbackAndGenreMetadata()throws Exception{
        Movie m=new Movie(1,"Alien");m.genres.add(27);m.genres.add(878);
        History h=new History();h.like(m);h.classify(m,"seen",null);
        assertTrue(h.entries.get(1).liked);assertFalse(h.entries.get(1).disliked);
        h.classify(m,"seen",false);h.classify(m,"seen",null);
        h=new History(h.encode());assertTrue(h.entries.get(1).disliked);assertEquals(2,h.entries.get(1).genres.size());
        m.genres.clear();assertEquals(2,h.entries.get(1).genres.size());
    }
    @Test public void explicitDislikeIsSavedAndUndoRestoresTheLike()throws Exception{
        History h=new History();h.like(1,"Alien");h.classify(1,"Alien","seen",false);
        JSONObject entry=new JSONObject(h.encode()).getJSONArray("entries").getJSONObject(0);
        assertTrue(entry.getBoolean("disliked"));
        h=new History(h.encode());assertTrue(h.undo());assertTrue(h.liked().containsKey(1));
    }
    @Test public void legacyNeutralStaysNeutralAndGenreFeedbackSurvivesRoundTrip()throws Exception{
        String legacy="{\"entries\":[{\"id\":1,\"title\":\"Alien\",\"status\":\"seen\",\"liked\":false}]}";
        JSONObject old=new JSONObject(new History(legacy).encode()).getJSONArray("entries").getJSONObject(0);
        assertFalse(old.getBoolean("disliked"));
        old.put("disliked",true).put("genres",new JSONArray("[27,878]"));
        History h=new History(new JSONObject().put("entries",new JSONArray().put(old)).toString());
        JSONObject saved=new JSONObject(h.encode()).getJSONArray("entries").getJSONObject(0);
        assertTrue(saved.getBoolean("disliked"));assertEquals(2,saved.getJSONArray("genres").length());
    }
    @Test public void trailersPreferFrenchThenOfficialAndRejectClipsAndUnsafeKeys()throws Exception{
        JSONArray videos=new JSONArray("[{\"site\":\"YouTube\",\"type\":\"Trailer\",\"iso_639_1\":\"en\",\"official\":true,\"name\":\"Official trailer\",\"key\":\"EN123456789\"},{\"site\":\"YouTube\",\"type\":\"Trailer\",\"iso_639_1\":\"en\",\"name\":\"Trailer VOST FR\",\"key\":\"NS123456789\"},{\"site\":\"YouTube\",\"type\":\"Trailer\",\"iso_639_1\":\"fr\",\"official\":true,\"name\":\"Bande-annonce VOSTFR\",\"key\":\"ST123456789\"},{\"site\":\"YouTube\",\"type\":\"Trailer\",\"iso_639_1\":\"fr\",\"name\":\"Bande-annonce française\",\"key\":\"FR123456789\"}]");
        JSONObject detail=new JSONObject().put("videos",new JSONObject().put("results",videos));
        Movie french=Catalogue.decode(detail,new JSONObject(),"FR");assertEquals("FR123456789",french.trailer);assertEquals(3,french.trailerLanguage);
        videos.put(new JSONObject("{\"site\":\"YouTube\",\"type\":\"Trailer\",\"iso_639_1\":\"fr\",\"official\":true,\"name\":\"Bande-annonce française officielle\",\"key\":\"OF123456789\"}"));
        assertEquals("OF123456789",Catalogue.decode(detail,new JSONObject(),"FR").trailer);
        videos.remove(4);videos.remove(3);assertEquals("ST123456789",Catalogue.decode(detail,new JSONObject(),"FR").trailer);
        videos.remove(2);Movie subtitled=Catalogue.decode(detail,new JSONObject(),"FR");assertEquals("NS123456789",subtitled.trailer);assertEquals(2,subtitled.trailerLanguage);
        videos.remove(1);Movie original=Catalogue.decode(detail,new JSONObject(),"FR");assertEquals("EN123456789",original.trailer);assertEquals(1,original.trailerLanguage);
        videos.getJSONObject(0).put("key","bad'key<script>");assertEquals("",Catalogue.decode(detail,new JSONObject(),"FR").trailer);
        videos.getJSONObject(0).put("key","EN123456789").put("type","Clip");assertEquals("",Catalogue.decode(detail,new JSONObject(),"FR").trailer);
        videos.getJSONObject(0).put("type","Trailer").put("site","Vimeo");assertEquals("",Catalogue.decode(detail,new JSONObject(),"FR").trailer);
        assertEquals("",Catalogue.decode(new JSONObject(),new JSONObject(),"FR").trailer);
    }
    @Test public void trailersRecognizeFrenchSubtitleLabelsBeforeOriginalVersion()throws Exception{
        for(String name:Arrays.asList("VOSTFR","VOST FR","Version sous-titrée FR","Version sous-titres français")){
            JSONArray videos=new JSONArray("[{\"site\":\"YouTube\",\"type\":\"Trailer\",\"iso_639_1\":\"en\",\"official\":true,\"name\":\"Official trailer\",\"key\":\"EN123456789\"}]");
            videos.put(new JSONObject().put("site","YouTube").put("type","Trailer").put("iso_639_1","en").put("name",name).put("key","ST123456789"));
            JSONObject detail=new JSONObject().put("videos",new JSONObject().put("results",videos));
            assertEquals(name,"ST123456789",Catalogue.decode(detail,new JSONObject(),"FR").trailer);
        }
    }
    @Test public void directFranceTvNeverBecomesATmdbOrAmazonSubscription(){
        Movie.Filters f=new Movie.Filters();f.providers.add(FranceTv.PROVIDER);f.providers.add(Insomnia.PROVIDER);f.providers.add(CineOcs.PROVIDER);f.providers.add(8);
        assertEquals(Collections.singleton(8),Catalogue.tmdbProviders(f));
        assertEquals(new HashSet<>(Arrays.asList(FranceTv.PROVIDER,Insomnia.PROVIDER,CineOcs.PROVIDER,8)),f.providers);
        assertNotNull(Platform.service(FranceTv.PROVIDER));
        assertNull(Platform.service(2535));
        assertTrue(Platform.matches("France.tv","fr.francetv.pluzz"));
        assertFalse(Platform.matches("France.tv","com.amazon.amazonvideo.livingroom"));
        assertFalse(Platform.matches("France TV Amazon Channel","fr.francetv.pluzz"));
    }
    @Test public void providerMenuContainsRequestedServicesWithoutPlanDuplicates()throws Exception{
        JSONArray items=new JSONArray();
        for(int id:new int[]{1796,2100,2303,350,1899,147,531,8,119,381,337,582,1825,234,2535,685,1735,2670})items.put(new JSONObject().put("provider_id",id).put("provider_name","Service "+id));
        List<Movie.Provider> providers=Catalogue.decodeProviders(new JSONObject().put("results",items));
        List<Integer> ids=new ArrayList<>();List<String> names=new ArrayList<>();for(Movie.Provider p:providers){ids.add(p.id);names.add(p.name);}
        assertEquals(Arrays.asList(8,119,381,337,1899,147,531,350,234,2670),ids);
        assertEquals(Arrays.asList("Netflix","Amazon Prime Vidéo","Canal+","Disney+","HBO Max","M6+","Paramount+","Apple TV","Arte","Novo19"),names);
    }
    @Test public void serviceSelectionPreservesExistingPlanWithoutEnablingAnotherPlan(){
        List<Movie.Provider> choices=Arrays.asList(new Movie.Provider(8,"Netflix"),new Movie.Provider(119,"Prime"),new Movie.Provider(1899,"HBO"));
        Set<Integer> previous=new HashSet<>(Arrays.asList(1796,2100,234,582));
        assertEquals(new HashSet<>(Arrays.asList(1796,1899)),Platform.selection(previous,choices,new boolean[]{true,false,true}));
        assertEquals(Collections.singleton(1796),Platform.selection(Collections.emptySet(),Collections.singletonList(new Movie.Provider(1796,"Netflix")),new boolean[]{true}));
    }
    @Test public void onlyRequestedServicesAreKeptInAvailability()throws Exception{
        JSONArray offers=new JSONArray();
        for(int id:new int[]{8,119,381,337,1899,147,531,1796,2100,2303,350,234,2535,685,1735,2670,582,1825})offers.put(new JSONObject().put("provider_id",id).put("provider_name","Service "+id));
        JSONObject availability=new JSONObject().put("results",new JSONObject().put("FR",new JSONObject().put("flatrate",offers)));
        Movie m=Catalogue.decode(new JSONObject().put("id",1),availability,"FR");Set<Integer> ids=new HashSet<>();for(Movie.Provider p:m.providers)ids.add(p.id);
        assertEquals(new HashSet<>(Arrays.asList(8,119,381,337,1899,147,531,1796,2100,2303,350,234,2670)),ids);
    }
    @Test public void freeAndAdSupportedOffersIncludeArteAndNovoButNotPaidPlatforms()throws Exception{
        JSONObject country=new JSONObject()
            .put("free",new JSONArray().put(new JSONObject().put("provider_id",147)).put(new JSONObject().put("provider_id",8)).put(new JSONObject().put("provider_id",234)))
            .put("ads",new JSONArray().put(new JSONObject().put("provider_id",147)).put(new JSONObject().put("provider_id",119)).put(new JSONObject().put("provider_id",2670)))
            .put("rent",new JSONArray().put(new JSONObject().put("provider_id",531)));
        Movie m=Catalogue.decode(new JSONObject().put("id",1),new JSONObject().put("results",new JSONObject().put("FR",country)),"FR");
        Set<Integer> ids=new HashSet<>();for(Movie.Provider p:m.providers)ids.add(p.id);assertEquals(new HashSet<>(Arrays.asList(147,234,2670)),ids);
    }
    @Test public void rentalDoesNotBecomeIncludedSubscription() throws Exception {
        JSONObject detail=new JSONObject("{\"id\":1,\"title\":\"Alien\",\"runtime\":117,\"release_date\":\"1979-05-25\",\"genres\":[{\"id\":27}],\"adult\":false}");
        JSONObject availability=new JSONObject("{\"results\":{\"FR\":{\"rent\":[{\"provider_id\":8,\"provider_name\":\"Netflix\"}],\"flatrate\":[{\"provider_id\":9,\"provider_name\":\"Prime Video\"}]}}}");
        Movie m=Catalogue.decode(detail,availability,"FR");
        Movie.Filters f=new Movie.Filters();f.providers.add(8);
        assertFalse(m.matches(f,"2026-11-05"));
        f.providers.add(9);assertTrue(m.matches(f,"2026-11-05"));
        assertEquals(117,m.runtime);assertTrue(m.genres.contains(27));
    }
    @Test public void missingCountryAndMalformedIdentityAreNotSuggested() throws Exception {
        Movie m=Catalogue.decode(new JSONObject("{\"id\":1,\"title\":\"Film\"}"),new JSONObject("{\"results\":{\"US\":{\"flatrate\":[{\"provider_id\":8}]}}}"),"FR");
        assertTrue(m.providers.isEmpty());
        assertEquals(0,Catalogue.decode(new JSONObject(),new JSONObject(),"FR").id);
    }
    @Test public void badPosterPathAndTransportErrorsAreSafe() {
        assertEquals("",Catalogue.posterUrl("https://evil.invalid/image.jpg"));
        assertEquals("",Catalogue.posterUrl("/../secret.jpg"));
        assertEquals("https://image.tmdb.org/t/p/w342/abc.jpg",Catalogue.posterUrl("/abc.jpg"));
        assertEquals("",Catalogue.profileUrl("https://evil.invalid/person.jpg"));
        assertEquals("",Catalogue.profileUrl("/../secret.jpg"));
        assertEquals("https://image.tmdb.org/t/p/w185/person.webp",Catalogue.profileUrl("/person.webp"));
        assertTrue(Catalogue.httpError(401).contains("jeton"));
        assertTrue(Catalogue.httpError(429).contains("Limite"));
    }
    @Test public void decodesOptionalBackdropAndRejectsUnsafePaths()throws Exception{
        JSONObject detail=new JSONObject().put("backdrop_path","/film.jpg");
        assertEquals("/film.jpg",Catalogue.decode(detail,new JSONObject(),"FR").backdrop);
        assertEquals("",Catalogue.decode(new JSONObject(),new JSONObject(),"FR").backdrop);
        assertEquals(0,new Catalogue("").backdrop("/../secret.jpg").length);
    }
    @Test public void creditsKeepFirstFourActorsWithSafePortraitsInOrder()throws Exception{
        JSONArray cast=new JSONArray()
            .put(new JSONObject().put("name","Alice Martin").put("profile_path","/alice.jpg"))
            .put(new JSONObject().put("name","Sans portrait"))
            .put(new JSONObject().put("name","Chemin dangereux").put("profile_path","/../bad.jpg"))
            .put(new JSONObject().put("name","Benoît Durand").put("profile_path","/benoit.png"))
            .put(new JSONObject().put("profile_path","/sans-nom.jpg"))
            .put(new JSONObject().put("name","Chloé Petit").put("profile_path","/chloe.webp"))
            .put(new JSONObject().put("name","David Leroy").put("profile_path","/david.jpg"))
            .put(new JSONObject().put("name","Acteur en trop").put("profile_path","/cinquieme.jpg"));
        Movie movie=Catalogue.decode(new JSONObject().put("credits",new JSONObject().put("cast",cast)),new JSONObject(),"FR");
        assertEquals(4,movie.cast.size());assertEquals("Alice Martin",movie.cast.get(0).name);assertEquals("/alice.jpg",movie.cast.get(0).photo);
        assertEquals("Benoît Durand",movie.cast.get(1).name);assertEquals("/benoit.png",movie.cast.get(1).photo);
        assertEquals("Chloé Petit",movie.cast.get(2).name);assertEquals("/chloe.webp",movie.cast.get(2).photo);
        assertEquals("David Leroy",movie.cast.get(3).name);assertEquals("/david.jpg",movie.cast.get(3).photo);
    }
    @Test public void classificationAndLikesSurviveRestartAndUndoRestoresPreviousState() throws Exception {
        History h=new History();h.like(1,"Alien");h.classify(1,"Alien","seen");
        h=new History(h.encode());assertTrue(h.excluded().contains(1));assertEquals("Alien",h.liked().get(1));
        assertTrue(h.undo());assertFalse(h.excluded().contains(1));assertTrue(h.liked().containsKey(1));
        h.classify(2,"Film","rejected");h=new History(h.encode());assertTrue(h.undo());assertFalse(h.excluded().contains(2));
    }
    @Test public void seenIsNotLikedAndRemovingClassificationAllowsItAgain() throws Exception {
        History h=new History();h.classify(1,"Alien","seen");
        assertTrue(h.liked().isEmpty());h.remove(1);assertTrue(h.excluded().isEmpty());
    }
    @Test public void likingAnotherFilmDoesNotEraseTheLastClassificationUndo(){
        History h=new History();h.classify(1,"Alien","seen");h.like(2,"Arrival");
        assertTrue(h.undo());assertFalse(h.excluded().contains(1));assertTrue(h.liked().containsKey(2));
    }
    @Test public void undoKeepsALikeAddedAfterTheClassification(){
        History h=new History();h.classify(1,"Alien","seen");h.like(1,"Alien");
        assertTrue(h.undo());assertFalse(h.excluded().contains(1));assertTrue(h.liked().containsKey(1));
    }
    @Test public void seenAndLikedAreOneUndoableAction(){
        History h=new History();h.classify(1,"Alien","seen",true);
        assertTrue(h.excluded().contains(1));assertTrue(h.liked().containsKey(1));
        assertTrue(h.undo());assertTrue(h.excluded().isEmpty());assertTrue(h.liked().isEmpty());
    }
    @Test public void explicitNoRemovesAnExistingLikeAndUndoRestoresIt(){
        History h=new History();h.like(1,"Alien");h.classify(1,"Alien","seen",false);
        assertTrue(h.excluded().contains(1));assertFalse(h.liked().containsKey(1));
        assertTrue(h.undo());assertFalse(h.excluded().contains(1));assertTrue(h.liked().containsKey(1));
    }
}
