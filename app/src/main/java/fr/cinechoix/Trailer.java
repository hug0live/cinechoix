package fr.cinechoix;

import android.content.Context;
import android.graphics.Color;
import android.view.View;
import android.widget.FrameLayout;
import androidx.media3.common.*;
import androidx.media3.datasource.okhttp.OkHttpDataSource;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;
import androidx.media3.ui.PlayerView;
import java.util.*;
import java.util.concurrent.*;

@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
final class Trailer extends FrameLayout {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final ExecutorService preloader=Executors.newFixedThreadPool(2);
    private final Map<Movie,Preloaded> preloaded=new HashMap<>();
    private static final class Preloaded {
        Future<?> job;ExoPlayer engine;String key="";boolean searched;
    }
    private final java.util.function.Consumer<Boolean> presentation;
    private final java.util.function.Consumer<String> status;
    private final java.util.function.Consumer<Movie> availabilityChanged;
    private PlayerView player;private ExoPlayer playback;private Future<?> job;private int generation;private Movie fallbackMovie;
    private boolean active=true;private String source="";
    Trailer(Context context,java.util.function.Consumer<Boolean> presentation,java.util.function.Consumer<String> status,java.util.function.Consumer<Movie> availabilityChanged){super(context);this.presentation=presentation;this.status=status;this.availabilityChanged=availabilityChanged;setBackgroundColor(Color.BLACK);setVisibility(GONE);}

    void load(Movie movie){
        if(movie.trailerUnavailable())return;
        Preloaded prepared=preloaded.remove(movie);
        if(prepared!=null){
            prepared.job.cancel(true);
            if(prepared.engine!=null){
                movie.trailer=prepared.key;movie.youtubeSearched|=prepared.searched;
                showPlayer(prepared.key,prepared.engine);fallbackMovie=movie;return;
            }
        }
        if(movie.trailerLanguage>=3){load(movie.trailer);if(player!=null)fallbackMovie=movie;return;}
        if(movie.youtubeSearched){load(movie.trailer);if(player!=null)fallbackMovie=movie;return;}
        clear();status.accept("⏳  Recherche de la bande-annonce…");int request=generation;
        job=worker.submit(()->{
            String found=null;try{found=TrailerStreams.search(movie.title,movie.release,movie.trailerLanguage);}catch(Exception|LinkageError ignored){}
            String key=found;post(()->{
                if(generation!=request)return;
                movie.youtubeSearched=key!=null;
                if(key!=null && !key.isEmpty())movie.trailer=key;
                load(movie.trailer);
                if(player!=null)fallbackMovie=movie;
                if(movie.trailerUnavailable())availabilityChanged.accept(movie);
            });
        });
    }

    void keepPreloaded(Collection<Movie> queued,Movie current){
        for(Iterator<Map.Entry<Movie,Preloaded>> it=preloaded.entrySet().iterator();it.hasNext();){
            Map.Entry<Movie,Preloaded> entry=it.next();
            if(entry.getKey()==current || queued.contains(entry.getKey()))continue;
            Preloaded old=entry.getValue();it.remove();old.job.cancel(true);if(old.engine!=null)old.engine.release();
        }
        for(Movie movie:queued)if(!movie.trailerUnavailable() && !preloaded.containsKey(movie))preload(movie);
    }
    private void preload(Movie movie){
        Preloaded entry=new Preloaded();preloaded.put(movie,entry);
        String key=movie.trailer;int language=movie.trailerLanguage;boolean searched=movie.youtubeSearched;
        entry.job=preloader.submit(()->{
            try{
                String found=language<3 && !searched?TrailerStreams.search(movie.title,movie.release,language):"";
                String selected=found.isEmpty()?key:found;
                if(!selected.matches("[A-Za-z0-9_-]{11}")){
                    post(()->{if(preloaded.get(movie)==entry)markUnavailable(movie);});
                    return;
                }
                String url=TrailerStreams.resolve(selected);
                if(url.isEmpty())return;
                post(()->{
                    if(preloaded.get(movie)!=entry)return;
                    entry.key=selected;
                    entry.searched=language<3;
                    ExoPlayer engine=newPlayer(true);entry.engine=engine;
                    engine.addListener(new Player.Listener(){
                        @Override public void onPlayerError(PlaybackException error){
                            if(preloaded.get(movie)==entry){entry.engine=null;engine.release();}
                        }
                    });
                    engine.setMediaItem(MediaItem.fromUri(url));engine.prepare();
                });
            }catch(Exception|LinkageError ignored){}
        });
    }

