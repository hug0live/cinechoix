package fr.cinechoix;

import android.content.res.Configuration;
import android.test.ActivityInstrumentationTestCase2;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

@SuppressWarnings("deprecation")
public final class PhoneLayoutTest extends ActivityInstrumentationTestCase2<MainActivity>{
    public PhoneLayoutTest(){super(MainActivity.class);}
    private MainActivity activity;

    @Override protected void setUp()throws Exception{
        MainActivity.layoutOverride=true;super.setUp();getInstrumentation().getTargetContext().getSharedPreferences("profiles",0).edit().clear().commit();setActivityInitialTouchMode(false);activity=getActivity();
        getInstrumentation().runOnMainSync(()->{try{
            android.view.ViewGroup root=(android.view.ViewGroup)value(activity,"root"),page=(android.view.ViewGroup)root.getChildAt(0),cards=(android.view.ViewGroup)page.getChildAt(3);cards.getChildAt(0).performClick();
            android.app.AlertDialog offer=(android.app.AlertDialog)value(activity,"dialog");
            if(offer!=null)offer.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick();
            Prefs prefs=(Prefs)value(activity,"prefs");prefs.token("test-token");Movie.Filters filters=new Movie.Filters();filters.providers.add(8);filters.providers.add(337);prefs.filters(filters);
        }catch(Exception e){throw new RuntimeException(e);}});
    }

    public void testPhoneLayoutClassificationKeepsTelevisionsOnTvLayout(){
        assertTrue(MainActivity.usesPhoneLayout(Configuration.UI_MODE_TYPE_NORMAL,false));
        assertFalse(MainActivity.usesPhoneLayout(Configuration.UI_MODE_TYPE_TELEVISION,false));
        assertFalse(MainActivity.usesPhoneLayout(Configuration.UI_MODE_TYPE_NORMAL,true));
        float density=activity.getResources().getDisplayMetrics().density;
        for(int widthDp:new int[]{640,800}){
            int screen=Math.round(widthDp*density),available=screen-Math.round(52*density);
            int media=MainActivity.phoneMediaWidth(screen,Math.round(52*density));
            int poster=MainActivity.phonePosterWidth(available-media-Math.round(14*density));
            assertTrue(media>=Math.round(available*.60f));assertTrue(media<=Math.round(available*.65f));
            assertTrue("L’affiche doit rester visible sur un petit téléphone",poster>0);
        }
    }

    public void testLandscapePhoneUsesBalancedFilmSheet()throws Exception{
        Movie movie=movie(21);movie.cast.add(new Movie.Actor("Tim Robbins",""));movie.cast.add(new Movie.Actor("Morgan Freeman",""));movie.cast.add(new Movie.Actor("Un acteur au nom particulièrement long",""));movie.cast.add(new Movie.Actor("Viola Davis",""));display(movie);getInstrumentation().waitForIdleSync();
        android.view.ViewGroup media=(android.view.ViewGroup)value(activity,"media"),top=(android.view.ViewGroup)media.getParent(),detail=(android.view.ViewGroup)((android.view.View)value(activity,"title")).getParent();
        android.view.ViewGroup actions=(android.view.ViewGroup)value(activity,"actions"),platforms=(android.view.ViewGroup)value(activity,"platforms"),ratingRow=(android.view.ViewGroup)value(activity,"ratingRow"),cast=(android.view.ViewGroup)value(activity,"castRow");android.view.View gauge=(android.view.View)value(activity,"ratingGauge"),poster=(android.view.View)value(activity,"poster"),summary=(android.view.View)value(activity,"summary"),meta=(android.view.View)value(activity,"meta");
        android.widget.TextView profile=(android.widget.TextView)value(activity,"profileLabel");android.view.ViewGroup header=(android.view.ViewGroup)profile.getParent();assertEquals("↑  ⚙ · Famille",profile.getText().toString());assertEquals(android.view.Gravity.RIGHT,profile.getGravity()&android.view.Gravity.HORIZONTAL_GRAVITY_MASK);assertEquals(header.getWidth(),profile.getRight());assertTrue(profile.hasOnClickListeners());
        assertEquals(0,top.indexOfChild(media));assertEquals(1,top.indexOfChild(detail));assertSame(detail,((android.view.View)value(activity,"summary")).getParent());assertSame(header,actions.getParent());
        int expectedGauge=Math.round((activity.getResources().getDisplayMetrics().heightPixels<=Math.round(500*activity.getResources().getDisplayMetrics().density)?30:34)*activity.getResources().getDisplayMetrics().density);
        assertEquals(1,platforms.getChildCount());assertEquals(4,cast.getChildCount());assertEquals(expectedGauge,ratingRow.getLayoutParams().width);assertSame(((android.view.View)value(activity,"root")).getParent(),poster.getParent());assertEquals(android.view.View.VISIBLE,poster.getVisibility());
        int dp4=Math.round(4*activity.getResources().getDisplayMetrics().density);assertSame("Les plateformes doivent être superposées à la vidéo",media,platforms.getParent());assertSame("La note doit être superposée à la vidéo",media,ratingRow.getParent());
        assertTrue("Le casting doit rester dans sa colonne",cast.getBottom()<=detail.getHeight());for(int i=0;i<cast.getChildCount();i++){android.view.ViewGroup card=(android.view.ViewGroup)cast.getChildAt(i);android.widget.TextView name=(android.widget.TextView)card.getChildAt(card.getChildCount()-1);assertTrue("Le nom de l’acteur doit être visible",name.getHeight()>0);assertEquals(2,name.getMaxLines());assertTrue("Le nom de l’acteur ne doit pas être rogné : "+name.getBottom()+"/"+card.getHeight(),name.getBottom()<=card.getHeight());android.widget.LinearLayout.LayoutParams lp=(android.widget.LinearLayout.LayoutParams)card.getLayoutParams();assertEquals(i==cast.getChildCount()-1?0:dp4,lp.rightMargin);}assertTrue("La dernière carte acteur doit rester visible",cast.getChildAt(cast.getChildCount()-1).getRight()<=cast.getWidth());assertTrue("Le résumé doit garder au moins deux lignes",summary.getHeight()>=Math.round(32*activity.getResources().getDisplayMetrics().density));
    }

