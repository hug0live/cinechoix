package fr.cinechoix;

import android.content.Context;
import android.graphics.Color;
import android.view.View;
import android.widget.FrameLayout;
import androidx.media3.common.*;
import androidx.media3.datasource.okhttp.OkHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;
import androidx.media3.ui.PlayerView;
import java.util.concurrent.*;

@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
final class Trailer extends FrameLayout {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final java.util.function.Consumer<Boolean> presentation;
    private final java.util.function.Consumer<String> status;
    private PlayerView player;private ExoPlayer playback;private Future<?> job;private int generation;private Movie fallbackMovie;
    private boolean active=true;private String source="";
    Trailer(Context context,java.util.function.Consumer<Boolean> presentation,java.util.function.Consumer<String> status){super(context);this.presentation=presentation;this.status=status;setBackgroundColor(Color.BLACK);setVisibility(GONE);}

    void load(Movie movie){
        if(movie.trailerLanguage>=3){load(movie.trailer);if(player!=null)fallbackMovie=movie;return;}
        if(movie.youtubeSearched){load(movie.trailer);return;}
        clear();status.accept("⏳  Recherche de la bande-annonce…");int request=generation;
        job=worker.submit(()->{
            String found="";try{found=TrailerStreams.search(movie.title,movie.release,movie.trailerLanguage);}catch(Exception|LinkageError ignored){}
            String key=found;post(()->{if(generation==request){movie.youtubeSearched=true;if(!key.isEmpty())movie.trailer=key;load(movie.trailer);}});
        });
    }

    void load(String key){
        clear();if(!key.matches("[A-Za-z0-9_-]{11}")){status.accept("Bande-annonce indisponible");return;}
        status.accept("▶  Bande-annonce en préparation…");
        PlayerView view=new PlayerView(getContext());view.setUseController(false);view.setFocusable(false);view.setFocusableInTouchMode(false);
        view.setContentDescription("Bande-annonce du film");
        DefaultTrackSelector tracks=new DefaultTrackSelector(getContext());
        tracks.setParameters(tracks.buildUponParameters().setMaxVideoSize(1280,720).setMaxVideoFrameRate(30)
            .setMaxVideoBitrate(3_000_000).setExceedVideoConstraintsIfNecessary(false)
            .setPreferredVideoMimeTypes(MimeTypes.VIDEO_H264).setPreferredAudioMimeTypes(MimeTypes.AUDIO_AAC));
        ExoPlayer engine=new ExoPlayer.Builder(getContext()).setTrackSelector(tracks)
            .setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),true)
            .setMediaSourceFactory(new DefaultMediaSourceFactory(new OkHttpDataSource.Factory(TrailerHttp.CLIENT).setUserAgent("Mozilla/5.0"))).build();
        engine.addListener(new Player.Listener(){
            @Override public void onIsPlayingChanged(boolean playing){if(player==view)view.setKeepScreenOn(playing);}
            @Override public void onPlayerError(PlaybackException error){fallback(view);}
            @Override public void onPlaybackStateChanged(int state){
                if(player!=view)return;
                if(state==Player.STATE_ENDED){clear();return;}
                if(state==Player.STATE_READY && getVisibility()!=VISIBLE){
                    setVisibility(VISIBLE);presentation.accept(true);status.accept("");engine.setPlayWhenReady(active);
                }
            }
        });
        player=view;playback=engine;view.setPlayer(engine);addView(view,new LayoutParams(-1,-1,android.view.Gravity.CENTER));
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
        if(retry==null){clear();status.accept("Bande-annonce indisponible");}else{retry.trailer="";retry.trailerLanguage=0;load(retry);}
    }
    boolean hasRequest(){return job!=null;}
    void pause(){active=false;if(playback!=null)playback.pause();}
    void resume(){active=true;if(playback!=null && getVisibility()==VISIBLE)playback.play();}
    void clear(){
        generation++;fallbackMovie=null;
        if(job!=null){job.cancel(true);job=null;}
        PlayerView old=player;ExoPlayer engine=playback;player=null;playback=null;source="";
        if(old!=null)old.setPlayer(null);if(engine!=null)engine.release();
        removeAllViews();setVisibility(GONE);presentation.accept(false);status.accept("");
    }
    void close(){clear();worker.shutdownNow();}
}