    void load(String key){
        if(!key.matches("[A-Za-z0-9_-]{11}")){clear();status.accept("Bande-annonce indisponible");return;}
        showPlayer(key,null);
    }
    private ExoPlayer newPlayer(boolean preloading){
        DefaultTrackSelector tracks=new DefaultTrackSelector(getContext());
        tracks.setParameters(tracks.buildUponParameters().setMaxVideoSize(1280,720).setMaxVideoFrameRate(30)
            .setMaxVideoBitrate(3_000_000).setExceedVideoConstraintsIfNecessary(false)
            .setPreferredVideoMimeTypes(MimeTypes.VIDEO_H264).setPreferredAudioMimeTypes(MimeTypes.AUDIO_AAC));
        ExoPlayer.Builder builder=new ExoPlayer.Builder(getContext()).setTrackSelector(tracks)
            .setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),true)
            .setMediaSourceFactory(new DefaultMediaSourceFactory(new OkHttpDataSource.Factory(TrailerHttp.CLIENT).setUserAgent("Mozilla/5.0")));
        if(preloading)builder.setLoadControl(new DefaultLoadControl.Builder()
            .setBufferDurationsMs(5000,10000,1000,2000).setTargetBufferBytes(4*1024*1024).build());
        return builder.build();
    }
    private void showPlayer(String key,ExoPlayer prepared){
        clear();
        status.accept("▶  Bande-annonce en préparation…");
        PlayerView view=new PlayerView(getContext());view.setUseController(false);view.setFocusable(false);view.setFocusableInTouchMode(false);
        view.setContentDescription("Bande-annonce du film");
        ExoPlayer engine=prepared==null?newPlayer(false):prepared;
        Player.Listener listener=new Player.Listener(){
            @Override public void onIsPlayingChanged(boolean playing){if(player==view)view.setKeepScreenOn(playing);}
            @Override public void onPlayerError(PlaybackException error){fallback(view);}
            @Override public void onPlaybackStateChanged(int state){
                if(player!=view)return;
                if(state==Player.STATE_ENDED){clear();return;}
                if(state==Player.STATE_READY && getVisibility()!=VISIBLE){
                    setVisibility(VISIBLE);presentation.accept(true);status.accept("");engine.setPlayWhenReady(active);
                }
            }
        };
        engine.addListener(listener);
        player=view;playback=engine;view.setPlayer(engine);addView(view,new LayoutParams(-1,-1,android.view.Gravity.CENTER));
        if(prepared!=null){listener.onPlaybackStateChanged(engine.getPlaybackState());return;}
        job=worker.submit(()->{
            try{
                String url=TrailerStreams.resolve(key);
                post(()->{if(player==view){if(url.isEmpty())fallback(view);else{source=url;engine.setMediaItem(MediaItem.fromUri(url));engine.prepare();}}});
            }catch(Exception|LinkageError e){post(()->fallback(view));}
        });
        postDelayed(()->{if(player==view && source.isEmpty())fallback(view);},30000);
    }
    private void fallback(View view){
        if(player!=view)return;
        Movie retry=fallbackMovie;fallbackMovie=null;
        if(retry!=null && retry.trailerLanguage>=3 && !retry.youtubeSearched){
            retry.trailer="";retry.trailerLanguage=0;load(retry);return;
        }
        clear();if(retry!=null)markUnavailable(retry);status.accept("Bande-annonce indisponible");
    }
    private void markUnavailable(Movie movie){
        movie.trailer="";movie.youtubeSearched=true;availabilityChanged.accept(movie);
    }
    boolean hasRequest(){return job!=null || playback!=null;}
    void pause(){active=false;if(playback!=null)playback.pause();}
    void resume(){active=true;if(playback!=null && getVisibility()==VISIBLE)playback.play();}
    void clear(){
        generation++;fallbackMovie=null;
        if(job!=null){job.cancel(true);job=null;}
        PlayerView old=player;ExoPlayer engine=playback;player=null;playback=null;source="";
        if(old!=null)old.setPlayer(null);if(engine!=null)engine.release();
        removeAllViews();setVisibility(GONE);presentation.accept(false);status.accept("");
    }
    void close(){clear();keepPreloaded(Collections.emptyList(),null);preloader.shutdownNow();worker.shutdownNow();}
}