    public void testPhoneSettingsCueAndAccessibilityMatchGear()throws Exception{
        android.widget.TextView profile=(android.widget.TextView)value(activity,"profileLabel");
        assertEquals("Ouvrir les réglages du profil Famille",profile.getContentDescription());
        getInstrumentation().runOnMainSync(()->{try{
            ((Prefs)value(activity,"prefs")).filters(new Movie.Filters());
            Method restart=MainActivity.class.getDeclaredMethod("restart");restart.setAccessible(true);restart.invoke(activity);
        }catch(Exception e){throw new RuntimeException(e);}});
        assertEquals("Ouvrez Réglages ↑  ⚙, puis Plateformes.",((android.widget.TextView)value(activity,"summary")).getText().toString());
        getInstrumentation().runOnMainSync(profile::performClick);getInstrumentation().waitForIdleSync();
        assertTrue(((android.app.AlertDialog)value(activity,"dialog")).isShowing());
    }

    public void testLandscapePhoneHandlesLongCopyAndMissingOptionalContent()throws Exception{
        Movie movie=new Movie(22,"Le Seigneur des anneaux : La Communauté de l’anneau et le retour du très long titre");movie.release="2001-12-19";movie.runtime=178;movie.overview="Un résumé volontairement très long pour vérifier que la fiche mobile conserve tout son contenu sans écraser la vidéo et que le texte peut continuer à défiler lorsque plusieurs lignes sont nécessaires pour raconter correctement le film.";movie.rating=8.7;movie.votes=1000;movie.providers.add(new Movie.Provider(8,"Netflix"));movie.providers.add(new Movie.Provider(337,"Disney+"));display(movie);
        android.widget.TextView title=(android.widget.TextView)value(activity,"title"),summary=(android.widget.TextView)value(activity,"summary");android.view.ViewGroup cast=(android.view.ViewGroup)value(activity,"castRow"),platforms=(android.view.ViewGroup)value(activity,"platforms");
        assertEquals(2,title.getMaxLines());assertEquals(android.widget.TextView.AUTO_SIZE_TEXT_TYPE_UNIFORM,title.getAutoSizeTextType());assertTrue(title.getAutoSizeMinTextSize()<=Math.round(11*activity.getResources().getDisplayMetrics().scaledDensity));assertSame("Le résumé mobile appartient à la fiche de droite",title.getParent(),summary.getParent());assertEquals(Integer.MAX_VALUE,summary.getMaxLines());assertTrue(summary.isVerticalFadingEdgeEnabled());assertEquals(android.view.View.GONE,cast.getVisibility());
        int footprint=0;for(int i=0;i<platforms.getChildCount();i++){android.view.ViewGroup.MarginLayoutParams lp=(android.view.ViewGroup.MarginLayoutParams)platforms.getChildAt(i).getLayoutParams();footprint+=lp.width+lp.rightMargin;}assertEquals(2,platforms.getChildCount());assertTrue(footprint<=Math.round(100*activity.getResources().getDisplayMetrics().density));
    }

