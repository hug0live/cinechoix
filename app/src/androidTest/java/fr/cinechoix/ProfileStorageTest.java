package fr.cinechoix;

import android.test.InstrumentationTestCase;
import java.util.*;

@SuppressWarnings("deprecation")
public class ProfileStorageTest extends InstrumentationTestCase {
    private android.content.Context context;
    @Override protected void setUp()throws Exception{
        super.setUp();context=getInstrumentation().getTargetContext();clean();
    }
    private void clean()throws Exception{
        Profiles profiles=new Profiles(context);
        java.security.KeyStore keys=java.security.KeyStore.getInstance("AndroidKeyStore");keys.load(null);
        for(Profiles.Profile p:profiles.list()){
            context.getSharedPreferences(Profiles.storage("cinechoix",p.id),0).edit().clear().commit();
            context.getSharedPreferences(Profiles.storage("google_drive",p.id),0).edit().clear().commit();
            if(!p.id.equals("default"))keys.deleteEntry(Profiles.storage("cinechoix_google_drive",p.id));
        }
        context.getSharedPreferences("profiles",0).edit().clear().commit();
    }
    public void testExistingDataAndGoogleConnectionRemainInPrincipal()throws Exception{
        Prefs old=new Prefs(context);old.token("legacy");Movie.Filters f=new Movie.Filters();f.providers.add(8);old.filters(f);
        old.history.like(42,"Ancien favori");old.history();new GoogleSession(context).save("legacy-refresh");
        Profiles profiles=new Profiles(context);assertEquals(1,profiles.list().size());assertEquals("Famille",profiles.current().name);
        Prefs principal=new Prefs(context,profiles.current().id);assertEquals("legacy",principal.token());assertTrue(principal.history.liked().containsKey(42));
        assertEquals("legacy-refresh",new GoogleSession(context,profiles.current().id).read());
    }
    public void testSettingsHistoryGoogleAndRestoreAreIsolated()throws Exception{
        Profiles profiles=new Profiles(context);Profiles.Profile alice=profiles.create("Alice"),bob=profiles.create("Bob");
        Prefs a=new Prefs(context,alice.id),b=new Prefs(context,bob.id);
        assertEquals("",b.token());
        a.token("alice-token");Movie.Filters f=new Movie.Filters();f.providers.add(8);f.genres.add(18);f.region="GB";f.maxRuntime=100;a.filters(f);
        Movie favourite=new Movie(42,"Film Alice");favourite.genres.add(18);a.history.like(favourite);a.history();
        b.token("bob-token");assertTrue(b.filters().providers.isEmpty());assertTrue(b.history.entries.isEmpty());assertEquals("FR",b.filters().region);
        Movie other=new Movie(43,"Film Bob");other.genres.add(27);b.history.like(other);b.history();
        Movie drama=new Movie(1,"Drame");drama.genres.add(18);Movie horror=new Movie(2,"Horreur");horror.genres.add(27);
        assertTrue(new Suggestions(null,new Prefs(context,alice.id).history).ranking().compare(drama,horror)<0);
        assertTrue(new Suggestions(null,new Prefs(context,bob.id).history).ranking().compare(drama,horror)>0);
        GoogleSession ga=new GoogleSession(context,alice.id),gb=new GoogleSession(context,bob.id);ga.save("alice-refresh");gb.save("bob-refresh");ga.clear();
        assertFalse(ga.connected());assertEquals("bob-refresh",new GoogleSession(context,bob.id).read());assertFalse(new GoogleSession(context).connected());
        String json=Backup.encode(a.filters(),a.history);
        b.restore(Backup.read(new java.io.ByteArrayInputStream(json.getBytes(java.nio.charset.StandardCharsets.UTF_8))));
        assertTrue(new Prefs(context,bob.id).history.liked().containsKey(42));assertEquals("bob-token",new Prefs(context,bob.id).token());
        assertTrue(new Prefs(context,alice.id).history.liked().containsKey(42));assertEquals("bob-refresh",gb.read());
        profiles.select(bob.id);assertEquals(bob.id,new Profiles(context).current().id);
    }
    public void testNamesAreUniqueAndDriveIdentitySurvivesAnotherDevice()throws Exception{
        Profiles profiles=new Profiles(context);Profiles.Profile alice=profiles.create(" Alice ");assertEquals("Alice",alice.name);
        for(String invalid:Arrays.asList("", "  ","ALICE","Famille","a\nb",String.join("",Collections.nCopies(41,"a")))){
            try{profiles.create(invalid);fail("Nom invalide accepté");}catch(java.io.IOException expected){}
        }
        String key=alice.driveKey();context.getSharedPreferences("profiles",0).edit().clear().commit();
        assertEquals(key,new Profiles(context).create("alice").driveKey());
        assertEquals("default",new Profiles(context).list().get(0).driveKey());
        try{Profiles.storage("cinechoix","../x");fail();}catch(IllegalArgumentException expected){}
    }
    @Override protected void tearDown()throws Exception{clean();super.tearDown();}
}
