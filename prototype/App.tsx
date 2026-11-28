import {useEffect, useRef, useState} from "react";
import * as ReactNative from "react-native";
import {DeviceEventEmitter, Linking, Modal, Platform, Pressable, SafeAreaView, ScrollView, StatusBar, Text, TextInput, useWindowDimensions, View} from "react-native";
import {useEvent} from "expo";
import {Image} from "expo-image";
import {useVideoPlayer, VideoView, VideoPlayer} from "expo-video";
import {YouTube, supportsYouTube} from "./YouTube";
import {openApplication} from "expo-intent-launcher";
import {details, discoverRoute, driveDeviceCode, driveProbe, Film, image, mergeQueue, restoreBackup, tmdb} from "./model";

import {colors, copy, Copy, demoFilm, Language, requestError, trailerFor} from "./presentation";
import {styles} from "./styles";
import {readLanguage, saveLanguage} from "./languagePreference";

const tv = Platform.isTV;
const {useTVEventHandler}=ReactNative as typeof ReactNative & {
  useTVEventHandler: (handler: (event: {eventType:string;eventKeyAction?:number})=>void)=>void;
};
// The pinned RN TV release exposes Android window insets through this native view.
const InsetsView: typeof SafeAreaView = Platform.OS==="android" && !tv
  ? require("react-native/src/private/components/safeareaview/SafeAreaView_INTERNAL_DO_NOT_USE").default
  : tv ? View : SafeAreaView;
const mark = require("./assets/brand/mark.png");
const trailerSource = require("./assets/big-buck-bunny-trailer.mp4");
const demo: Film[] = Array.from({length:61},(_,i)=>({
  id:i+1,title:"",overview:"",release_date:i===0?"2008-01-01":"2024-01-01",
  vote_average:i===0?7.5:7.2,...(i===0?{director:"Sacha Goedegebure",runtime:10}:{})
}));

function Signature(){
  return <View style={styles.signature}>
    <Image source={mark} style={styles.mark} tintColor={tv?colors.ice:colors.slate} accessible={false} />
    <Text style={styles.brand}>Cineligia</Text>
  </View>;
}

function Action({label, onPress, primary=false, preferred=false, focusable=true, disabled=false}: {
  label:string;onPress:()=>void;primary?:boolean;preferred?:boolean;focusable?:boolean;disabled?:boolean;
}) {
  const [focused,setFocused] = useState(false);
  return <Pressable accessibilityRole="button" accessibilityLabel={label} accessibilityState={{disabled}} disabled={disabled}
    hasTVPreferredFocus={preferred} focusable={focusable && !disabled}
    onFocus={()=>setFocused(true)} onBlur={()=>setFocused(false)} onPress={onPress}
    style={({pressed})=>[styles.button,primary && styles.primary,focused && styles.focus,pressed && styles.pressed]}>
    <Text style={[styles.buttonText,primary && styles.primaryText,focused && styles.focusText,disabled && styles.disabledText]}>{label}</Text>
  </Pressable>;
}

function Trailer({close,prepared,t}: {close:()=>void;prepared?:VideoPlayer;t:Copy}) {
  const started=useRef(performance.now());
  const [firstFrame,setFirstFrame]=useState<number>();
  const coldPlayer=useVideoPlayer(prepared?null:trailerSource);
  const player=prepared??coldPlayer;
  useEffect(()=>{
    player.currentTime=0;player.play();
    if(prepared)return ()=>{try{prepared.pause();}catch{ /* Native player may already be released during shutdown. */ }};
  },[player,prepared]);
  const {status}=useEvent(player,"statusChange",{status:player.status});
  const {isPlaying}=useEvent(player,"playingChange",{isPlaying:player.playing});
  return <Modal visible onRequestClose={close}>
    <InsetsView style={[styles.safe,{backgroundColor:colors.night}]}><View style={styles.videoPage}>
      <VideoView player={player} style={styles.video} nativeControls contentFit="contain" onFirstFrameRender={()=>setFirstFrame(value=>value??Math.round(performance.now()-started.current))}/>
      <Text style={styles.videoMeta} accessibilityLiveRegion="polite">{status==="error"?t.videoError:isPlaying?t.playing:"© 2008 Blender Foundation · Big Buck Bunny · CC BY 3.0"}</Text>
      {firstFrame!==undefined && <Text style={styles.videoMeta}>{t.firstFrame} · {firstFrame} ms · {prepared?t.preloaded:t.onDemand}</Text>}
      <Action label={t.back} onPress={close} preferred={tv} primary/>
    </View></InsetsView>
  </Modal>;
}

