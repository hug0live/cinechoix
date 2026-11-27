package fr.cinechoix;

import org.json.*;
import org.junit.Test;
import java.io.*;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.*;

public class BackupTest {
    private String sample()throws Exception{
        Movie.Filters f=new Movie.Filters();f.providers.add(234);f.providers.add(FranceTv.PROVIDER);
        f.genres.add(18);f.maxRuntime=120;f.minYear=1980;f.maxYear=2026;
        History h=new History();h.like(42,"Un film aimé");h.classify(42,"Un film aimé","seen");h.classify(43,"Autre film","rejected");
        return Backup.encode(f,h);
    }
    private Backup read(String s)throws IOException{return Backup.read(new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8)));}
    @Test public void tmdbTokenRoundTripsOnlyThroughDrive()throws Exception{
        String drive=Backup.encodeDrive(new Movie.Filters(),new History(),"sample-tmdb-token");
        assertEquals("sample-tmdb-token",Backup.readDrive(new ByteArrayInputStream(drive.getBytes(StandardCharsets.UTF_8))).tmdbToken);
        assertNull(read(drive).tmdbToken);
        assertNull(Backup.readDrive(new ByteArrayInputStream(sample().getBytes(StandardCharsets.UTF_8))).tmdbToken);
    }
    private void invalid(String s)throws Exception{
        try{read(s);fail("Le fichier doit être refusé");}catch(IOException expected){}
    }
    @Test public void roundTripPreservesFiltersHistoryAndUndo()throws Exception{
        Backup b=read(sample());assertEquals("FR",b.filters.region);assertEquals(120,b.filters.maxRuntime);
        assertEquals(1980,b.filters.minYear);assertEquals(2026,b.filters.maxYear);
        assertTrue(b.filters.providers.contains(FranceTv.PROVIDER));assertTrue(b.filters.genres.contains(18));
        assertTrue(b.history.liked().containsKey(42));assertTrue(b.history.excluded().contains(43));
        assertTrue(b.history.undo());assertFalse(b.history.entries.containsKey(43));
        assertFalse(new JSONObject(sample()).has("token"));
    }
    @Test public void rejectsMalformedIncompleteAndFutureFiles()throws Exception{
        invalid("pas un JSON");invalid("{}");invalid(new JSONObject(sample()).put("version",2).toString());
        invalid(new JSONObject(sample()).put("app","autre-app").toString());
        JSONObject j=new JSONObject(sample());j.remove("history");invalid(j.toString());
        j=new JSONObject(sample());j.getJSONObject("filters").remove("providers");invalid(j.toString());
    }
    @Test public void rejectsInvalidCriteriaAndHistory()throws Exception{
        JSONObject j=new JSONObject(sample());j.getJSONObject("filters").put("runtime",-1);invalid(j.toString());
        j=new JSONObject(sample());j.getJSONObject("filters").put("minYear",2027);invalid(j.toString());
        j=new JSONObject(sample());j.getJSONObject("filters").put("region","google");invalid(j.toString());
        j=new JSONObject(sample());j.getJSONObject("filters").put("runtime","120");invalid(j.toString());
        j=new JSONObject(sample());j.getJSONObject("history").getJSONArray("entries").getJSONObject(0).put("status","unknown");invalid(j.toString());
        j=new JSONObject(sample());j.getJSONObject("history").getJSONArray("entries").getJSONObject(0).put("liked","true");invalid(j.toString());
        j=new JSONObject(sample());JSONArray entries=j.getJSONObject("history").getJSONArray("entries");entries.put(entries.getJSONObject(0));invalid(j.toString());
    }
    @Test public void rejectsOversizedFiles()throws Exception{
        byte[] bytes=new byte[2*1024*1024+1];java.util.Arrays.fill(bytes,(byte)' ');
        try{Backup.read(new ByteArrayInputStream(bytes));fail();}catch(IOException expected){assertTrue(expected.getMessage().contains("volumineux"));}
    }
    @Test public void limitsBackupDepthAndAcceptsBracketsInText()throws Exception{
        JSONObject root=new JSONObject(sample());
        JSONObject entry=root.getJSONObject("history").getJSONArray("entries").getJSONObject(0);
        entry.put("title","Un film [avec des crochets] et « {des accolades} »");
        assertEquals(2,read(root.toString()).history.entries.size());
        JSONArray nested=new JSONArray();
        for(int level=0;level<40;level++)nested=new JSONArray().put(nested);
        root.put("extra",nested);
        invalid(root.toString());
    }
    @Test public void validatesOptionalTasteFieldsWithoutRejectingOldBackups()throws Exception{
        JSONObject root=new JSONObject(sample());JSONObject entry=root.getJSONObject("history").getJSONArray("entries").getJSONObject(0);
        entry.put("disliked","false");invalid(root.toString());
        entry.put("disliked",true);invalid(root.toString());
        entry.put("disliked",false).put("genres",new JSONArray("[18,18]"));invalid(root.toString());
        entry.put("genres",new JSONArray("[-1]"));invalid(root.toString());
        entry.put("genres",new JSONArray("[18,878]"));
        assertTrue(read(root.toString()).history.liked().containsKey(42));
    }
}
