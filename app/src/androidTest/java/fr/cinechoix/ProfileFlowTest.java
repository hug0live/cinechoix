package fr.cinechoix;

import android.app.*;
import android.test.ActivityInstrumentationTestCase2;
import android.view.View;
import android.widget.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;

@SuppressWarnings({"deprecation","unchecked"})
public class ProfileFlowTest extends ActivityInstrumentationTestCase2<MainActivity> {
    public ProfileFlowTest(){super(MainActivity.class);}
    private MainActivity activity;private android.content.Context context;
    @Override protected void setUp()throws Exception{
        super.setUp();context=getInstrumentation().getTargetContext();context.getSharedPreferences("profiles",0).edit().clear().commit();
        context.getSharedPreferences("cinechoix",0).edit().clear().commit();context.getSharedPreferences("google_drive",0).edit().clear().commit();
        Prefs legacy=new Prefs(context);legacy.token("");legacy.history.like(42,"Principal");legacy.history();activity=getActivity();
    }
    private Object value(String name)throws Exception{Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(activity);}
    private void set(String name,Object value)throws Exception{Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);f.set(activity,value);}
    private void main(Runnable action){getInstrumentation().runOnMainSync(action);getInstrumentation().waitForIdleSync();}
    private AlertDialog dialog()throws Exception{return (AlertDialog)value("dialog");}
    private void choose(int index)throws Exception{
        assertTrue("Le choix de profil doit être affiché",(boolean)value("chooserVisible"));
        android.view.ViewGroup root=(android.view.ViewGroup)value("root"),page=(android.view.ViewGroup)root.getChildAt(0),cards=(android.view.ViewGroup)page.getChildAt(3);
        main(()->cards.getChildAt(index).performClick());
    }
    private void picker()throws Exception{
        Method m=MainActivity.class.getDeclaredMethod("profilePicker",boolean.class);m.setAccessible(true);
        main(()->{try{m.invoke(activity,false);}catch(Exception e){throw new RuntimeException(e);}});
    }
    private EditText input(View v){if(v instanceof EditText)return (EditText)v;if(v instanceof android.view.ViewGroup){android.view.ViewGroup g=(android.view.ViewGroup)v;for(int i=0;i<g.getChildCount();i++){EditText found=input(g.getChildAt(i));if(found!=null)return found;}}return null;}
    private Profiles.Profile alice()throws Exception{Profiles p=(Profiles)value("profiles");Profiles.Profile a=p.create("Alice");new Prefs(context,a.id).token("");return a;}
    public void testStartupRequiresAChoiceAndCreationKeepsPrincipal()throws Exception{
        assertTrue((boolean)value("chooserVisible"));assertNull(value("current"));choose(1);
        AlertDialog create=dialog();EditText name=input(create.getWindow().getDecorView());assertNotNull(name);
        main(()->{name.setText("Alice");create.getButton(AlertDialog.BUTTON_POSITIVE).performClick();});
        assertEquals("Alice",((Profiles.Profile)value("profile")).name);
        assertTrue(((Prefs)value("prefs")).history.entries.isEmpty());assertFalse(((GoogleSession)value("googleSession")).connected());
        assertTrue(new Prefs(context).history.liked().containsKey(42));
    }
    public void testSwitchClearsTheFilmQueueAndKeepsEachProfileState()throws Exception{
        choose(0);Profiles.Profile a=alice();picker();choose(1);
        main(()->{try{
            Prefs prefs=(Prefs)value("prefs");Movie.Filters f=new Movie.Filters();f.providers.add(8);f.maxRuntime=90;prefs.filters(f);
            prefs.history.like(43,"Alice");prefs.history();((GoogleSession)value("googleSession")).save("alice-refresh");
            Movie m=new Movie(10,"Ancienne fiche");m.release="2020-01-01";
            Method display=MainActivity.class.getDeclaredMethod("display",Movie.class);display.setAccessible(true);display.invoke(activity,m);
            ((Deque<Movie>)value("ready")).add(m);
        }catch(Exception e){throw new RuntimeException(e);}});
        picker();choose(0);assertEquals("default",((Profiles.Profile)value("profile")).id);
        assertNull(value("current"));assertTrue(((Deque<?>)value("ready")).isEmpty());assertTrue(((Set<?>)value("shown")).isEmpty());
        assertTrue(((Prefs)value("prefs")).history.liked().containsKey(42));assertFalse(((GoogleSession)value("googleSession")).connected());
        assertTrue(new Prefs(context,a.id).history.liked().containsKey(43));assertEquals(90,new Prefs(context,a.id).filters().maxRuntime);
        assertEquals("alice-refresh",new GoogleSession(context,a.id).read());
    }
    public void testRestoreTouchesOnlyTheActiveProfile()throws Exception{
        choose(0);Profiles.Profile a=alice();picker();choose(1);
        History imported=new History();imported.like(100,"Importé");
        Backup backup=Backup.read(new java.io.ByteArrayInputStream(Backup.encode(new Movie.Filters(),imported).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        Method restore=MainActivity.class.getDeclaredMethod("confirmRestore",Backup.class);restore.setAccessible(true);
        main(()->{try{restore.invoke(activity,backup);}catch(Exception e){throw new RuntimeException(e);}});
        java.util.ArrayList<View> labels=new java.util.ArrayList<>();dialog().getWindow().getDecorView().findViewsWithText(labels,"Alice",View.FIND_VIEWS_WITH_TEXT);assertFalse(labels.isEmpty());
        AlertDialog d=dialog();main(()->d.getButton(AlertDialog.BUTTON_POSITIVE).performClick());
        assertTrue(new Prefs(context,a.id).history.liked().containsKey(100));assertFalse(new Prefs(context).history.liked().containsKey(100));
        assertTrue(new Prefs(context).history.liked().containsKey(42));
    }
    public void testLateDriveFailureCannotDisconnectAnotherProfile()throws Exception{
        choose(0);Profiles.Profile a=alice();new GoogleSession(context).save("principal-refresh");new GoogleSession(context,a.id).save("alice-refresh");
        CountDownLatch entered=new CountDownLatch(1),release=new CountDownLatch(1);
        GoogleDrive fake=new GoogleDrive("client","secret",(url,method,type,body,bearer)->{
            entered.countDown();while(release.getCount()>0)try{release.await();}catch(InterruptedException ignored){}
            return new GoogleDrive.Response(400,"{\"error\":\"invalid_grant\"}");
        });
        set("drive",fake);Method save=MainActivity.class.getDeclaredMethod("saveDrive");save.setAccessible(true);
        main(()->{try{save.invoke(activity);}catch(Exception e){throw new RuntimeException(e);}});
        try{
            assertTrue(entered.await(5,TimeUnit.SECONDS));picker();choose(1);
        }finally{release.countDown();}
        ((ExecutorService)value("worker")).submit(()->{}).get(5,TimeUnit.SECONDS);getInstrumentation().waitForIdleSync();
        assertEquals(a.id,((Profiles.Profile)value("profile")).id);assertEquals("alice-refresh",new GoogleSession(context,a.id).read());
        assertTrue(((Prefs)value("prefs")).history.entries.isEmpty());
    }
    public void testFileResultFromAnotherProfileIsIgnored()throws Exception{
        choose(0);Profiles.Profile a=alice();set("pendingFileProfile","default");picker();choose(1);
        java.io.File file=new java.io.File(activity.getCacheDir(),"old-profile-backup.json");
        History h=new History();h.like(100,"Autre profil");
        java.nio.file.Files.write(file.toPath(),Backup.encode(new Movie.Filters(),h).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        try{
            Method result=MainActivity.class.getDeclaredMethod("onActivityResult",int.class,int.class,android.content.Intent.class);result.setAccessible(true);
            main(()->{try{result.invoke(activity,702,Activity.RESULT_OK,new android.content.Intent().setData(android.net.Uri.fromFile(file)));}catch(Exception e){throw new RuntimeException(e);}});
            assertNull(dialog());assertTrue(new Prefs(context,a.id).history.entries.isEmpty());assertTrue(new Prefs(context).history.liked().containsKey(42));
        }finally{file.delete();}
    }
    public void testActivityRecreationKeepsTheChosenProfile()throws Exception{
        choose(0);Profiles.Profile a=alice();picker();choose(1);
        Instrumentation.ActivityMonitor monitor=getInstrumentation().addMonitor(MainActivity.class.getName(),null,false);
        main(()->activity.recreate());Activity next=getInstrumentation().waitForMonitorWithTimeout(monitor,5000);getInstrumentation().removeMonitor(monitor);
        assertNotNull(next);activity=(MainActivity)next;getInstrumentation().waitForIdleSync();
        assertEquals(a.id,((Profiles.Profile)value("profile")).id);assertNull(dialog());assertTrue(((Prefs)value("prefs")).history.entries.isEmpty());
    }
    @Override protected void tearDown()throws Exception{
        getInstrumentation().runOnMainSync(activity::finish);
        for(Profiles.Profile p:new Profiles(context).list()){
            context.getSharedPreferences(Profiles.storage("cinechoix",p.id),0).edit().clear().commit();context.getSharedPreferences(Profiles.storage("google_drive",p.id),0).edit().clear().commit();
            if(!p.id.equals("default")){java.security.KeyStore keys=java.security.KeyStore.getInstance("AndroidKeyStore");keys.load(null);keys.deleteEntry(Profiles.storage("cinechoix_google_drive",p.id));}
        }
        context.getSharedPreferences("profiles",0).edit().clear().commit();super.tearDown();
    }
}