    public void testLandscapePhoneWithoutTrailerKeepsPosterAndSheetReadable()throws Exception{
        display(movie(23));getInstrumentation().waitForIdleSync();android.view.View poster=(android.view.View)value(activity,"poster"),media=(android.view.View)value(activity,"media"),detail=(android.view.View)((android.view.View)value(activity,"title")).getParent(),summary=(android.view.View)value(activity,"summary");android.view.ViewGroup actions=(android.view.ViewGroup)value(activity,"actions");
        int available=activity.getResources().getDisplayMetrics().widthPixels-Math.round(52*activity.getResources().getDisplayMetrics().density);
        assertSame(((android.view.View)value(activity,"root")).getParent(),poster.getParent());assertEquals(Math.round(available*.62f),media.getLayoutParams().width);assertTrue(detail.getWidth()>0);assertEquals(android.view.View.VISIBLE,actions.getVisibility());
        assertEquals(4,((android.view.ViewGroup)actions).getChildCount());int actionWidth=actions.getChildAt(0).getLayoutParams().width;
        for(int button=0;button<actions.getChildCount();button++){android.widget.TextView action=(android.widget.TextView)actions.getChildAt(button);assertEquals(actionWidth,action.getLayoutParams().width);assertEquals(Math.round(34*activity.getResources().getDisplayMetrics().density),action.getLayoutParams().height);assertEquals(12f,action.getTextSize()/activity.getResources().getDisplayMetrics().scaledDensity,.1f);assertTrue(action.getPaint().measureText(action.getText().toString())<=action.getWidth()-action.getPaddingLeft()-action.getPaddingRight());if(!action.getText().toString().equals("Regarder")){android.graphics.drawable.GradientDrawable background=(android.graphics.drawable.GradientDrawable)action.getBackground();assertEquals(0xff263349,background.getColor().getDefaultColor());}}
        assertTrue(summary.getHeight()>=Math.round(32*activity.getResources().getDisplayMetrics().density));
    }

    public void testActionsMoveOverTheFullscreenTrailerAndReturnToTheHeader()throws Exception{
        android.view.View root=(android.view.View)value(activity,"root"),poster=(android.view.View)value(activity,"poster"),actions=(android.view.View)value(activity,"actions");
        android.view.ViewParent header=actions.getParent();
        Method layout=MainActivity.class.getDeclaredMethod("trailerLayout",boolean.class);layout.setAccessible(true);
        getInstrumentation().runOnMainSync(()->{try{
            layout.invoke(activity,true);
            assertSame(root.getParent(),actions.getParent().getParent());
            assertEquals(android.view.View.INVISIBLE,root.getVisibility());
            assertEquals(android.view.View.GONE,poster.getVisibility());
            layout.invoke(activity,false);
            assertSame(header,actions.getParent());
            assertEquals(android.view.View.VISIBLE,poster.getVisibility());
        }catch(Exception e){throw new RuntimeException(e);}});
    }

    public void testResizeRecreatesAdaptiveActions()throws Exception{
        try{
            if(activity.getResources().getDisplayMetrics().widthPixels<Math.round(900*activity.getResources().getDisplayMetrics().density)){MainActivity initialWide=resize("wm size reset");assertNotNull(initialWide);activity=initialWide;}
            MainActivity small=resize("wm size 720x1280");assertNotNull("Le passage sous 900 dp doit reconstruire l’écran",small);activity=small;assertEquals(4,((android.view.ViewGroup)value(activity,"actions")).getChildCount());
            MainActivity wide=resize("wm size reset");assertNotNull("Le retour au grand écran doit reconstruire l’écran",wide);activity=wide;assertEquals(4,((android.view.ViewGroup)value(activity,"actions")).getChildCount());
        }finally{shell("wm size reset");}
    }

    private Movie movie(int id){Movie m=new Movie(id,"Film mobile "+id);m.release="1994-09-10";m.runtime=140;m.overview="Résumé mobile complet.";m.rating=8.7;m.votes=1000;m.providers.add(new Movie.Provider(8,"Netflix"));return m;}
    private void display(Movie movie){try{Method method=MainActivity.class.getDeclaredMethod("display",Movie.class);method.setAccessible(true);getInstrumentation().runOnMainSync(()->{try{method.invoke(activity,movie);}catch(Exception e){throw new RuntimeException(e);}});}catch(Exception e){throw new RuntimeException(e);}}
    private MainActivity resize(String command)throws Exception{android.app.Instrumentation.ActivityMonitor monitor=getInstrumentation().addMonitor(MainActivity.class.getName(),null,false);shell(command);MainActivity next=(MainActivity)getInstrumentation().waitForMonitorWithTimeout(monitor,5000);getInstrumentation().removeMonitor(monitor);getInstrumentation().waitForIdleSync();return next;}
    private void shell(String command)throws Exception{try(android.os.ParcelFileDescriptor descriptor=getInstrumentation().getUiAutomation().executeShellCommand(command);java.io.FileInputStream input=new java.io.FileInputStream(descriptor.getFileDescriptor())){byte[] buffer=new byte[128];while(input.read(buffer)!=-1){}}}
    private Object value(Object target,String name)throws Exception{Field field=MainActivity.class.getDeclaredField(name);field.setAccessible(true);return field.get(target);}

    @Override protected void tearDown()throws Exception{MainActivity.layoutOverride=null;super.tearDown();}
}