function PreparedPlayer({onReady}: {onReady:(player:VideoPlayer|undefined)=>void}) {
  const player=useVideoPlayer(trailerSource);
  useEffect(()=>{onReady(player);return ()=>onReady(undefined);},[player,onReady]);
  return null;
}

export default function App(){
  const [lang,setLang]=useState<Language>(readLanguage);
  const t=copy[lang];
  const {width,fontScale}=useWindowDimensions();
  const tablet=!tv && width>=720 && width/fontScale>=620;
  const [about,setAbout]=useState(false);
  const [queue,setQueue]=useState(demo.slice(0,6));
  const [token,setToken]=useState("");
  const [live,setLive]=useState(false);
  const [settings,setSettings]=useState(false);
  const [video,setVideo]=useState(false);
  const [preload,setPreload]=useState(false);
  const [prepared,setPrepared]=useState<VideoPlayer>();
  const [backup,setBackup]=useState<ReturnType<typeof restoreBackup>>();
  const [youtube,setYouTube]=useState<{id:string; requestedAt:number}|null>(null);
  const [classification,setClassification]=useState<"seen"|"rejected"|null>(null);
  const lastShortcut=useRef({type:"",at:0});
  const [notice,setNotice]=useState<{area:string;render:(t:Copy)=>string}>();
  const notify=(render:(t:Copy)=>string,area="film")=>setNotice({area,render});
  const feedback=(area:string)=>notice?.area===area &&
    <Text style={styles.meta} accessibilityLiveRegion="polite">{notice.render(t)}</Text>;
  const [json,setJson]=useState("");
  const [googleClient,setGoogleClient]=useState("");
  const [driveToken,setDriveToken]=useState("");
  const [busy,setBusy]=useState(false);
  const candidates=useRef<Film[]>(demo.slice(6));
  const loading=useRef(false);
  const touched=useRef(new Set(demo.slice(0,6).map(f=>f.id)));
  const request=useRef<AbortController|null>(null);
  const lastMove=useRef(0);
  const catalogueLanguage=useRef<Language>("fr");
  const film=live?queue[0]:demoFilm(queue[0],t);
  useEffect(()=>()=>request.current?.abort(),[]);

  useEffect(()=>{
    const missing=6-queue.length;
    if(missing<=0 || loading.current || candidates.current.length===0)return;
    if(!live){
      setQueue(current=>mergeQueue(current,candidates.current.splice(0,missing)));
      return;
    }
    const controller=request.current;
    if(!controller || controller.signal.aborted)return;
    loading.current=true;
    const next=candidates.current.splice(0,missing).filter(f=>!touched.current.has(f.id));
    next.forEach(f=>touched.current.add(f.id));
    Promise.all(next.map(async f=>{
      const card=await details(token,f,controller.signal,catalogueLanguage.current).catch(()=>f);
      await Promise.all([image(card.poster_path,"w342"),image(card.backdrop_path)].filter(Boolean)
        .map(url=>Image.prefetch(url!).catch(()=>false)));
      return card;
    })).then(cards=>{
      if(request.current!==controller || controller.signal.aborted)return;
      loading.current=false;
      setQueue(current=>mergeQueue(current,cards));
    });
  },[queue,live,token]);

  async function loadCatalogue(){
    const key=token.trim();
    request.current?.abort();loading.current=false;
    const controller=new AbortController();request.current=controller;
    setBusy(true);notify(c=>c.loading,"catalogue");
    try{
      const response=await tmdb(key,discoverRoute(backup,lang),controller.signal);
      const films=(response.results as Film[]).filter(f=>Number.isInteger(f.id)&&typeof f.title==="string"&&!backup?.excluded.has(f.id));
      if(!films.length){notify(c=>c.empty,"catalogue");return;}
      const cards=await Promise.all(films.slice(0,6).map(f=>details(key,f,controller.signal,lang).catch(()=>f)));
      if(controller.signal.aborted)return;
      candidates.current=films.slice(6);
      touched.current=new Set(cards.map(f=>f.id));
      catalogueLanguage.current=lang;setToken(key);setLive(true);setQueue(cards);setSettings(false);setNotice(undefined);
      for(const card of cards)for(const url of [image(card.poster_path,"w342"),image(card.backdrop_path)])if(url)void Image.prefetch(url).catch(()=>false);
    }catch(e){if(!controller.signal.aborted)notify(c=>requestError(e,c),"catalogue");}
    finally{if(!controller.signal.aborted)setBusy(false);}
  }

  function next(){
    if(Date.now()-lastMove.current<160)return;
    lastMove.current=Date.now();
    if(queue.length===1){notify(c=>c.end);return;}
    setQueue(current=>current.length>1?current.slice(1):current);
  }
  async function openStreaming(){
    try{
      if(Platform.OS==="android"){
        openApplication(tv?"com.netflix.ninja":"com.netflix.mediaclient");
      }else{await Linking.openURL("https://www.netflix.com/browse");}
      notify(c=>c.requested);
    }catch{
      try{await Linking.openURL("https://www.netflix.com/browse");notify(c=>c.requested);}
      catch{notify(c=>c.unavailable);}
    }
  }
  function openYouTube(id:string){setYouTube({id,requestedAt:performance.now()});}
  const trailer=trailerFor(film,live,supportsYouTube);
  function playTrailer(){
    if(trailer?.type==="local")setVideo(true);
    if(trailer?.type==="youtube")openYouTube(trailer.id);
  }
  useEffect(()=>{
    if(!tv || Platform.OS!=="android")return;
    const listener=DeviceEventEmitter.addListener("cinechoixMediaKey",()=>{
      if(!settings && !video && !youtube && !classification)playTrailer();
    });
    return ()=>listener.remove();
  },[settings,video,youtube,classification,film,live]);
  useTVEventHandler(event=>{
    if(!tv || settings || video || youtube || classification || event.eventKeyAction===0)return;
    const now=Date.now();
    if(lastShortcut.current.type===event.eventType && now-lastShortcut.current.at<250)return;
    lastShortcut.current={type:event.eventType,at:now};
    switch(event.eventType){
      case "up":setSettings(true);break;
      case "down":next();break;
      case "left":setClassification("seen");break;
      case "right":setClassification("rejected");break;
      case "playPause":if(Platform.OS!=="android")playTrailer();break;
    }
  });

  const backdrop=image(film.backdrop_path);
  const artwork=backdrop || image(film.poster_path,"w500");
  const localArtwork=!live && film.id===1;
  const source=artwork?{uri:artwork}:localArtwork?require("./assets/big-buck-bunny.jpg"):null;

  const watchFocused=tv && !video && !youtube && !classification && !settings;
  const info=<View style={styles.info}>
    <Text accessibilityRole="header" style={styles.title}>{film.title}</Text>
    <View style={styles.metadata}>
      <Text style={styles.meta}>{[film.release_date?.slice(0,4),film.runtime && film.runtime+" min"].filter(Boolean).join("   ·   ")}</Text>
      {typeof film.vote_average==="number" && <Text style={styles.rating}
        accessibilityLabel={t.rating+" "+film.vote_average.toFixed(1)+" / 10"}>★ {film.vote_average.toFixed(1).replace(".",lang==="fr"?",":".")} / 10</Text>}
    </View>
    {film.director && <Text style={styles.meta}>{t.director} · {film.director}</Text>}
    <Text style={styles.overview} numberOfLines={tv?4:undefined}>{film.overview || t.noSynopsis}</Text>
    {localArtwork && <Text style={styles.meta}>© Blender Foundation · CC BY 3.0</Text>}
  </View>;
  const actions=<View style={[styles.actions,!tv && styles.mobileActions]}>
    <Action label={tv?"OK  "+t.watch:t.open} onPress={()=>void openStreaming()} primary preferred={watchFocused}/>
    <Action disabled={!trailer} focusable={!tv} label={"▶  "+t.trailer} onPress={playTrailer}/>
    <Action focusable={!tv} label={tv?"↓  "+t.undecided:t.next} onPress={next}/>
    <Action focusable={!tv} label={(tv?"←  ":"")+t.seen} onPress={()=>setClassification("seen")}/>
    <Action focusable={!tv} label={(tv?"→  ":"")+t.rejected} onPress={()=>setClassification("rejected")}/>
  </View>;
  const footer=<View style={styles.footer}>
    <Text style={styles.meta} accessibilityLiveRegion="polite">{t.ahead(queue.length-1)}</Text>
    {feedback("film")}
  </View>;
  const artworkView=source && <Image source={source} accessible={false}
    style={tv?styles.poster:tablet?styles.tabletPoster:styles.mobilePoster} contentFit={backdrop || localArtwork?"cover":"contain"}/>;
  function closeSettings(){setSettings(false);setAbout(false);}
  function changeLanguage(){
    const language=lang==="fr"?"en":"fr";
    setLang(language);
    try{saveLanguage(language);setNotice(undefined);}
    catch{notify(c=>c.unsavedLanguage,"language");}
  }
  const settingsBack=()=>{if(about)setAbout(false);else closeSettings();};
  return <InsetsView style={styles.safe}>
    <StatusBar barStyle={tv?"light-content":"dark-content"} hidden={tv}/>
    <View style={styles.screen}>
      <View style={styles.header}>
        <Signature/>
        <Action label={(tv?"↑  ":"")+t.settings} onPress={()=>setSettings(true)} focusable={!tv}/>
      </View>
      {tv?<><View style={styles.card}>{info}{artworkView}</View><View style={styles.toolbar}>{actions}{footer}</View></>:
        <ScrollView contentContainerStyle={styles.mobileCard}>
          {tablet?<View style={styles.tabletCard}>{artworkView}<View style={styles.tabletCopy}>{info}{actions}{footer}</View></View>:
            <>{artworkView}{info}{actions}{footer}</>}
        </ScrollView>}
    </View>
    {preload && <PreparedPlayer onReady={setPrepared}/>}
    {video && <Trailer close={()=>setVideo(false)} prepared={preload?prepared:undefined} t={t}/>}
    {youtube && <Modal visible onRequestClose={()=>setYouTube(null)}>
      <InsetsView style={[styles.safe,{backgroundColor:colors.night}]}><View style={styles.videoPage}>
        <YouTube id={youtube.id} requestedAt={youtube.requestedAt} t={t}/>
        <Action label={t.back} onPress={()=>setYouTube(null)} preferred={tv} primary/>
      </View></InsetsView>
    </Modal>}
    {classification && <Modal visible onRequestClose={()=>setClassification(null)}>
      <InsetsView style={styles.safe}><ScrollView contentContainerStyle={styles.settingsContent}>
        <Text accessibilityRole="header" style={styles.title}>{classification==="seen"?t.seen:t.rejected}</Text>
        <Text style={styles.overview}>{film.title}</Text>
        <Action label={t.confirm} onPress={()=>{setClassification(null);next();}} preferred={tv} primary/>
        <Action label={t.cancel} onPress={()=>setClassification(null)}/>
      </ScrollView></InsetsView>
    </Modal>}
    <Modal visible={settings} onRequestClose={settingsBack}>
      <InsetsView style={styles.safe}>
        {about?<ScrollView key="about" contentContainerStyle={styles.settingsContent}>
          <Text accessibilityRole="header" style={styles.title}>{t.about}</Text>
          <Signature/><Text style={styles.studio}>{t.studio}</Text>
          <Text style={styles.overview}>{t.slogan}</Text>
          <View style={styles.section}>
            <Text accessibilityRole="header" style={styles.sectionTitle}>{t.data}</Text>
            <Text style={styles.overview}>{t.tmdbCredit}</Text>
            <Text accessibilityRole="header" style={styles.sectionTitle}>{t.videoCredit}</Text>
            <Text style={styles.overview}>{t.blenderCredit}</Text>
          </View>
          <Action label={t.backSettings} onPress={()=>setAbout(false)} preferred={tv} primary/>
        </ScrollView>:<ScrollView key="settings" contentContainerStyle={styles.settingsContent} keyboardShouldPersistTaps="handled">
          <Text accessibilityRole="header" style={styles.title}>{t.settings}</Text>
          <View style={styles.actions}>
            <Action label={t.back} onPress={closeSettings} preferred={tv} primary/>
            <Action label={t.about} onPress={()=>setAbout(true)}/>
          </View>
          <Text style={styles.meta}>{t.language} · {lang==="fr"?"Français":"English"}</Text>
          <View style={styles.actions}>
            <Action label={lang==="fr"?"English":"Français"} onPress={changeLanguage}/>
          </View>
          {feedback("language")}
          <View style={styles.section}>
            <Text accessibilityRole="header" style={styles.sectionTitle}>{t.players}</Text>
            {supportsYouTube?<Action label={t.testYoutube} onPress={()=>{closeSettings();openYouTube("YE7VzlLtp-4");}}/>:
              <Text style={styles.meta}>{t.ytUnavailable}</Text>}
            <Action label={preload?t.disablePreload:t.preload} onPress={()=>setPreload(!preload)}/>
          </View>
          <View style={styles.section}>
            <Text accessibilityRole="header" style={styles.sectionTitle}>{t.catalog}</Text>
            <TextInput value={token} onChangeText={setToken} secureTextEntry autoCapitalize="none"
              accessibilityLabel={t.token} placeholder={t.tokenHint} placeholderTextColor={tv?colors.ice:colors.slate} style={styles.input}/>
            <Action label={busy?t.reload:t.load} onPress={()=>void loadCatalogue()}/>
            {feedback("catalogue")}
          </View>
          <View style={styles.section}>
            <Text accessibilityRole="header" style={styles.sectionTitle}>{t.legacy}</Text>
            <Text style={styles.overview}>{t.legacyInfo}</Text>
            <TextInput value={json} onChangeText={setJson} multiline accessibilityLabel={t.json}
              placeholder={t.paste} placeholderTextColor={tv?colors.ice:colors.slate} style={styles.input}/>
            <Action label={t.restore} onPress={()=>{
              try{
                const b=restoreBackup(json);setBackup(b);setJson("");
                notify(c=>c.applied(b.region,b.filmCount,b.providers.length),"backup");
              }catch{notify(c=>c.invalidBackup,"backup");}
            }}/>
            {feedback("backup")}
          </View>
          <View style={styles.section}>
            <Text accessibilityRole="header" style={styles.sectionTitle}>Google Drive</Text>
            <TextInput value={googleClient} onChangeText={setGoogleClient} autoCapitalize="none"
              accessibilityLabel={t.oauth} placeholder={t.oauth} placeholderTextColor={tv?colors.ice:colors.slate} style={styles.input}/>
            <Action label={t.code} onPress={()=>
              void driveDeviceCode(googleClient.trim()).then(code=>notify(()=>`Google · ${code.url} · ${code.userCode}`,"google"))
                .catch(e=>notify(c=>requestError(e,c),"google"))}/>
            {feedback("google")}
            <TextInput value={driveToken} onChangeText={setDriveToken} secureTextEntry autoCapitalize="none"
              accessibilityLabel={t.drive} placeholder={t.drive} placeholderTextColor={tv?colors.ice:colors.slate} style={styles.input}/>
            <Action label={t.testDrive} onPress={()=>{
              const value=driveToken.trim();setDriveToken("");
              if(value)void driveProbe(value).then(count=>notify(c=>c.backups(count),"drive")).catch(e=>notify(c=>requestError(e,c),"drive"));
            }}/>
          </View>
          {feedback("drive")}
        </ScrollView>}
      </InsetsView>
    </Modal>
  </InsetsView>;
}
