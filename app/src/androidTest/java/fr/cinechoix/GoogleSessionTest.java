package fr.cinechoix;

import android.test.InstrumentationTestCase;

@SuppressWarnings("deprecation")
public class GoogleSessionTest extends InstrumentationTestCase {
    private android.content.Context context;
    @Override protected void setUp()throws Exception{
        super.setUp();context=getInstrumentation().getTargetContext();context.getSharedPreferences("google_drive",0).edit().clear().commit();
    }
    public void testRefreshTokenIsEncryptedAndSurvivesReopening()throws Exception{
        GoogleSession session=new GoogleSession(context);assertFalse(session.connected());session.save("private-refresh-token");
        assertTrue(new GoogleSession(context).connected());assertEquals("private-refresh-token",new GoogleSession(context).read());
        for(Object value:context.getSharedPreferences("google_drive",0).getAll().values())assertFalse(value.toString().contains("private-refresh-token"));
    }
    public void testDisconnectKeepsMoviePreferencesAndHistory()throws Exception{
        Prefs prefs=new Prefs(context);Movie.Filters f=new Movie.Filters();f.providers.add(234);prefs.filters(f);
        prefs.history.like(42,"Film aimé");prefs.history();
        GoogleSession session=new GoogleSession(context);session.save("refresh");session.clear();
        assertFalse(session.connected());assertEquals("",session.read());
        assertTrue(new Prefs(context).filters().providers.contains(234));assertTrue(new Prefs(context).history.liked().containsKey(42));
        assertFalse(Backup.encode(prefs.filters(),prefs.history).contains("refresh"));
    }
    public void testCorruptedSessionIsNotTreatedAsAValidToken()throws Exception{
        GoogleSession session=new GoogleSession(context);session.save("refresh");
        context.getSharedPreferences("google_drive",0).edit().putString("refresh","broken").commit();
        try{session.read();fail();}catch(java.io.IOException expected){}
    }
    @Override protected void tearDown()throws Exception{
        context.getSharedPreferences("google_drive",0).edit().clear().commit();context.getSharedPreferences("cinechoix",0).edit().clear().commit();super.tearDown();
    }
}
