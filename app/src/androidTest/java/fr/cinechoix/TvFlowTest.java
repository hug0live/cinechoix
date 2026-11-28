package fr.cinechoix;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Instrumentation.ActivityMonitor;
import android.test.ActivityInstrumentationTestCase2;
import android.view.KeyEvent;
import java.lang.reflect.*;
import java.util.Deque;

@SuppressWarnings("deprecation")
public class TvFlowTest extends ActivityInstrumentationTestCase2<MainActivity> {
    public TvFlowTest(){super(MainActivity.class);}
    private MainActivity activity;
    @Override protected void setUp()throws Exception{
        MainActivity.layoutOverride=false;super.setUp();getInstrumentation().getTargetContext().getSharedPreferences("profiles",0).edit().clear().commit();setActivityInitialTouchMode(false);activity=getActivity();
        activity.getSharedPreferences("google_drive",0).edit().clear().commit();
        getInstrumentation().runOnMainSync(()->{
            try{
                android.view.ViewGroup root=(android.view.ViewGroup)value(activity,"root");
                android.view.ViewGroup page=(android.view.ViewGroup)root.getChildAt(0),cards=(android.view.ViewGroup)page.getChildAt(3);cards.getChildAt(0).performClick();
                AlertDialog offer=(AlertDialog)value(activity,"dialog");
                if(offer!=null)offer.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
                Prefs prefs=(Prefs)value(activity,"prefs");prefs.token("test-token");
                Movie.Filters f=new Movie.Filters();f.providers.add(8);prefs.filters(f);
                Deque<Movie> ready=queue(activity);ready.clear();ready.add(movie(2));ready.add(movie(3));
                Method display=MainActivity.class.getDeclaredMethod("display",Movie.class);display.setAccessible(true);display.invoke(activity,movie(1));
            }catch(Exception e){throw new RuntimeException(e);}
        });
        getInstrumentation().waitForIdleSync();
    }
    private Movie movie(int id){Movie m=new Movie(id,"Film de test "+id);m.release="2020-01-01";m.runtime=110;m.overview="Une fiche de test pour vérifier la navigation à la télécommande, sans compte ni appel au catalogue.";m.providers.add(new Movie.Provider(8,"Netflix"));if(id==1){m.rating=7.4;m.votes=1250;}return m;}
    public void testKeepsFiveMoreFilmsReadyAfterAdvancing()throws Exception{
        java.util.List<Movie> films=new java.util.ArrayList<>();
        for(int id=11;id<=17;id++){Movie m=movie(id);m.trailerLanguage=3;films.add(m);}
        Suggestions.Source source=new Suggestions.Source(){
            public Suggestions.Page discover(int page,Movie.Filters f){return new Suggestions.Page(films,1);}
            public Suggestions.Page recommendations(int seed,int page){throw new AssertionError();}
            public Movie details(int id,Movie.Filters f){return films.get(id-11);}
        };
        getInstrumentation().runOnMainSync(()->{
            try{
                Method reset=MainActivity.class.getDeclaredMethod("resetEngine");reset.setAccessible(true);reset.invoke(activity);
                Field engine=MainActivity.class.getDeclaredField("suggestions");engine.setAccessible(true);
                engine.set(activity,new Suggestions(source,new History()));queue(activity).clear();
                Method next=MainActivity.class.getDeclaredMethod("next");next.setAccessible(true);next.invoke(activity);
            }catch(Exception e){throw new AssertionError(e);}
        });
        assertPreloadedRange(11,12,16);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        assertPreloadedRange(12,13,17);
    }
    private void assertPreloadedRange(int displayed,int first,int last)throws Exception{
        long deadline=android.os.SystemClock.uptimeMillis()+5000;
        java.util.List<Integer> ids=new java.util.ArrayList<>();
        do{
            getInstrumentation().runOnMainSync(()->{
                try{ids.clear();for(Movie m:queue(activity))ids.add(m.id);}
                catch(Exception e){throw new AssertionError(e);}
            });
            if(ids.size()==5)break;
            android.os.SystemClock.sleep(50);
        }while(android.os.SystemClock.uptimeMillis()<deadline);
        assertEquals(java.util.Arrays.asList(first,first+1,first+2,first+3,last),ids);
        assertRating(activity,"Film de test "+displayed);
    }
    private void assertRating(Activity screen,String expected){
        java.util.ArrayList<android.view.View> matches=new java.util.ArrayList<>();
        getInstrumentation().runOnMainSync(()->screen.getWindow().getDecorView().findViewsWithText(matches,expected,android.view.View.FIND_VIEWS_WITH_TEXT));
        assertFalse("La fiche doit afficher : "+expected,matches.isEmpty());
        assertEquals(expected,((android.widget.TextView)matches.get(0)).getText().toString());
    }
    public void testDisplaysAudienceRatingAsACircularGauge()throws Exception{
        android.view.ViewGroup row=(android.view.ViewGroup)value(activity,"ratingRow");assertEquals("La jauge remplace les étoiles et le texte séparé",1,row.getChildCount());
        android.view.View gauge=row.getChildAt(0);assertEquals("RatingGauge",gauge.getClass().getSimpleName());assertEquals(gauge.getWidth(),gauge.getHeight());
        Field score=gauge.getClass().getDeclaredField("score");score.setAccessible(true);assertEquals(7.4,score.getDouble(gauge),.01);
        assertEquals("Spectateurs TMDB : 7,4/10 · 1250 votes",gauge.getContentDescription().toString());
    }
    public void testTrailerStartsOnlyOnRequestAndKeepsPosterWhilePreparing()throws Exception{
        getInstrumentation().runOnMainSync(()->{try{
            Movie m=movie(1);m.trailer="M7lc1UVf-VE";m.trailerLanguage=3;
            Method display=MainActivity.class.getDeclaredMethod("display",Movie.class);display.setAccessible(true);display.invoke(activity,m);
            Trailer trailer=(Trailer)value(activity,"trailer");
            android.view.View poster=(android.view.View)value(activity,"poster");
            android.view.ViewGroup actions=(android.view.ViewGroup)value(activity,"actions");
            assertNull("Le bouton central est retiré de la fiche TV",value(activity,"playButton"));
            assertEquals(0,trailer.getChildCount());
            assertTrue(actions.getChildAt(actions.getChildCount()-1).performClick());
            assertEquals(1,trailer.getChildCount());
            assertEquals(android.view.View.VISIBLE,poster.getVisibility());assertEquals(android.view.View.GONE,trailer.getVisibility());
            androidx.media3.ui.PlayerView view=(androidx.media3.ui.PlayerView)trailer.getChildAt(0);
            assertFalse(view.isFocusable());assertFalse(view.getUseController());
            assertEquals(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MOVIE,view.getPlayer().getAudioAttributes().contentType);
            androidx.media3.common.TrackSelectionParameters policy=view.getPlayer().getTrackSelectionParameters();
            assertEquals(720,policy.maxVideoHeight);assertEquals(1280,policy.maxVideoWidth);
            assertEquals(30,policy.maxVideoFrameRate);assertEquals(3_000_000,policy.maxVideoBitrate);
            display.invoke(activity,movie(2));assertEquals(0,trailer.getChildCount());
            assertEquals(android.view.View.VISIBLE,poster.getVisibility());
        }catch(Exception e){throw new RuntimeException(e);}});
        assertRating(activity,"Film de test 2");
    }
    public void testUnavailableTrailerIsStruckThroughAndPlayDoesNothing()throws Exception{
        getInstrumentation().runOnMainSync(()->{try{
            Movie m=movie(10);m.youtubeSearched=true;
            Method display=MainActivity.class.getDeclaredMethod("display",Movie.class);display.setAccessible(true);display.invoke(activity,m);
            android.widget.TextView button=(android.widget.TextView)value(activity,"trailerAction");
            assertFalse(button.isEnabled());
            assertTrue((button.getPaintFlags() & android.graphics.Paint.STRIKE_THRU_TEXT_FLAG)!=0);
            activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MEDIA_PLAY));
            activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_MEDIA_PLAY));
            assertFalse(((Trailer)value(activity,"trailer")).hasRequest());
            display.invoke(activity,movie(11));assertTrue(button.isEnabled());
            assertEquals(0,button.getPaintFlags() & android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
        }catch(Exception e){throw new AssertionError(e);}});
    }
    public void testPlaybackFillsScreenAndBackRestoresFilm()throws Exception{
        getInstrumentation().runOnMainSync(()->{try{
            Movie m=(Movie)value(activity,"current");m.trailer="M7lc1UVf-VE";m.trailerLanguage=3;
            Trailer trailer=(Trailer)value(activity,"trailer");trailer.load(m);
            android.view.View poster=(android.view.View)value(activity,"poster"),root=(android.view.View)value(activity,"root"),actions=(android.view.View)value(activity,"actions");
            Method layout=MainActivity.class.getDeclaredMethod("trailerLayout",boolean.class);layout.setAccessible(true);
            trailer.setVisibility(android.view.View.VISIBLE);layout.invoke(activity,true);
            assertSame(root.getParent(),trailer.getParent());
            android.view.ViewGroup bar=(android.view.ViewGroup)actions.getParent();
            android.widget.TextView heading=(android.widget.TextView)value(activity,"playbackTitle");
            assertSame("Le titre est indépendant de la barre du bas",root.getParent(),heading.getParent());
            assertEquals(m.title,heading.getText().toString());assertTrue(heading.isShown());
            java.util.ArrayList<android.view.View> labels=new java.util.ArrayList<>();
            bar.findViewsWithText(labels,"Logo Cinéchoix",android.view.View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
            assertTrue(labels.stream().anyMatch(android.view.View::isShown));
            assertSame(root.getParent(),bar.getParent());
            assertEquals(-1,trailer.getLayoutParams().width);assertEquals(-1,trailer.getLayoutParams().height);
            assertEquals(android.view.View.GONE,poster.getVisibility());assertEquals(android.view.View.INVISIBLE,root.getVisibility());
            assertTrue(actions.isShown());
            android.view.ViewGroup buttons=(android.view.ViewGroup)actions;
            android.widget.TextView back=(android.widget.TextView)buttons.getChildAt(buttons.getChildCount()-1);
            assertEquals("↩  Retour",back.getText().toString());assertTrue(back.performClick());
            assertEquals(0,trailer.getChildCount());assertTrue(poster.isShown());assertTrue(root.isShown());assertSame(m,value(activity,"current"));
            assertEquals("▶  Bande-annonce",back.getText().toString());
            assertFalse(bar.isShown());assertFalse(heading.isShown());assertSame(root.getParent(),actions.getParent());
            trailer.load("");assertTrue(root.isShown());assertTrue(((android.view.View)value(activity,"trailerStatus")).isShown());
        }catch(Exception e){throw new RuntimeException(e);}});
    }
    public void testTrailerStopsWhenPlatformsAreCleared()throws Exception{
        getInstrumentation().runOnMainSync(()->{try{
            Movie m=movie(1);m.trailer="M7lc1UVf-VE";m.trailerLanguage=3;
            Method display=MainActivity.class.getDeclaredMethod("display",Movie.class);display.setAccessible(true);display.invoke(activity,m);((Trailer)value(activity,"trailer")).load(m);
            ((Prefs)value(activity,"prefs")).filters(new Movie.Filters());
            Method restart=MainActivity.class.getDeclaredMethod("restart");restart.setAccessible(true);restart.invoke(activity);
        }catch(Exception e){throw new RuntimeException(e);}});
        assertEquals(0,((android.view.ViewGroup)value(activity,"trailer")).getChildCount());
    }
    public void testNoPlatformShowsCentralGettingStartedMessage()throws Exception{
        getInstrumentation().runOnMainSync(()->{try{
            ((Prefs)value(activity,"prefs")).filters(new Movie.Filters());
            Method restart=MainActivity.class.getDeclaredMethod("restart");restart.setAccessible(true);restart.invoke(activity);
        }catch(Exception e){throw new RuntimeException(e);}});
        assertRating(activity,"Pour commencer, choisissez vos plateformes");
        assertRating(activity,"Ouvrez Réglages ↑, puis Plateformes.");
        assertNull("Aucune recherche ne doit démarrer sans plateforme",value(activity,"job"));
    }
    public void testProfileWithoutPlatformShowsCentralGettingStartedMessage()throws Exception{
        getInstrumentation().runOnMainSync(()->{try{
            ((Prefs)value(activity,"prefs")).filters(new Movie.Filters());
            Method use=MainActivity.class.getDeclaredMethod("useProfile",Profiles.Profile.class,android.os.Bundle.class);use.setAccessible(true);
            use.invoke(activity,value(activity,"profile"),null);
        }catch(Exception e){throw new RuntimeException(e);}});
        assertRating(activity,"Pour commencer, choisissez vos plateformes");
        assertRating(activity,"Ouvrez Réglages ↑, puis Plateformes.");
        assertNull("Aucune recherche ne doit démarrer sans plateforme",value(activity,"job"));
    }
    public void testTrailerRejectsUnsafeKeysAndIgnoresOldPlayerFailures()throws Exception{
        getInstrumentation().runOnMainSync(()->{try{
            Trailer trailer=(Trailer)value(activity,"trailer");trailer.load("https://evil.invalid/");assertEquals(0,trailer.getChildCount());
            trailer.load("M7lc1UVf-VE");android.view.View old=trailer.getChildAt(0);
            trailer.load("9aijfXkbkXg");android.view.View current=trailer.getChildAt(0);
            Method fallback=Trailer.class.getDeclaredMethod("fallback",android.view.View.class);fallback.setAccessible(true);
            fallback.invoke(trailer,old);assertSame(current,trailer.getChildAt(0));
            fallback.invoke(trailer,current);
            assertEquals(0,trailer.getChildCount());assertEquals(android.view.View.GONE,trailer.getVisibility());
        }catch(Exception e){throw new RuntimeException(e);}});
    }
    public void testFailedTmdbTrailerRetriesYoutubeOnce()throws Exception{
        Movie m=new Movie(101,"Aventures croisées");m.release="2026-05-01";m.trailer="e_DD_pMbjmI";m.trailerLanguage=3;
        Trailer trailer=(Trailer)value(activity,"trailer");
        getInstrumentation().runOnMainSync(()->trailer.load(m));getInstrumentation().waitForIdleSync();
        android.view.View failed=trailer.getChildAt(0);Method fallback=Trailer.class.getDeclaredMethod("fallback",android.view.View.class);fallback.setAccessible(true);
        getInstrumentation().runOnMainSync(()->{try{fallback.invoke(trailer,failed);}catch(Exception e){throw new RuntimeException(e);}});
        long deadline=android.os.SystemClock.uptimeMillis()+8000;while(!m.youtubeSearched && android.os.SystemClock.uptimeMillis()<deadline)android.os.SystemClock.sleep(100);
        assertTrue("Un échec TMDB doit lancer la recherche YouTube",m.youtubeSearched);assertFalse(m.trailer.isEmpty());
    }
    public void testPlayPauseRestartsTrailerAndIgnoresRepeat()throws Exception{
        getInstrumentation().runOnMainSync(()->{try{
            for(int code:new int[]{KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,KeyEvent.KEYCODE_MEDIA_PLAY,KeyEvent.KEYCODE_MEDIA_PAUSE}){
            Movie m=(Movie)value(activity,"current");m.trailer="M7lc1UVf-VE";m.trailerLanguage=3;
            Trailer trailer=(Trailer)value(activity,"trailer");trailer.load(m.trailer);
            Field busy=MainActivity.class.getDeclaredField("busy");busy.setAccessible(true);busy.setBoolean(activity,true);
            android.view.View old=trailer.getChildAt(0);
            activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,code));
            android.view.View restarted=trailer.getChildAt(0);
            assertNotSame("Lecture/Pause doit relancer la vidéo",old,restarted);
            activity.dispatchKeyEvent(new KeyEvent(0,0,KeyEvent.ACTION_DOWN,code,1));
            assertSame(restarted,trailer.getChildAt(0));
            activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,code));
            trailer.clear();
            activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,code));
            activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,code));
            assertEquals("Relance après la fin de la vidéo",1,trailer.getChildCount());
            assertSame(m,value(activity,"current"));
            }
        }catch(Exception e){throw new RuntimeException(e);}});
    }
    public void testPlayPauseWithoutTrailerOrInMenuDoesNothing()throws Exception{
        press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        assertRating(activity,"Film de test 1");
        assertEquals(0,((Trailer)value(activity,"trailer")).getChildCount());
        press(KeyEvent.KEYCODE_DPAD_UP);
        getInstrumentation().runOnMainSync(()->{try{
            ((Movie)value(activity,"current")).trailer="M7lc1UVf-VE";
            activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
            activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
            assertTrue(((AlertDialog)value(activity,"dialog")).isShowing());
            assertEquals(0,((Trailer)value(activity,"trailer")).getChildCount());
        }catch(Exception e){throw new RuntimeException(e);}});
    }
    public void testUnratedNextMovieDoesNotKeepPreviousRating(){
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        try{assertEquals("Spectateurs TMDB : note indisponible",((android.view.ViewGroup)value(activity,"ratingRow")).getChildAt(0).getContentDescription().toString());}
        catch(Exception e){throw new RuntimeException(e);}
    }
    public void testStatusIsHiddenOnFilmButConfigurationErrorIsVisible()throws Exception{
        android.widget.TextView status=(android.widget.TextView)value(activity,"status");
        assertEquals(android.view.View.GONE,status.getVisibility());
        getInstrumentation().runOnMainSync(()->{try{
            ((Prefs)value(activity,"prefs")).token("");
            Method configured=MainActivity.class.getDeclaredMethod("configured");configured.setAccessible(true);configured.invoke(activity);
        }catch(Exception e){throw new RuntimeException(e);}});
        assertEquals(android.view.View.VISIBLE,status.getVisibility());
        assertTrue(status.getText().toString().contains("jeton"));
    }
    public void testOnlyTruncatedSummaryScrollsAfterFifteenSeconds()throws Exception{
        Movie longMovie=movie(9);longMovie.youtubeSearched=true;
        longMovie.overview=String.join(" ",java.util.Collections.nCopies(80,"Un résumé suffisamment long pour dépasser la zone visible."));
        Method display=MainActivity.class.getDeclaredMethod("display",Movie.class);display.setAccessible(true);
        getInstrumentation().runOnMainSync(()->{try{display.invoke(activity,longMovie);}catch(Exception e){throw new RuntimeException(e);}});
        getInstrumentation().waitForIdleSync();android.widget.TextView summary=(android.widget.TextView)value(activity,"summary");
        assertTrue("Le texte complet doit rester disponible pour défiler",summary.getMaxLines()>6);
        assertTrue("Un résumé long doit avoir un fondu discret",summary.isVerticalFadingEdgeEnabled());
        assertTrue("Le fondu doit rester visible sans masquer le texte",summary.getVerticalFadingEdgeLength()>=Math.round(16*activity.getResources().getDisplayMetrics().density));
        android.animation.ObjectAnimator scroll=(android.animation.ObjectAnimator)value(activity,"summaryScroll");
        assertNotNull("Un résumé tronqué doit programmer son défilement",scroll);assertEquals(15000,scroll.getStartDelay());assertEquals(0,summary.getScrollY());
        Movie shortMovie=movie(10);shortMovie.youtubeSearched=true;shortMovie.overview="Résumé court.";
        getInstrumentation().runOnMainSync(()->{try{display.invoke(activity,shortMovie);}catch(Exception e){throw new RuntimeException(e);}});
        getInstrumentation().waitForIdleSync();assertNull("Un résumé complet ne doit pas défiler",value(activity,"summaryScroll"));assertEquals(0,summary.getScrollY());assertFalse("Le fondu natif ne doit rien afficher si le texte tient",summary.canScrollVertically(1));
    }
    public void testActionsAtBottomRemainOutsideTheFilmDetails()throws Exception{
        getInstrumentation().waitForIdleSync();
        android.view.View root=(android.view.View)value(activity,"root"),actions=(android.view.View)value(activity,"actions");
        assertSame(root.getParent(),actions.getParent());
        assertEquals(android.view.Gravity.BOTTOM,((android.widget.FrameLayout.LayoutParams)actions.getLayoutParams()).gravity);
        assertTrue(actions.getTop()>((android.view.View)value(activity,"body")).getBottom());
        android.widget.TextView profile=(android.widget.TextView)value(activity,"profileLabel");
        assertEquals("Famille",profile.getText().toString());
        android.view.ViewGroup badge=(android.view.ViewGroup)profile.getParent();
        assertEquals("F",((android.widget.TextView)badge.getChildAt(badge.indexOfChild(profile)+1)).getText().toString());
    }
    public void testSettingsOffersTitleSearch()throws Exception{
        Method menu=MainActivity.class.getDeclaredMethod("menu");menu.setAccessible(true);getInstrumentation().runOnMainSync(()->{try{menu.invoke(activity);}catch(Exception e){throw new RuntimeException(e);}});
        android.app.AlertDialog settings=(android.app.AlertDialog)value(activity,"dialog");assertEquals("Rechercher un film",settings.getListView().getAdapter().getItem(0).toString());
        getInstrumentation().runOnMainSync(()->settings.getListView().performItemClick(null,0,0));getInstrumentation().waitForIdleSync();
        assertEquals("Rechercher",((android.app.AlertDialog)value(activity,"dialog")).getButton(android.app.AlertDialog.BUTTON_POSITIVE).getText().toString());
    }
    public void testSearchResultLetsGridHandleTheClick()throws Exception{
        Movie movie=new Movie(123,"Film test");movie.release="2024-01-01";java.util.List<Movie> movies=java.util.Collections.singletonList(movie);
        Method results=MainActivity.class.getDeclaredMethod("showSearchResults",String.class,java.util.List.class);results.setAccessible(true);
        getInstrumentation().runOnMainSync(()->{try{results.invoke(activity,"film",movies);}catch(Exception e){throw new RuntimeException(e);}});getInstrumentation().waitForIdleSync();
        AlertDialog d=(AlertDialog)value(activity,"dialog");java.util.ArrayList<android.view.View> cards=new java.util.ArrayList<>();
        getInstrumentation().runOnMainSync(()->d.getWindow().getDecorView().findViewsWithText(cards,"Film test (2024)",android.view.View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION));
        assertEquals(1,cards.size());assertFalse("La carte ne doit pas intercepter le clic du GridView",cards.get(0).isFocusable());
    }
    public void testSearchGridShowsRemoteSelectionAndMovesIt()throws Exception{
        Movie first=new Movie(124,"Premier film");first.release="2024-01-01";Movie second=new Movie(125,"Deuxième film");second.release="2025-01-01";java.util.List<Movie> movies=java.util.Arrays.asList(first,second);
        Method results=MainActivity.class.getDeclaredMethod("showSearchResults",String.class,java.util.List.class);results.setAccessible(true);getInstrumentation().runOnMainSync(()->{try{results.invoke(activity,"film",movies);}catch(Exception e){throw new RuntimeException(e);}});getInstrumentation().waitForIdleSync();
        AlertDialog d=(AlertDialog)value(activity,"dialog");java.util.ArrayList<android.view.View> cards=new java.util.ArrayList<>();getInstrumentation().runOnMainSync(()->d.getWindow().getDecorView().findViewsWithText(cards,"Premier film (2024)",android.view.View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION));android.widget.GridView grid=(android.widget.GridView)cards.get(0).getParent();
        assertEquals(0,grid.getSelectedItemPosition());assertFalse("La sélection TV doit être visible",grid.getSelector() instanceof android.graphics.drawable.ColorDrawable && ((android.graphics.drawable.ColorDrawable)grid.getSelector()).getColor()==android.graphics.Color.TRANSPARENT);
        boolean[] opened={false};getInstrumentation().runOnMainSync(()->{grid.setOnItemClickListener((parent,view,position,id)->opened[0]=true);grid.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_RIGHT));grid.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_DPAD_RIGHT));grid.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_CENTER));grid.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_DPAD_CENTER));});
        assertEquals(1,grid.getSelectedItemPosition());assertTrue("OK doit sélectionner le film actif",opened[0]);
    }
    public void testUnavailableMovieDisablesWatchAction()throws Exception{
        Method display=MainActivity.class.getDeclaredMethod("display",Movie.class);display.setAccessible(true);Movie unavailable=movie(201);unavailable.providers.clear();unavailable.providers.add(new Movie.Provider(337,"Disney+"));
        getInstrumentation().runOnMainSync(()->{try{display.invoke(activity,unavailable);}catch(Exception e){throw new RuntimeException(e);}});
        android.widget.LinearLayout platforms=(android.widget.LinearLayout)value(activity,"platforms");android.widget.TextView watch=(android.widget.TextView)value(activity,"watchAction");
        assertEquals(1,platforms.getChildCount());assertEquals("Indisponible sur vos plateformes",((android.widget.TextView)platforms.getChildAt(0)).getText().toString());
        assertFalse(watch.isEnabled());assertEquals(0xffafbbcc,watch.getCurrentTextColor());assertEquals(0xff263349,((android.graphics.drawable.GradientDrawable)watch.getBackground()).getColor().getDefaultColor());
    }
    public void testAvailableMovieRestoresWatchAction()throws Exception{
        Method display=MainActivity.class.getDeclaredMethod("display",Movie.class);display.setAccessible(true);Movie unavailable=movie(202);unavailable.providers.clear();Movie available=movie(203);available.providers.add(new Movie.Provider(1796,"Netflix Standard with Ads"));
        getInstrumentation().runOnMainSync(()->{try{Prefs prefs=(Prefs)value(activity,"prefs");Movie.Filters filters=prefs.filters();filters.providers.add(1796);prefs.filters(filters);display.invoke(activity,unavailable);display.invoke(activity,available);}catch(Exception e){throw new RuntimeException(e);}});
        android.widget.LinearLayout platforms=(android.widget.LinearLayout)value(activity,"platforms");android.widget.TextView watch=(android.widget.TextView)value(activity,"watchAction");
        assertEquals("Les variantes d’une même plateforme ne doivent pas dupliquer le logo",1,platforms.getChildCount());assertTrue(watch.isEnabled());assertEquals(0xff101725,watch.getCurrentTextColor());assertEquals(0xffefcb85,((android.graphics.drawable.GradientDrawable)watch.getBackground()).getColor().getDefaultColor());
    }
    public void testProviderAliasCountsAsSelectedPlatform()throws Exception{
        Method display=MainActivity.class.getDeclaredMethod("display",Movie.class);display.setAccessible(true);Movie available=movie(204);available.providers.clear();available.providers.add(new Movie.Provider(1796,"Netflix Standard with Ads"));
        getInstrumentation().runOnMainSync(()->{try{display.invoke(activity,available);}catch(Exception e){throw new RuntimeException(e);}});
        android.widget.TextView watch=(android.widget.TextView)value(activity,"watchAction");assertTrue("Une variante Netflix reste une plateforme cochée",watch.isEnabled());
    }
    public void testLongTitleFitsInTheLeftColumn()throws Exception{
        String expected="Le Seigneur des anneaux : La Communauté de l’anneau";
        Movie longMovie=new Movie(11,expected);longMovie.release="2001-01-01";longMovie.overview="Résumé.";
        Method display=MainActivity.class.getDeclaredMethod("display",Movie.class);display.setAccessible(true);
        getInstrumentation().runOnMainSync(()->{try{display.invoke(activity,longMovie);}catch(Exception e){throw new RuntimeException(e);}});
        getInstrumentation().waitForIdleSync();android.widget.TextView title=(android.widget.TextView)value(activity,"title");
        assertEquals(android.view.Gravity.LEFT,title.getGravity()&android.view.Gravity.HORIZONTAL_GRAVITY_MASK);
        assertEquals(android.widget.TextView.AUTO_SIZE_TEXT_TYPE_UNIFORM,title.getAutoSizeTextType());
        assertEquals(expected.length(),title.getLayout().getLineEnd(title.getLineCount()-1));
    }
    public void testMetadataAndPlatformsStayInTheLeftColumn()throws Exception{
        android.view.View title=(android.view.View)value(activity,"title"),summary=(android.view.View)value(activity,"summary"),meta=(android.view.View)value(activity,"meta");
        android.view.ViewGroup detail=(android.view.ViewGroup)title.getParent();
        assertSame(detail,summary.getParent());assertSame(detail,meta.getParent());
        android.view.ViewGroup row=(android.view.ViewGroup)value(activity,"platformRatingRow");
        assertSame(detail,row.getParent());assertSame(row,((android.view.View)value(activity,"ratingRow")).getParent());
        assertSame(row,((android.view.View)value(activity,"platforms")).getParent());
        assertTrue(detail.indexOfChild(title)<detail.indexOfChild(meta));assertTrue(detail.indexOfChild(row)<detail.indexOfChild(summary));
    }
    public void testCastingSitsAtBottomRightOutsideTheSummaryColumn()throws Exception{
        Movie movie=movie(14);movie.providers.add(new Movie.Provider(337,"Disney+"));movie.cast.add(new Movie.Actor("Alice Martin",""));movie.cast.add(new Movie.Actor("Benoît Durand",""));movie.cast.add(new Movie.Actor("Chloé Petit",""));movie.cast.add(new Movie.Actor("David Leroy",""));
        Movie.Filters filters=((Prefs)value(activity,"prefs")).filters();filters.providers.add(337);((Prefs)value(activity,"prefs")).filters(filters);
        Method display=MainActivity.class.getDeclaredMethod("display",Movie.class);display.setAccessible(true);getInstrumentation().runOnMainSync(()->{try{display.invoke(activity,movie);}catch(Exception e){throw new RuntimeException(e);}});
        android.view.ViewGroup firstRow=(android.view.ViewGroup)value(activity,"platformRatingRow"),cast=(android.view.ViewGroup)value(activity,"castRow");
        android.view.ViewGroup platforms=(android.view.ViewGroup)value(activity,"platforms");android.view.View rating=(android.view.View)value(activity,"ratingRow"),gauge=(android.view.View)value(activity,"ratingGauge");
        assertSame(((android.widget.TextView)value(activity,"title")).getParent(),firstRow.getParent());
        android.view.ViewGroup column=(android.view.ViewGroup)cast.getParent();
        assertSame(value(activity,"media"),column.getParent());
        assertEquals(android.view.Gravity.END|android.view.Gravity.BOTTOM,((android.widget.FrameLayout.LayoutParams)column.getLayoutParams()).gravity);
        android.widget.ImageView portrait=(android.widget.ImageView)column.getChildAt(0);
        assertEquals(android.widget.ImageView.ScaleType.FIT_CENTER,portrait.getScaleType());
        android.widget.LinearLayout.LayoutParams portraitParams=(android.widget.LinearLayout.LayoutParams)portrait.getLayoutParams();
        assertEquals(portraitParams.topMargin,portraitParams.bottomMargin);
        assertTrue(column.indexOfChild(cast)>0);
        assertSame(firstRow,platforms.getParent());assertSame(firstRow,rating.getParent());
        int size=Math.round(56*activity.getResources().getDisplayMetrics().density);assertEquals(size,rating.getLayoutParams().width);assertEquals(size,rating.getLayoutParams().height);
        int footprint=0;for(int i=0;i<platforms.getChildCount();i++){android.view.ViewGroup.MarginLayoutParams lp=(android.view.ViewGroup.MarginLayoutParams)platforms.getChildAt(i).getLayoutParams();footprint+=lp.width+lp.rightMargin;}assertEquals(2,platforms.getChildCount());assertTrue("Deux plateformes doivent tenir dans les 100 dp restants",footprint<=Math.round(100*activity.getResources().getDisplayMetrics().density));
        assertEquals(4,cast.getChildCount());String[] names={"Alice Martin","Benoît Durand","Chloé Petit","David Leroy"};
        for(int i=0;i<names.length;i++){android.view.ViewGroup card=(android.view.ViewGroup)cast.getChildAt(i);assertEquals(2,card.getChildCount());assertEquals(names[i],card.getChildAt(0).getContentDescription().toString());assertEquals(names[i],((android.widget.TextView)card.getChildAt(1)).getText().toString());assertEquals(2,((android.widget.TextView)card.getChildAt(1)).getMaxLines());}
    }
    public void testStartingANewSearchClearsPreviousCast()throws Exception{
        Movie movie=movie(15);movie.cast.add(new Movie.Actor("Ancien acteur",""));Method display=MainActivity.class.getDeclaredMethod("display",Movie.class);display.setAccessible(true);Method restart=MainActivity.class.getDeclaredMethod("restart");restart.setAccessible(true);
        getInstrumentation().runOnMainSync(()->{try{display.invoke(activity,movie);((Prefs)value(activity,"prefs")).filters(new Movie.Filters());restart.invoke(activity);}catch(Exception e){throw new RuntimeException(e);}});
        android.view.ViewGroup cast=(android.view.ViewGroup)value(activity,"castRow");assertEquals(0,cast.getChildCount());assertEquals(android.view.View.GONE,cast.getVisibility());
    }
    public void testCastSurvivesMovieStateRestore()throws Exception{
        Movie movie=movie(15);movie.cast.add(new Movie.Actor("Alice Martin","/alice.jpg"));movie.cast.add(new Movie.Actor("Benoît Durand","/benoit.png"));movie.cast.add(new Movie.Actor("Chloé Petit","/chloe.webp"));movie.cast.add(new Movie.Actor("David Leroy","/david.jpg"));
        Field current=MainActivity.class.getDeclaredField("current");current.setAccessible(true);current.set(activity,movie);android.os.Bundle saved=new android.os.Bundle();
        Method save=MainActivity.class.getDeclaredMethod("onSaveInstanceState",android.os.Bundle.class),restore=MainActivity.class.getDeclaredMethod("restoreMovie",android.os.Bundle.class);save.setAccessible(true);restore.setAccessible(true);
        getInstrumentation().runOnMainSync(()->{try{save.invoke(activity,saved);restore.invoke(activity,saved.getBundle("movie"));}catch(Exception e){throw new RuntimeException(e);}});
        Movie restored=(Movie)value(activity,"current");assertEquals(4,restored.cast.size());assertEquals("Alice Martin",restored.cast.get(0).name);assertEquals("/alice.jpg",restored.cast.get(0).photo);assertEquals("David Leroy",restored.cast.get(3).name);assertEquals("/david.jpg",restored.cast.get(3).photo);
    }
    public void testPlatformBadgeUsesBundledLogoAndKeepsAccessibleName()throws Exception{
        Object row=value(activity,"platforms");assertTrue("Les plateformes doivent avoir leurs propres badges",row instanceof android.widget.LinearLayout);
        android.widget.LinearLayout badges=(android.widget.LinearLayout)row;assertEquals(1,badges.getChildCount());
        assertTrue(badges.getChildAt(0) instanceof android.widget.FrameLayout);
        android.widget.FrameLayout badge=(android.widget.FrameLayout)badges.getChildAt(0);assertEquals("Netflix",badge.getContentDescription().toString());
        assertEquals(1,badge.getChildCount());assertTrue(badge.getChildAt(0) instanceof android.widget.ImageView);
        assertTrue(badge.getBackground() instanceof android.graphics.drawable.GradientDrawable);
        assertTrue(((android.graphics.drawable.GradientDrawable)badge.getBackground()).getCornerRadius()>=Math.round(10*activity.getResources().getDisplayMetrics().density));
        assertEquals("Le badge compact doit rester lisible à côté de la note",Math.round(42*activity.getResources().getDisplayMetrics().density),badge.getLayoutParams().width);
    }
    public void testFilmArtworkCoversTheScreenBehindTheDetails()throws Exception{
        android.widget.ImageView poster=(android.widget.ImageView)value(activity,"poster");
        android.view.View root=(android.view.View)value(activity,"root"),scrim=(android.view.View)value(activity,"artworkScrim");
        assertSame(root.getParent(),poster.getParent());assertEquals(android.widget.ImageView.ScaleType.CENTER_CROP,poster.getScaleType());
        assertEquals(root.getWidth(),poster.getWidth());assertEquals(root.getHeight(),poster.getHeight());assertTrue(scrim.isShown());
    }
    public void testPlatformSelectionIsSortedAndBulkChoicesWaitForSave()throws Exception{
        getInstrumentation().runOnMainSync(()->{try{
            Movie.Filters filters=((Prefs)value(activity,"prefs")).filters();
            java.util.List<Movie.Provider> providers=java.util.Arrays.asList(
                new Movie.Provider(2670,"Novo19"),new Movie.Provider(1796,"Netflix"),
                new Movie.Provider(FranceTv.PROVIDER,"France.tv"),new Movie.Provider(234,"Arte"),
                new Movie.Provider(147,"M6+"),new Movie.Provider(119,"Amazon Prime Vidéo"),
                new Movie.Provider(CineOcs.PROVIDER,"Ciné+OCS (Canal+)"),new Movie.Provider(381,"Canal+"));
            Method open=MainActivity.class.getDeclaredMethod("showProviders",java.util.List.class,Movie.Filters.class);
            open.setAccessible(true);open.invoke(activity,providers,filters);
        }catch(Exception e){throw new RuntimeException(e);}});
        getInstrumentation().waitForIdleSync();
        getInstrumentation().runOnMainSync(()->{try{
            AlertDialog d=(AlertDialog)value(activity,"dialog");android.widget.ListView list=d.getListView();
            String[] expected={"Amazon Prime Vidéo","Arte","Canal+","Ciné+OCS (Canal+)","France.tv","M6+","Netflix","Novo19"};
            for(int i=0;i<expected.length;i++){
                assertTrue(list.getAdapter().getItem(i).toString().startsWith(expected[i]));
                assertEquals(i==6,list.isItemChecked(i));
            }
            java.util.ArrayList<android.view.View> buttons=new java.util.ArrayList<>();
            d.getWindow().getDecorView().findViewsWithText(buttons,"Cocher les gratuites",android.view.View.FIND_VIEWS_WITH_TEXT);
            assertEquals(1,buttons.size());assertTrue("Le raccourci doit être visible",buttons.get(0).getGlobalVisibleRect(new android.graphics.Rect()));buttons.get(0).performClick();
            for(int i=0;i<expected.length;i++)assertEquals(i==1||i==4||i==5||i==6||i==7,list.isItemChecked(i));
            assertTrue(d.getButton(AlertDialog.BUTTON_POSITIVE).hasFocus());
            buttons.clear();d.getWindow().getDecorView().findViewsWithText(buttons,"Tout cocher",android.view.View.FIND_VIEWS_WITH_TEXT);
            assertEquals(1,buttons.size());assertTrue("Le raccourci doit être visible",buttons.get(0).getGlobalVisibleRect(new android.graphics.Rect()));buttons.get(0).performClick();
            for(int i=0;i<expected.length;i++)assertTrue(list.isItemChecked(i));
            list.performItemClick(null,0,list.getAdapter().getItemId(0));assertFalse(list.isItemChecked(0));
            d.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
            assertEquals(java.util.Collections.singleton(8),new java.util.HashSet<>(new Prefs(activity).filters().providers));
        }catch(Exception e){throw new RuntimeException(e);}});
        getInstrumentation().waitForIdleSync();
    }
    private Backup backup()throws Exception{
        Movie.Filters f=new Movie.Filters();f.region="BE";f.maxRuntime=90;f.providers.add(234);f.genres.add(18);
        History h=new History();h.like(42,"Film sauvegardé");h.classify(43,"Déjà vu","seen");
        return Backup.read(new java.io.ByteArrayInputStream(Backup.encode(f,h).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }
    public void testGoogleDriveConnectionIsAvailableWithoutAFilePicker()throws Exception{
        Method open=MainActivity.class.getDeclaredMethod("backups");open.setAccessible(true);
        getInstrumentation().runOnMainSync(()->{try{open.invoke(activity);
            AlertDialog d=(AlertDialog)value(activity,"dialog");assertEquals("Google Drive",d.getListView().getAdapter().getItem(0));
            d.getListView().performItemClick(null,0,0);
        }catch(Exception e){throw new RuntimeException(e);}});
        getInstrumentation().waitForIdleSync();
        AlertDialog d=(AlertDialog)value(activity,"dialog");assertNotNull(d);
        assertEquals("Se connecter à Google",d.getListView().getAdapter().getItem(0));
    }
    public void testGoogleCodeIsReadableAndCancellationDoesNotConnect()throws Exception{
        GoogleDrive.Code code=new GoogleDrive.Code("device","WWWWWWWWWWWWWWW","https://www.google.com/device",android.os.SystemClock.elapsedRealtime()+60000,5);
        java.util.concurrent.atomic.AtomicInteger calls=new java.util.concurrent.atomic.AtomicInteger();
        GoogleDrive fake=new GoogleDrive("client","secret",(url,method,type,body,bearer)->{calls.incrementAndGet();return new GoogleDrive.Response(428,"{\"error\":\"authorization_pending\"}");});
        Method show=MainActivity.class.getDeclaredMethod("showGoogleCode",GoogleDrive.Code.class);show.setAccessible(true);
        getInstrumentation().runOnMainSync(()->{try{
            Field field=MainActivity.class.getDeclaredField("drive");field.setAccessible(true);field.set(activity,fake);show.invoke(activity,code);
        }catch(Exception e){throw new RuntimeException(e);}});
        getInstrumentation().waitForIdleSync();AlertDialog d=(AlertDialog)value(activity,"dialog");
        java.util.ArrayList<android.view.View> matches=new java.util.ArrayList<>();
        getInstrumentation().runOnMainSync(()->d.getWindow().getDecorView().findViewsWithText(matches,code.userCode,android.view.View.FIND_VIEWS_WITH_TEXT));
        assertEquals(1,matches.size());assertEquals(code.userCode,((android.widget.TextView)matches.get(0)).getText().toString());
        java.util.ArrayList<android.view.View> codes=new java.util.ArrayList<>();
        getInstrumentation().runOnMainSync(()->d.getWindow().getDecorView().findViewsWithText(codes,"QR code de connexion Google",android.view.View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION));
        assertEquals("Un QR code doit être visible",1,codes.size());
        android.widget.ImageView qr=(android.widget.ImageView)codes.get(0);android.graphics.Rect visible=new android.graphics.Rect();
        assertTrue(qr.getGlobalVisibleRect(visible));assertEquals(qr.getWidth(),visible.width());assertEquals(qr.getHeight(),visible.height());
        assertTrue(qr.getWidth()>=Math.round(280*activity.getResources().getDisplayMetrics().density));
        android.graphics.Bitmap bitmap=((android.graphics.drawable.BitmapDrawable)qr.getDrawable()).getBitmap();
        int width=bitmap.getWidth(),height=bitmap.getHeight();int[] pixels=new int[width*height];bitmap.getPixels(pixels,0,width,0,0,width,height);
        com.google.zxing.BinaryBitmap scan=new com.google.zxing.BinaryBitmap(new com.google.zxing.common.HybridBinarizer(new com.google.zxing.RGBLuminanceSource(width,height,pixels)));
        assertEquals(code.qrUrl(),new com.google.zxing.qrcode.QRCodeReader().decode(scan).getText());
        assertEquals(android.graphics.Color.WHITE,bitmap.getPixel(0,0));
        clickDialogButton(AlertDialog.BUTTON_NEGATIVE);
        Method poll=MainActivity.class.getDeclaredMethod("pollGoogle",AlertDialog.class,GoogleDrive.Code.class);poll.setAccessible(true);
        getInstrumentation().runOnMainSync(()->{try{poll.invoke(activity,d,code);}catch(Exception e){throw new RuntimeException(e);}});
        getInstrumentation().waitForIdleSync();assertEquals(0,calls.get());assertFalse(new GoogleSession(activity).connected());
    }
    private void awaitBackupTask()throws Exception{
        long end=android.os.SystemClock.uptimeMillis()+5000;
        while(android.os.SystemClock.uptimeMillis()<end && (boolean)value(activity,"busy"))android.os.SystemClock.sleep(50);
        getInstrumentation().waitForIdleSync();assertFalse((boolean)value(activity,"busy"));
    }
    public void testSavingTmdbTokenBacksUpToConnectedDriveAndRestoreNeedsConfirmation()throws Exception{
        Backup sample=backup();String content=Backup.encode(sample.filters,sample.history);
        java.util.concurrent.atomic.AtomicReference<String> upload=new java.util.concurrent.atomic.AtomicReference<>();
        GoogleDrive fake=new GoogleDrive("client","secret",(url,method,type,body,bearer)->{
            if(url.endsWith("/token"))return new GoogleDrive.Response(200,"{\"access_token\":\"access\",\"token_type\":\"Bearer\"}");
            assertEquals("access",bearer);
            if(url.contains("cinechoixFolder"))return new GoogleDrive.Response(200,"{\"files\":[{\"id\":\"folder\"}]}");
            if(method.equals("POST")){upload.set(body);return new GoogleDrive.Response(200,"{\"id\":\"saved-file\"}");}
            if(url.contains("alt=media"))return new GoogleDrive.Response(200,content);
            return new GoogleDrive.Response(200,"{\"files\":[{\"id\":\"saved-file\",\"name\":\"cinechoix-test.json\",\"createdTime\":\"2026-11-08T12:00:00Z\"}]}");
        });
        getInstrumentation().runOnMainSync(()->{try{
            Field field=MainActivity.class.getDeclaredField("drive");field.setAccessible(true);field.set(activity,fake);
            new GoogleSession(activity).save("private-refresh");
            Method access=MainActivity.class.getDeclaredMethod("access");access.setAccessible(true);access.invoke(activity);
            ((AlertDialog)value(activity,"dialog")).getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        }catch(Exception e){throw new RuntimeException(e);}});
        awaitBackupTask();assertNotNull(upload.get());assertTrue(upload.get().contains("\"app\":\"fr.cinechoix\""));assertFalse(upload.get().contains("\"tmdbToken\""));assertFalse(upload.get().contains("test-token"));assertFalse(upload.get().contains("private-refresh"));
        assertNull("Une sauvegarde réussie doit revenir au film",value(activity,"dialog"));
        getInstrumentation().runOnMainSync(()->{try{
            Method menu=MainActivity.class.getDeclaredMethod("googleMenu");menu.setAccessible(true);menu.invoke(activity);
            ((AlertDialog)value(activity,"dialog")).getListView().performItemClick(null,1,1);
        }catch(Exception e){throw new RuntimeException(e);}});
        awaitBackupTask();AlertDialog list=(AlertDialog)value(activity,"dialog");assertEquals(1,list.getListView().getAdapter().getCount());
        getInstrumentation().runOnMainSync(()->list.getListView().performItemClick(null,0,0));
        awaitBackupTask();assertEquals(java.util.Collections.singleton(8),new Prefs(activity).filters().providers);assertTrue(new Prefs(activity).history.entries.isEmpty());
        clickDialogButton(AlertDialog.BUTTON_POSITIVE);
        assertEquals(java.util.Collections.singleton(234),new Prefs(activity).filters().providers);assertTrue(new Prefs(activity).history.liked().containsKey(42));
    }
    public void testRestoreNeedsConfirmationAndPreservesLocalToken()throws Exception{
        Backup backup=backup();Method confirm=MainActivity.class.getDeclaredMethod("confirmRestore",Backup.class);confirm.setAccessible(true);
        getInstrumentation().runOnMainSync(()->{try{confirm.invoke(activity,backup);}catch(Exception e){throw new RuntimeException(e);}});
        AlertDialog d=(AlertDialog)value(activity,"dialog");awaitWindowFocus(d.getWindow());
        assertTrue(d.getButton(AlertDialog.BUTTON_POSITIVE).hasFocus());
        assertEquals(java.util.Collections.singleton(8),new Prefs(activity).filters().providers);
        clickDialogButton(AlertDialog.BUTTON_NEGATIVE);assertTrue(new Prefs(activity).history.entries.isEmpty());
        getInstrumentation().runOnMainSync(()->{try{confirm.invoke(activity,backup);}catch(Exception e){throw new RuntimeException(e);}});
        clickDialogButton(AlertDialog.BUTTON_POSITIVE);
        Prefs restored=new Prefs(activity);assertEquals("test-token",restored.token());assertEquals("BE",restored.filters().region);
        assertEquals(java.util.Collections.singleton(234),restored.filters().providers);assertEquals(90,restored.filters().maxRuntime);
        assertTrue(restored.filters().genres.contains(18));assertTrue(restored.history.liked().containsKey(42));assertTrue(restored.history.excluded().contains(43));
    }
    public void testBackupUsesNativeDocumentPickerAndCancelKeepsData()throws Exception{
        Method choose=MainActivity.class.getDeclaredMethod("chooseBackup",boolean.class);choose.setAccessible(true);
        for(boolean restore:new boolean[]{false,true}){
            android.content.IntentFilter filter=new android.content.IntentFilter(restore?android.content.Intent.ACTION_OPEN_DOCUMENT:android.content.Intent.ACTION_CREATE_DOCUMENT);
            filter.addCategory(android.content.Intent.CATEGORY_OPENABLE);filter.addDataType("application/json");
            ActivityMonitor monitor=getInstrumentation().addMonitor(filter,new android.app.Instrumentation.ActivityResult(Activity.RESULT_CANCELED,null),true);
            try{
                getInstrumentation().runOnMainSync(()->{try{choose.invoke(activity,restore);}catch(Exception e){throw new RuntimeException(e);}});
                getInstrumentation().waitForIdleSync();assertEquals(1,monitor.getHits());
                assertEquals(java.util.Collections.singleton(8),new Prefs(activity).filters().providers);
                assertTrue(new Prefs(activity).history.entries.isEmpty());
            }finally{getInstrumentation().removeMonitor(monitor);}
        }
    }
    public void testBackupWritesReadableFileWithoutToken()throws Exception{
        android.content.ContentResolver resolver=activity.getContentResolver();
        android.net.Uri file=BackupDocumentProvider.URI;
        resolver.call(file,"open",null,null);
        try{
            assertEquals(android.content.pm.PackageManager.PERMISSION_GRANTED,
                activity.checkUriPermission(file,android.os.Process.myPid(),android.os.Process.myUid(),android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION));
            Method result=MainActivity.class.getDeclaredMethod("onActivityResult",int.class,int.class,android.content.Intent.class);result.setAccessible(true);
            getInstrumentation().runOnMainSync(()->{try{Field owner=MainActivity.class.getDeclaredField("pendingFileProfile");owner.setAccessible(true);owner.set(activity,"default");result.invoke(activity,701,Activity.RESULT_OK,new android.content.Intent().setData(file));}catch(Exception e){throw new RuntimeException(e);}});
            assertTrue(((android.widget.TextView)value(activity,"status")).getText().toString().contains("refusé"));
            getInstrumentation().runOnMainSync(()->{try{Field owner=MainActivity.class.getDeclaredField("pendingFileProfile");owner.setAccessible(true);owner.set(activity,"default");result.invoke(activity,701,Activity.RESULT_OK,new android.content.Intent().setData(file).addFlags(android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION));}catch(Exception e){throw new RuntimeException(e);}});
            long end=android.os.SystemClock.uptimeMillis()+5000;
            while(android.os.SystemClock.uptimeMillis()<end && (boolean)value(activity,"busy"))android.os.SystemClock.sleep(50);
            assertFalse((boolean)value(activity,"busy"));
            try(java.io.BufferedReader in=new java.io.BufferedReader(new java.io.InputStreamReader(resolver.openInputStream(file),java.nio.charset.StandardCharsets.UTF_8))){
                String json=in.readLine();byte[] bytes=json.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                Backup decoded=Backup.read(new java.io.ByteArrayInputStream(bytes));assertEquals(java.util.Collections.singleton(8),decoded.filters.providers);
                assertFalse(json.contains("test-token"));
            }
        }finally{resolver.call(file,"close",null,null);}
    }
    public void testInvalidBackupDoesNotReplaceDataAndValidFileStillNeedsConfirmation()throws Exception{
        android.content.ContentResolver resolver=activity.getContentResolver();
        android.net.Uri file=BackupDocumentProvider.URI;
        Method result=MainActivity.class.getDeclaredMethod("onActivityResult",int.class,int.class,android.content.Intent.class);result.setAccessible(true);
        resolver.call(file,"open",null,null);
        try{
            Backup sample=backup();String valid=Backup.encode(sample.filters,sample.history);
            for(String contents:new String[]{"{}",valid}){
                try(java.io.OutputStream out=resolver.openOutputStream(file,"wt")){out.write(contents.getBytes(java.nio.charset.StandardCharsets.UTF_8));}
                getInstrumentation().runOnMainSync(()->{try{Field owner=MainActivity.class.getDeclaredField("pendingFileProfile");owner.setAccessible(true);owner.set(activity,"default");result.invoke(activity,702,Activity.RESULT_OK,new android.content.Intent().setData(file).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION));}catch(Exception e){throw new RuntimeException(e);}});
                long end=android.os.SystemClock.uptimeMillis()+5000;
                while(android.os.SystemClock.uptimeMillis()<end && (boolean)value(activity,"busy"))android.os.SystemClock.sleep(50);
                getInstrumentation().waitForIdleSync();
                assertFalse((boolean)value(activity,"busy"));
                assertEquals(java.util.Collections.singleton(8),new Prefs(activity).filters().providers);assertTrue(new Prefs(activity).history.entries.isEmpty());
                if(contents.equals("{}")){
                    assertNull(value(activity,"dialog"));assertTrue(((android.widget.TextView)value(activity,"status")).getText().toString().contains("invalide"));
                }else{
                    assertNotNull(value(activity,"dialog"));clickDialogButton(AlertDialog.BUTTON_NEGATIVE);
                }
            }
        }finally{resolver.call(file,"close",null,null);}
    }
    public void testUnsupportedPlatformIsNotShown()throws Exception{
        getInstrumentation().runOnMainSync(()->{try{
            Prefs prefs=(Prefs)value(activity,"prefs");Movie.Filters f=prefs.filters();f.providers.add(588);prefs.filters(f);
            Movie m=movie(1);m.providers.clear();m.providers.add(new Movie.Provider(588,"MGM Amazon Channel"));
            Method display=MainActivity.class.getDeclaredMethod("display",Movie.class);display.setAccessible(true);display.invoke(activity,m);
        }catch(Exception e){throw new RuntimeException(e);}});
        Object row=value(activity,"platforms");assertTrue(row instanceof android.widget.LinearLayout);
        android.widget.LinearLayout badges=(android.widget.LinearLayout)row;assertEquals(0,badges.getChildCount());
    }
    public void testCanalLogoIsAvailableWithoutInstalledApp()throws Exception{
        getInstrumentation().runOnMainSync(()->{try{
            Prefs prefs=(Prefs)value(activity,"prefs");Movie.Filters f=prefs.filters();f.providers.add(381);prefs.filters(f);
            Movie m=movie(1);m.providers.clear();m.providers.add(new Movie.Provider(381,"Canal+"));
            Method display=MainActivity.class.getDeclaredMethod("display",Movie.class);display.setAccessible(true);display.invoke(activity,m);
        }catch(Exception e){throw new RuntimeException(e);}});
        android.widget.LinearLayout badges=(android.widget.LinearLayout)value(activity,"platforms");
        assertEquals(1,badges.getChildCount());assertTrue(badges.getChildAt(0) instanceof android.widget.FrameLayout);
        assertTrue("Canal+ doit afficher son logo même sans l’app",((android.widget.FrameLayout)badges.getChildAt(0)).getChildAt(0) instanceof android.widget.ImageView);
        assertEquals("Canal+",badges.getChildAt(0).getContentDescription().toString());
    }
    public void testAllRequestedServicesHaveLogosWithoutDependingOnInstalledApps()throws Exception{
        getInstrumentation().runOnMainSync(()->{try{
            int[] ids={8,119,381,337,1899,147,531,350,234,CineOcs.PROVIDER,Insomnia.PROVIDER,2670,FranceTv.PROVIDER};String[] names={"Netflix","Amazon Prime Vidéo","Canal+","Disney+","HBO Max","M6+","Paramount+","Apple TV","Arte","Ciné+OCS (Canal+)","Insomnia (Canal+)","Novo19","France.tv"};
            Prefs prefs=(Prefs)value(activity,"prefs");Movie.Filters f=prefs.filters();f.providers.clear();Movie m=movie(1);m.providers.clear();
            for(int i=0;i<ids.length;i++){f.providers.add(ids[i]);m.providers.add(new Movie.Provider(ids[i],names[i]));}prefs.filters(f);
            Method display=MainActivity.class.getDeclaredMethod("display",Movie.class);display.setAccessible(true);display.invoke(activity,m);
        }catch(Exception e){throw new RuntimeException(e);}});
        android.widget.LinearLayout badges=(android.widget.LinearLayout)value(activity,"platforms");assertEquals(13,badges.getChildCount());
        for(int i=0;i<13;i++){assertTrue(badges.getChildAt(i) instanceof android.widget.FrameLayout);assertTrue("Chaque service doit afficher son logo",((android.widget.FrameLayout)badges.getChildAt(i)).getChildAt(0) instanceof android.widget.ImageView);}
    }
    public void testOldUnsupportedSelectionsAreIgnoredButSubscriptionVariantsRemain()throws Exception{
        getInstrumentation().runOnMainSync(()->{try{
            Prefs prefs=(Prefs)value(activity,"prefs");Movie.Filters f=prefs.filters();
            for(int id:new int[]{2,588,582,1825,2535,1796,2100,2303})f.providers.add(id);prefs.filters(f);
        }catch(Exception e){throw new RuntimeException(e);}});
        java.util.Set<Integer> ids=new Prefs(activity).filters().providers;
        assertEquals(new java.util.HashSet<>(java.util.Arrays.asList(8,1796,2100,2303)),ids);
    }
    public void testDirectFranceTvSelectionAndLogoStaySeparateFromAmazon()throws Exception{
        getInstrumentation().runOnMainSync(()->{try{
            Prefs prefs=(Prefs)value(activity,"prefs");Movie.Filters f=prefs.filters();f.providers.clear();f.providers.add(FranceTv.PROVIDER);prefs.filters(f);
            Movie movie=movie(1);movie.providers.clear();movie.providers.add(new Movie.Provider(2535,"France TV Amazon Channel"));movie.providers.add(new Movie.Provider(FranceTv.PROVIDER,"France.tv"));
            Method display=MainActivity.class.getDeclaredMethod("display",Movie.class);display.setAccessible(true);display.invoke(activity,movie);
        }catch(Exception e){throw new RuntimeException(e);}});
        assertEquals(java.util.Collections.singleton(FranceTv.PROVIDER),new Prefs(activity).filters().providers);
        android.widget.LinearLayout badges=(android.widget.LinearLayout)value(activity,"platforms");
        assertEquals(1,badges.getChildCount());assertEquals("France.tv",badges.getChildAt(0).getContentDescription().toString());
    }
    public void testMissingFranceTvOffersTheOfficialStoreAndCanBeCancelled()throws Exception{
        getInstrumentation().runOnMainSync(()->{try{
            Method offer=MainActivity.class.getDeclaredMethod("offerAppInstall",Movie.Provider.class);offer.setAccessible(true);offer.invoke(activity,new Movie.Provider(FranceTv.PROVIDER,"France.tv"));
        }catch(Exception e){throw new RuntimeException(e);}});
        AlertDialog d=(AlertDialog)value(activity,"dialog");assertTrue(d.isShowing());
        assertEquals("Ouvrir le Play Store",d.getButton(AlertDialog.BUTTON_POSITIVE).getText().toString());
        getInstrumentation().runOnMainSync(()->d.getButton(AlertDialog.BUTTON_NEGATIVE).performClick());
        getInstrumentation().waitForIdleSync();
        assertFalse(d.isShowing());assertEquals(1,((Movie)value(activity,"current")).id);
    }
    public void testMissingNovo19OffersItsOfficialStore()throws Exception{assertMissingAppStore(2670,"Novo 19","com.ouestfrance.novoplus");}
    public void testMissingArteOffersItsOfficialStore()throws Exception{assertMissingAppStore(234,"Arte","tv.arte.plus7");}
    private void assertMissingAppStore(int id,String name,String packageName)throws Exception{
        java.util.concurrent.atomic.AtomicReference<android.content.Intent> launched=new java.util.concurrent.atomic.AtomicReference<>();
        ActivityMonitor monitor=new ActivityMonitor(){
            @Override public android.app.Instrumentation.ActivityResult onStartActivity(android.content.Intent intent){
                if(android.content.Intent.ACTION_VIEW.equals(intent.getAction())){
                    launched.set(intent);return new android.app.Instrumentation.ActivityResult(Activity.RESULT_CANCELED,null);
                }
                return null;
            }
        };
        getInstrumentation().addMonitor(monitor);
        try{
            getInstrumentation().runOnMainSync(()->{try{
                Method launch=MainActivity.class.getDeclaredMethod("launch",Movie.Provider.class);launch.setAccessible(true);launch.invoke(activity,new Movie.Provider(id,name));
            }catch(Exception e){throw new RuntimeException(e);}});
            AlertDialog d=(AlertDialog)value(activity,"dialog");assertNotNull("L’app absente doit proposer son installation",d);assertTrue(d.isShowing());
            assertEquals("Site web",d.getButton(AlertDialog.BUTTON_NEUTRAL).getText().toString());
            getInstrumentation().runOnMainSync(()->d.getButton(AlertDialog.BUTTON_POSITIVE).performClick());
            getInstrumentation().waitForIdleSync();
            assertNotNull(launched.get());assertEquals("market://details?id="+packageName,launched.get().getDataString());
            assertEquals("com.android.vending",launched.get().getPackage());
            assertEquals(1,((Movie)value(activity,"current")).id);
        }finally{getInstrumentation().removeMonitor(monitor);}
    }
    public void testAmazonSelectionsMigrateToCanalWithoutLosingOtherChoices()throws Exception{
        getInstrumentation().runOnMainSync(()->{try{
            Prefs prefs=(Prefs)value(activity,"prefs");Movie.Filters f=prefs.filters();f.providers.add(1735);f.providers.add(685);prefs.filters(f);
        }catch(Exception e){throw new RuntimeException(e);}});
        java.util.Set<Integer> ids=new Prefs(activity).filters().providers;
        assertTrue(ids.contains(8));assertTrue(ids.contains(Insomnia.PROVIDER));assertFalse(ids.contains(1735));assertTrue(ids.contains(CineOcs.PROVIDER));assertFalse(ids.contains(685));
    }
    private Object value(Activity a,String name)throws Exception{Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(a);}
    @SuppressWarnings("unchecked") private Deque<Movie> queue(Activity a)throws Exception{return (Deque<Movie>)value(a,"ready");}
    private void awaitActivityFocus(){awaitWindowFocus(activity.getWindow());}
    private void awaitWindowFocus(android.view.Window window){
        long end=android.os.SystemClock.uptimeMillis()+5000;
        java.util.concurrent.atomic.AtomicBoolean focused=new java.util.concurrent.atomic.AtomicBoolean();
        do{
            getInstrumentation().runOnMainSync(()->focused.set(window.getDecorView().hasWindowFocus()));
            if(focused.get())return;
            android.os.SystemClock.sleep(20);
        }while(android.os.SystemClock.uptimeMillis()<end);
        fail("La fenêtre de CinéChoix n’a pas repris le focus");
    }
    private void press(int code){awaitActivityFocus();getInstrumentation().sendKeyDownUpSync(code);getInstrumentation().waitForIdleSync();}
    private void answerSeen(int answer)throws Exception{
        AlertDialog d=(AlertDialog)value(activity,"dialog");assertNotNull("La question doit être affichée",d);
        getInstrumentation().runOnMainSync(()->{
            d.getListView().performItemClick(d.getListView().getChildAt(answer),answer,answer);
        });
        getInstrumentation().waitForIdleSync();
        assertEquals(1,((Movie)value(activity,"current")).id);
        assertTrue(new Prefs(activity).history.entries.isEmpty());
        assertTrue(d.isShowing());
        assertTrue("Le choix d’un avis doit placer le focus sur Valider",d.getButton(AlertDialog.BUTTON_POSITIVE).hasFocus());
        clickDialogButton(AlertDialog.BUTTON_POSITIVE);
    }
    private void clickDialogButton(int button)throws Exception{
        AlertDialog d=(AlertDialog)value(activity,"dialog");assertNotNull(d);
        assertNotNull("Le bouton de confirmation doit être affiché",d.getButton(button));
        getInstrumentation().runOnMainSync(()->d.getButton(button).performClick());
        getInstrumentation().waitForIdleSync();
    }
    public void testMenuDoesNotDiscardLoadedCandidates()throws Exception{
        press(KeyEvent.KEYCODE_DPAD_UP);
        getInstrumentation().runOnMainSync(()->{try{((AlertDialog)value(activity,"dialog")).dismiss();}catch(Exception e){throw new RuntimeException(e);}});
        assertEquals(2,queue(activity).size());
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        clickDialogButton(AlertDialog.BUTTON_POSITIVE);
        assertEquals(2,((Movie)value(activity,"current")).id);
    }
    public void testRejectedWaitsForValidation()throws Exception{
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        assertEquals(1,((Movie)value(activity,"current")).id);
        assertTrue(new Prefs(activity).history.entries.isEmpty());
        clickDialogButton(AlertDialog.BUTTON_POSITIVE);
        Prefs again=new Prefs(activity);assertTrue(again.history.excluded().contains(1));
        assertEquals("rejected",again.history.entries.get(1).status);
        assertEquals(2,((Movie)value(activity,"current")).id);
    }
    public void testSeenConfirmationStartsOnValidate()throws Exception{
        press(KeyEvent.KEYCODE_DPAD_LEFT);
        AlertDialog d=(AlertDialog)value(activity,"dialog");assertNotNull(d);
        awaitWindowFocus(d.getWindow());
        assertTrue("Valider doit recevoir le focus à l’ouverture",d.getButton(AlertDialog.BUTTON_POSITIVE).hasFocus());
        getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_CENTER);
        getInstrumentation().waitForIdleSync();
        assertEquals(2,((Movie)value(activity,"current")).id);
        assertTrue(new Prefs(activity).history.excluded().contains(1));
    }
    public void testSeenOpinionSelectionMovesFocusToValidate()throws Exception{
        press(KeyEvent.KEYCODE_DPAD_LEFT);
        AlertDialog d=(AlertDialog)value(activity,"dialog");assertNotNull(d);
        awaitWindowFocus(d.getWindow());
        getInstrumentation().runOnMainSync(()->{d.getListView().requestFocus();d.getListView().setSelection(0);});
        getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_CENTER);
        getInstrumentation().waitForIdleSync();
        assertTrue("Le choix d’un avis doit placer le focus sur Valider",d.getButton(AlertDialog.BUTTON_POSITIVE).hasFocus());
        assertTrue(new Prefs(activity).history.entries.isEmpty());
        getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_CENTER);
        getInstrumentation().waitForIdleSync();
        assertTrue(new Prefs(activity).history.liked().containsKey(1));
        assertEquals(2,((Movie)value(activity,"current")).id);
    }
    public void testCancelRejectedKeepsFilmAndHistory()throws Exception{
        press(KeyEvent.KEYCODE_DPAD_RIGHT);clickDialogButton(AlertDialog.BUTTON_NEGATIVE);
        assertEquals(1,((Movie)value(activity,"current")).id);
        assertTrue(new Prefs(activity).history.entries.isEmpty());assertEquals(2,queue(activity).size());
    }
    public void testCancelSeenAfterChoosingOpinionKeepsFilmAndHistory()throws Exception{
        press(KeyEvent.KEYCODE_DPAD_LEFT);
        AlertDialog d=(AlertDialog)value(activity,"dialog");assertNotNull(d);
        getInstrumentation().runOnMainSync(()->d.getListView().performItemClick(d.getListView().getChildAt(0),0,0));
        getInstrumentation().waitForIdleSync();
        clickDialogButton(AlertDialog.BUTTON_NEGATIVE);
        assertEquals(1,((Movie)value(activity,"current")).id);
        assertTrue(new Prefs(activity).history.entries.isEmpty());assertEquals(2,queue(activity).size());
    }
    public void testHeldArrowClassifiesOnceAndHistoryPersists()throws Exception{
        awaitActivityFocus();
        long now=android.os.SystemClock.uptimeMillis();
        getInstrumentation().sendKeySync(new KeyEvent(now,now,KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_LEFT,0));
        getInstrumentation().sendKeySync(new KeyEvent(now,now+100,KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_LEFT,1));
        getInstrumentation().sendKeySync(new KeyEvent(now,now+150,KeyEvent.ACTION_UP,KeyEvent.KEYCODE_DPAD_LEFT,0));
        getInstrumentation().waitForIdleSync();
        assertEquals(1,((Movie)value(activity,"current")).id);
        assertTrue(new Prefs(activity).history.entries.isEmpty());answerSeen(2);
        assertEquals(2,((Movie)value(activity,"current")).id);
        Prefs again=new Prefs(activity);assertEquals(1,again.history.excluded().size());assertTrue(again.history.excluded().contains(1));assertTrue(again.history.liked().isEmpty());
        assertFalse("Pas d’avis doit rester neutre",again.history.entries.get(1).disliked);
    }
    public void testSeenYesRecordsLikeAndAdvances()throws Exception{
        press(KeyEvent.KEYCODE_DPAD_LEFT);assertEquals(1,((Movie)value(activity,"current")).id);answerSeen(0);
        Prefs again=new Prefs(activity);assertTrue(again.history.excluded().contains(1));assertTrue(again.history.liked().containsKey(1));
        assertEquals(2,((Movie)value(activity,"current")).id);
        assertTrue(again.history.undo());assertTrue(again.history.entries.isEmpty());
    }
    public void testSeenNoOnlyRecordsSeen()throws Exception{
        press(KeyEvent.KEYCODE_DPAD_LEFT);answerSeen(1);
        Prefs again=new Prefs(activity);assertTrue(again.history.excluded().contains(1));assertTrue(again.history.liked().isEmpty());
        assertTrue("Non doit apprendre un avis négatif",again.history.entries.get(1).disliked);
        assertEquals(2,((Movie)value(activity,"current")).id);
    }
    public void testDislikeReranksAlreadyLoadedFilms()throws Exception{
        getInstrumentation().runOnMainSync(()->{try{
            ((Movie)value(activity,"current")).genres.add(27);
            Deque<Movie> ready=queue(activity);ready.clear();Movie second=movie(2);second.genres.add(27);
            Movie third=movie(3);third.genres.add(18);ready.add(second);ready.add(third);
        }catch(Exception e){throw new RuntimeException(e);}});
        press(KeyEvent.KEYCODE_DPAD_LEFT);answerSeen(1);
        assertEquals(3,((Movie)value(activity,"current")).id);
        assertTrue(new Prefs(activity).history.entries.get(1).genres.contains(27));
    }
    public void testLikingCurrentFilmKeepsLoadedCandidates()throws Exception{
        getInstrumentation().runOnMainSync(()->{try{
            Method like=MainActivity.class.getDeclaredMethod("like",Movie.class);like.setAccessible(true);
            like.invoke(activity,value(activity,"current"));
            assertEquals("Un avis positif conserve le lot chargé",2,queue(activity).size());
            assertTrue(new Prefs(activity).history.liked().containsKey(1));
            like.invoke(activity,movie(2));assertEquals(1,queue(activity).size());assertEquals(3,queue(activity).peek().id);
        }catch(Exception e){throw new RuntimeException(e);}});
    }
    public void testCancellingSeenQuestionKeepsFilmAndHistory()throws Exception{
        press(KeyEvent.KEYCODE_DPAD_LEFT);
        AlertDialog d=(AlertDialog)value(activity,"dialog");assertNotNull(d);
        getInstrumentation().runOnMainSync(d::cancel);
        assertEquals(1,((Movie)value(activity,"current")).id);assertTrue(new Prefs(activity).history.entries.isEmpty());
    }
    public void testDownSkipsWithoutChangingHistory()throws Exception{
        getInstrumentation().runOnMainSync(()->{try{
            Prefs prefs=(Prefs)value(activity,"prefs");prefs.history.classify(99,"Un autre film","seen");prefs.history();
        }catch(Exception e){throw new RuntimeException(e);}});
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        assertEquals(2,((Movie)value(activity,"current")).id);
        Prefs again=new Prefs(activity);assertEquals(1,again.history.excluded().size());
        assertTrue(again.history.excluded().contains(99));assertFalse(again.history.excluded().contains(1));
        assertTrue(again.history.liked().isEmpty());assertTrue(again.history.undo());assertTrue(again.history.excluded().isEmpty());
    }
    public void testIndecisSessionGridKeepsNewestFirstInMemory()throws Exception{
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        assertEquals(3,((Movie)value(activity,"current")).id);
        assertTrue(new Prefs(activity).history.entries.isEmpty());

        press(KeyEvent.KEYCODE_DPAD_UP);
        AlertDialog settings=(AlertDialog)value(activity,"dialog");
        getInstrumentation().runOnMainSync(()->{
            android.widget.ListView list=settings.getListView();
            assertEquals("Films indécis de cette session",list.getAdapter().getItem(1));
            list.performItemClick(null,1,list.getItemIdAtPosition(1));
        });
        getInstrumentation().waitForIdleSync();
        AlertDialog results=(AlertDialog)value(activity,"dialog");
        java.util.ArrayList<android.view.View> cards=new java.util.ArrayList<>();
        getInstrumentation().runOnMainSync(()->{
            results.getWindow().getDecorView().findViewsWithText(cards,"Film de test 2 (2020)",android.view.View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
            assertEquals(1,cards.size());
            android.widget.GridView grid=(android.widget.GridView)cards.get(0).getParent();
            assertEquals(2,grid.getCount());
            assertEquals(2L,grid.getItemIdAtPosition(0));
            assertEquals(1L,grid.getItemIdAtPosition(1));
        });
    }
    public void testHeldDownSkipsOnlyOneFilm()throws Exception{
        awaitActivityFocus();long now=android.os.SystemClock.uptimeMillis();
        getInstrumentation().sendKeySync(new KeyEvent(now,now,KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_DOWN,0));
        getInstrumentation().sendKeySync(new KeyEvent(now,now+100,KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_DOWN,1));
        getInstrumentation().sendKeySync(new KeyEvent(now,now+150,KeyEvent.ACTION_UP,KeyEvent.KEYCODE_DPAD_DOWN,0));
        getInstrumentation().waitForIdleSync();
        assertEquals(2,((Movie)value(activity,"current")).id);
        assertTrue(new Prefs(activity).history.entries.isEmpty());
    }
    public void testRecreatedActivityKeepsTheDisplayedFilm()throws Exception{
        ActivityMonitor monitor=getInstrumentation().addMonitor(MainActivity.class.getName(),null,false);
        getInstrumentation().runOnMainSync(()->activity.recreate());
        Activity replacement=getInstrumentation().waitForMonitorWithTimeout(monitor,5000);
        getInstrumentation().removeMonitor(monitor);
        assertNotNull(replacement);getInstrumentation().waitForIdleSync();
        assertNotNull(value(replacement,"current"));assertEquals("Film de test 1",((Movie)value(replacement,"current")).title);
        assertEquals("Spectateurs TMDB : 7,4/10 · 1250 votes",((android.view.ViewGroup)value(replacement,"ratingRow")).getChildAt(0).getContentDescription().toString());
        getInstrumentation().runOnMainSync(replacement::finish);
    }
    @Override protected void tearDown()throws Exception{
        getInstrumentation().getTargetContext().getSharedPreferences("google_drive",0).edit().clear().commit();
        getInstrumentation().getTargetContext().getSharedPreferences("cinechoix",0).edit().clear().commit();
        MainActivity.layoutOverride=null;
        super.tearDown();
    }
}
