import {useContext, useEffect, useRef, useState} from "react";
import * as ReactNative from "react-native";
import {BackHandler, DeviceEventEmitter, FlatList, Image as LocalImage, Linking, Modal, Platform, Pressable, SafeAreaView, ScrollView, Share, StatusBar, StyleSheet, Text, TextInput, useWindowDimensions, View} from "react-native";
import {useEvent} from "expo";
import {getRandomBytesAsync} from "expo-crypto";
import {Image} from "expo-image";
import {useVideoPlayer, VideoView, VideoPlayer} from "expo-video";
import {Directory, File, FileMode, Paths} from "expo-file-system";
import {catalogueEndpoint, details, discoverRoute, Film, image, mergeQueue, tmdb} from "./model";

import {colors, copy, Copy, demoFilm, Language, requestError, trailerFor} from "./presentation";
import {styles} from "./styles";
import {readLanguage, saveLanguage} from "./languagePreference";
import {libraryCopy, categories, providerIds, services} from "./libraryCopy";
import {movieOffer, movieResults, rankMovies, searchLocal, searchMovies} from "./catalogue";
import {
  activeProfile, backupLimit, classifyFilm, createProfile, criteriaFrom, excludedFilms, exportBackup, importBackup, initialProfiles,
  IncorrectPin, renameProfile, selectProfile, setFavorite, setProfilePin, undoClassification, updateProfile, updateProfileHistory, type Criteria, type History, type Profile, type ProfileStore,
} from "./profiles";
import {loadProfiles, saveProfiles} from "./profileStorage";
import {createPin, validPin} from "./profilePin";
import {TvFilm, TvSynopsis, tvColors} from "./TvFilm";
import {TvProfiles} from "./TvProfiles";
import {platformLogos, TvSettingAppearance, TvSettingOption, TvSettings, tvSettingsStyles} from "./TvSettings";
import {YouTube} from "./YouTube";

const tv = Platform.isTV;
const androidTV = tv && Platform.OS==="android";
const tvRelease = androidTV && !__DEV__;
type Offer = NonNullable<Awaited<ReturnType<typeof movieOffer>>>;
type FilmControl = "watch"|"trailer"|"next";
type TvSection = "platforms"|"criteria"|"profiles"|"language"|"backup"|"about";
const endpoint = catalogueEndpoint(process.env.EXPO_PUBLIC_CATALOGUE_URL);
const {useTVEventHandler}=ReactNative as typeof ReactNative & {
  useTVEventHandler: (handler: (event: {eventType:string;eventKeyAction?:number})=>void)=>void;
};
// The pinned RN TV release exposes Android window insets through this native view.
const InsetsView: typeof SafeAreaView = Platform.OS==="android" && !tv
  ? require("react-native/src/private/components/safeareaview/SafeAreaView_INTERNAL_DO_NOT_USE").default
  : tv ? View : SafeAreaView;
const mark = require("./assets/brand/mark.png");
const trailerSource = require("./assets/big-buck-bunny-trailer.mp4");
const demoOffset=3_000_000_000;
const demo: Film[] = Array.from({length:61},(_,i)=>({
  id:demoOffset+i+1,title:"",overview:"",release_date:i===0?"2008-01-01":"2024-01-01",
  vote_average:i===0?7.5:7.2,...(i===0?{director:"Sacha Goedegebure",runtime:10}:{})
}));

function localFilm(film: Film, t: Copy) {
  return {...demoFilm({...film,id:film.id-demoOffset},t),id:film.id};
}

function prefetchArtwork(film:Film) {
  const poster=image(film.poster_path,"w500");
  const backdrop=image(film.backdrop_path,androidTV?"w1280":"w780");
  for(const url of new Set([backdrop || poster,androidTV ? poster : undefined]))
    if(url)void Image.prefetch(url,"memory").catch(()=>false);
}

function Signature({compact=false}: {compact?:boolean}){
  return <View style={[styles.signature,compact && filmBar.signature]}>
    <LocalImage source={mark} fadeDuration={0} style={[styles.mark,compact && filmBar.mark]} tintColor={tv?colors.ice:colors.slate} accessible={false} />
    <Text style={[styles.brand,compact && filmBar.brand]} numberOfLines={1}>Cineligia</Text>
  </View>;
}

function FilmCommand({label, accessibilityLabel=label, arrow, press, focusedByDefault=false, primary, disabled, onFocus, compact, onLongPress}: {
  label:string;accessibilityLabel?:string;arrow?:string;press:()=>void;focusedByDefault?:boolean;
  primary?:boolean;disabled?:boolean;onFocus?:()=>void;compact?:boolean;onLongPress?:()=>void;
}) {
  const [focused,setFocused]=useState(false);
  const button=useRef<View>(null);
  useEffect(()=>{
    if(!focusedByDefault || disabled)return;
    const frame=requestAnimationFrame(()=>button.current?.requestTVFocus());
    return ()=>cancelAnimationFrame(frame);
  },[focusedByDefault,disabled]);
  return <Pressable ref={button} accessibilityRole="button" accessibilityLabel={accessibilityLabel} accessibilityState={{disabled}}
    disabled={disabled} focusable={!disabled} hasTVPreferredFocus={focusedByDefault && !disabled}
    onFocus={()=>{setFocused(true);onFocus?.();}} onBlur={()=>setFocused(false)} onPress={press} onLongPress={onLongPress}
    style={[filmBar.command,compact && filmBar.compact,primary && !disabled && filmBar.primary,focused && filmBar.focus]}>
    <Text numberOfLines={1} adjustsFontSizeToFit minimumFontScale={0.72}
      style={[filmBar.label,primary && !disabled && filmBar.primaryLabel,disabled && filmBar.disabled]}>
      {arrow && <Text style={filmBar.key}>{arrow}  </Text>}{label}
    </Text>
  </Pressable>;
}

const filmBar=StyleSheet.create({
  bar:{flexDirection:"row",alignItems:"center",gap:6,padding:5,backgroundColor:tvColors.surface,
    borderColor:"#4A5D77",borderWidth:1,borderRadius:15,minHeight:44},
  playback:{borderWidth:0,borderRadius:0,paddingVertical:3,paddingHorizontal:22,minHeight:40},
  signature:{gap:5,marginRight:6},
  mark:{width:24,height:24},
  brand:{fontSize:17,letterSpacing:0},
  command:{flex:1.15,borderRadius:10,borderWidth:2,borderColor:"transparent",height:34,justifyContent:"center",paddingHorizontal:7},
  compact:{flex:0,minWidth:100},
  label:{fontSize:15,color:tvColors.ink,fontWeight:"600",textAlign:"center"},
  primary:{backgroundColor:tvColors.accent},
  primaryLabel:{color:"#101725"},
  focus:{borderColor:tvColors.ink},
  disabled:{color:"#9BAAC0",textDecorationLine:"line-through"},
  shortcut:{flex:1,paddingHorizontal:3,color:"#CED7E2",fontWeight:"500"},
  key:{color:tvColors.accent},
  divider:{height:22,width:1,backgroundColor:"#4A5D77"},
});

const tvSetup=StyleSheet.create({
  welcome:{flexGrow:1,justifyContent:"center",alignItems:"center",paddingHorizontal:48,paddingVertical:28,gap:26},
  form:{width:"100%",maxWidth:480,alignSelf:"center",gap:12},
  filmMenu:{flex:1,width:"100%",maxWidth:670,alignSelf:"center",padding:36,gap:12},
  emptyFilm:{flex:1,alignItems:"center",justifyContent:"center",gap:16},
});

function TvPlaybackBar({lang,playing,toggle,close,actions=[],watch}: {
  lang:Language;playing:boolean;toggle?:()=>void;close:()=>void;
  actions?:readonly {arrow:string;label:string;press:()=>void}[];
  watch?:{press:()=>void;disabled:boolean};
}) {
  return <View style={[filmBar.bar,filmBar.playback]}>
    <Signature compact/>
    <View style={filmBar.divider} accessible={false}/>
    {actions.map(({arrow,label,press})=><FilmCommand key={arrow} arrow={arrow} label={label} press={press}/>)}
    {watch && <>
      <View style={filmBar.divider} accessible={false}/>
      <FilmCommand label={copy[lang].watch} press={watch.press} disabled={watch.disabled} primary/>
    </>}
    <FilmCommand label={playing?"Ⅱ  Pause":lang==="fr"?"▶  Lecture":"▶  Play"} disabled={!toggle}
      press={()=>toggle?.()}/>
    <FilmCommand label={"↩  "+(lang==="fr"?"Retour":"Back")} accessibilityLabel={copy[lang].back}
      focusedByDefault press={close}/>
  </View>;
}

function Action({label, onPress, primary=false, preferred=false, focusable=true, disabled=false, selected}: {
  label:string;onPress:()=>void;primary?:boolean;preferred?:boolean;focusable?:boolean;disabled?:boolean;selected?:boolean;
}) {
  const [focused,setFocused] = useState(false);
  const compact=useContext(TvSettingAppearance);
  return <Pressable accessibilityRole="button" accessibilityLabel={label} accessibilityState={{disabled,selected}} disabled={disabled}
    hasTVPreferredFocus={preferred} focusable={focusable && !disabled}
    onFocus={()=>setFocused(true)} onBlur={()=>setFocused(false)} onPress={onPress}
    style={({pressed})=>compact
      ? [tvSettingsStyles.button,(primary || selected) && tvSettingsStyles.selected,focused && tvSettingsStyles.focus,pressed && styles.pressed]
      : [styles.button,(primary || selected) && styles.primary,focused && styles.focus,pressed && styles.pressed]}>
    <Text style={compact ? [tvSettingsStyles.text,focused && styles.focusText,disabled && styles.disabledText] :
      [styles.buttonText,(primary || selected) && styles.primaryText,focused && styles.focusText,disabled && styles.disabledText]}>{label}</Text>
  </Pressable>;
}

function Trailer({close,prepared,t,lang}: {close:()=>void;prepared?:VideoPlayer;t:Copy;lang:Language}) {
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
  if(androidTV)return <Modal visible statusBarTranslucent navigationBarTranslucent onRequestClose={close}>
    <View style={{flex:1,backgroundColor:"black"}}>
      <VideoView player={player} style={styles.video} nativeControls contentFit="contain"
        onFirstFrameRender={()=>setFirstFrame(value=>value??Math.round(performance.now()-started.current))}/>
      <Text style={styles.videoMeta} accessibilityLiveRegion="polite">{status==="error"?t.videoError:
        firstFrame!==undefined?`${t.firstFrame} · ${firstFrame} ms · © Blender Foundation · CC BY 3.0`:
          "© Blender Foundation · CC BY 3.0"}</Text>
      <TvPlaybackBar lang={lang} playing={isPlaying} toggle={()=>isPlaying?player.pause():player.play()} close={close}/>
    </View>
  </Modal>;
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
  const m=libraryCopy[lang];
  const {width,fontScale}=useWindowDimensions();
  const tablet=!tv && width>=720 && width/fontScale>=620;
  const [panel,setPanel]=useState<"about"|"search"|"favorites"|"profiles">();
  const [tvSection,setTvSection]=useState<TvSection>("platforms");
  const [filmMenu,setFilmMenu]=useState<"actions"|"synopsis">();
  const [selectedFilm,setSelectedFilm]=useState<Film>();
  const [query,setQuery]=useState("");
  const [searchResults,setSearchResults]=useState<Film[]>();
  const [searching,setSearching]=useState(false);
  const searchRequest=useRef<AbortController | undefined>(undefined);
  const [store,setStore]=useState(initialProfiles);
  const stored=useRef(store);
  const [hydrated,setHydrated]=useState(false);
  const [loadFailed,setLoadFailed]=useState(false);
  const writes=useRef(Promise.resolve());
  const profile=activeProfile(store);
  const [profileName,setProfileName]=useState("");
  const [profileEditor,setProfileEditor]=useState<"add"|"rename">();
  const [profileReady,setProfileReady]=useState(false);
  const [pinForm,setPinForm]=useState<{kind:"unlock"; target:Profile}|{kind:"edit"; target:Profile}>();
  const [pin,setPin]=useState("");
  const [newPin,setNewPin]=useState("");
  const [confirmPin,setConfirmPin]=useState("");
  const [pinField,setPinField]=useState<"current"|"new"|"confirm">("current");
  const [pinBusy,setPinBusy]=useState(false);
  const [criteria,setCriteria]=useState<Criteria>(profile.criteria);
  const [platformSaved,setPlatformSaved]=useState(false);
  const [numberFilters,setNumberFilters]=useState({runtime:"0",minYear:"0",maxYear:"0"});
  const [backupPreview,setBackupPreview]=useState<{owner:string; data:ReturnType<typeof importBackup>}>();
  const backupPicker=useRef(0);
  const [exported,setExported]=useState("");
  const [opinion,setOpinion]=useState<boolean>();
  const [offers,setOffers]=useState<Awaited<ReturnType<typeof movieOffer>>>();
  const [tvOffer,setTvOffer]=useState<{key:string;value:Offer|null|"error"}>();
  const [checkingOffer,setCheckingOffer]=useState(false);
  const offerRequest=useRef<AbortController | undefined>(undefined);
  const [queue,setQueue]=useState(demo.slice(0,6));
  const [live,setLive]=useState(false);
  const [settings,setSettings]=useState(false);
  const [video,setVideo]=useState(false);
  const [youtube,setYoutube]=useState<{id:string;url:string}>();
  const tvFocus=useRef<FilmControl>("watch");
  const directionStart=useRef<{key:string;control:FilmControl} | undefined>(undefined);
  const [preload,setPreload]=useState(false);
  const [prepared,setPrepared]=useState<VideoPlayer>();
  const [classification,setClassification]=useState<"seen"|"rejected"|null>(null);
  const lastShortcut=useRef({type:"",at:0});
  const [notice,setNotice]=useState<{area:string;render:(t:Copy)=>string}>();
  const notify=(render:(t:Copy)=>string,area="film")=>setNotice({area,render});
  const feedback=(area:string)=>notice?.area===area &&
    <Text style={styles.meta} accessibilityLiveRegion="polite">{notice.render(t)}</Text>;
  const [json,setJson]=useState("");
  const [busy,setBusy]=useState(false);
  const candidates=useRef<Film[]>(demo.slice(6));
  const loading=useRef(false);
  const touched=useRef(new Set(demo.slice(0,6).map(f=>f.id)));
  const request=useRef<AbortController|null>(null);
  const lastMove=useRef(0);
  const catalogueLanguage=useRef<Language>("fr");
  const cataloguePage=useRef({next:2,last:1});
  const film=selectedFilm ?? (live?queue[0]:localFilm(queue[0],t));
  const realFilm=film.id<demoOffset;
  const awaitingFilm=tvRelease && !realFilm;
  const selectedProviders=androidTV?providerIds(profile.criteria.providers):profile.criteria.providers;
  const discoveryCriteria=selectedProviders.length<=40 ? {...profile.criteria,providers:selectedProviders} : profile.criteria;
  const offerKey=`${film.id}/${profile.id}/${profile.criteria.region}/${profile.criteria.providers.join(",")}`;
  const currentTvOffer=tvOffer?.key===offerKey ? tvOffer.value : undefined;
  const favorite=profile.history.entries.some(entry=>entry.id===film.id && entry.liked);

  function resetDiscovery(history=profile.history) {
    request.current?.abort();
    offerRequest.current?.abort();
    setBusy(false);
    loading.current=false;
    setLive(false);
    setSelectedFilm(undefined);
    const excluded=excludedFilms(history);
    const fresh=demo.filter(item=>!excluded.has(item.id));
    // Keep a usable offline starting point when all sample titles were rated.
    const films=fresh.length ? fresh : demo;
    candidates.current=films.slice(6);
    touched.current=new Set(films.slice(0,6).map(item=>item.id));
    setQueue(films.slice(0,6));
  }

  function hydrate(){
    setLoadFailed(false);
    void loadProfiles().then(data=>{
      stored.current=data;
      setStore(data);
      resetDiscovery(activeProfile(data).history);
      setHydrated(true);
    }).catch(()=>setLoadFailed(true));
  }
  useEffect(()=>{
    hydrate();
    return ()=>{
      request.current?.abort();
      searchRequest.current?.abort();
      offerRequest.current?.abort();
    };
  },[]);

  function changeStore(update:(current:ProfileStore)=>ProfileStore|Promise<ProfileStore>,
    success?:(updated:ProfileStore)=>void, failed?:(error:unknown)=>void) {
    if(!hydrated)return;
    writes.current=writes.current.then(async()=>{
      const updated=await update(stored.current);
      await saveProfiles(updated);
      stored.current=updated;
      setStore(updated);
      success?.(updated);
    }).catch(error=>failed ? failed(error) : notify(()=>m.diskError,"data"));
  }

  function clearPinForm() {
    setPinForm(undefined);setPin("");setNewPin("");setConfirmPin("");setNotice(undefined);
  }

  function pinFailure(error:unknown) {
    setPinBusy(false);
    notify(()=>error instanceof IncorrectPin ? m.badPin : m.diskError,"pin");
  }

  function changeProfile(update:(current:ProfileStore)=>ProfileStore|Promise<ProfileStore>) {
    setPinBusy(true);
    changeStore(update,updated=>{
      searchRequest.current?.abort();
      backupPicker.current++;
      resetDiscovery(activeProfile(updated).history);
      setJson("");setQuery("");setSearchResults(undefined);setSearching(false);
      setClassification(null);setOffers(undefined);setCheckingOffer(false);
      setProfileName("");setProfileEditor(undefined);setExported("");setBackupPreview(undefined);
      if(androidTV)resetSettingsDraft(activeProfile(updated).criteria);
      clearPinForm();setPinBusy(false);setProfileReady(true);
      setPanel(undefined);
    },pinFailure);
  }

  function chooseProfile(target:Profile) {
    if (pinBusy) return;
    if (profileReady && target.id===profile.id) {setPanel(undefined);return;}
    if (target.pin) {clearPinForm();setPinField("current");setPinForm({kind:"unlock",target});}
    else changeProfile(current=>selectProfile(current,target.id));
  }

  function submitPin(remove=false) {
    if (!pinForm || pinBusy) return;
    const {kind,target}=pinForm;
    const currentCode=pin;
    if (target.pin && !validPin(currentCode)) {notify(()=>m.badPin,"pin");return;}
    if (kind==="edit" && !remove && (!validPin(newPin) || newPin!==confirmPin)) {
      notify(()=>m.pinMismatch,"pin");return;
    }
    setPin("");setNewPin("");setConfirmPin("");
    if (kind==="unlock") {changeProfile(current=>selectProfile(current,target.id,currentCode));return;}
    setPinBusy(true);
    changeStore(async current=>setProfilePin(current,target.id,currentCode,
      remove ? undefined : await createPin(newPin,await getRandomBytesAsync(16))),()=>{
      clearPinForm();setPinBusy(false);notify(()=>m.pinSaved,"pin");
    },pinFailure);
  }

  useEffect(()=>{
    if(!selectedFilm)return;
    const listener=BackHandler.addEventListener("hardwareBackPress",()=>{
      searchRequest.current?.abort();
      setSelectedFilm(undefined);
      return true;
    });
    return ()=>listener.remove();
  },[selectedFilm]);

  useEffect(()=>{
    offerRequest.current?.abort();
    setOffers(undefined);
    setCheckingOffer(false);
  },[film.id,profile.id]);

  useEffect(()=>{
    if(!androidTV || !profileReady || !realFilm || !endpoint)return;
    const controller=new AbortController();
    void movieOffer(endpoint,film.id,profile.criteria.region,controller.signal,profile.criteria.providers).then(
      value=>{if(!controller.signal.aborted)setTvOffer({key:offerKey,value:value??null});},
      ()=>{if(!controller.signal.aborted)setTvOffer({key:offerKey,value:"error"});},
    );
    return ()=>controller.abort();
  },[offerKey,profileReady]);

  useEffect(()=>{
    const missing=6-queue.length;
    if(missing<=0 || loading.current)return;
    if(!live){
      if(candidates.current.length)setQueue(current=>mergeQueue(current,candidates.current.splice(0,missing)));
      return;
    }
    const controller=request.current;
    if(!endpoint || !controller || controller.signal.aborted)return;
    if(candidates.current.length===0 && cataloguePage.current.next>cataloguePage.current.last)return;
    loading.current=true;
    void (async()=>{
      const excluded=excludedFilms(profile.history);
      try{
        const pageLimit=cataloguePage.current.next+2;
        while(candidates.current.length<missing && cataloguePage.current.next<=Math.min(cataloguePage.current.last,pageLimit)){
          const page=cataloguePage.current.next;
          const response=await tmdb(endpoint,discoverRoute(discoveryCriteria,catalogueLanguage.current)+`&page=${page}`,controller.signal);
          if(controller.signal.aborted)return;
          cataloguePage.current.next++;
          const films=movieResults(response.results).filter(f=>!excluded.has(f.id) && !touched.current.has(f.id));
          films.forEach(f=>touched.current.add(f.id));
          candidates.current.push(...rankMovies(films,profile.history));
        }
        const upcoming=candidates.current.splice(0,missing).filter(item=>!excluded.has(item.id));
        const cards=await Promise.all(upcoming.map(f=>details(endpoint,f,controller.signal,catalogueLanguage.current).catch(()=>f)));
        if(controller.signal.aborted)return;
        cards.forEach(prefetchArtwork);
        if(!controller.signal.aborted && cards.length){
          const latest=excludedFilms(activeProfile(stored.current).history);
          setQueue(current=>{
            const available=mergeQueue(current,cards).filter(card=>!latest.has(card.id));
            return available.length?available:current;
          });
        }
      }catch(e){if(!controller.signal.aborted)notify(c=>requestError(e,c));}
      finally{if(!controller.signal.aborted)loading.current=false;}
    })();
  },[queue,live,profile]);

  async function loadCatalogue(fromSettings=false){
    const key=endpoint;
    if(!key){notify(c=>c.catalogueUnavailable,"catalogue");return;}
    request.current?.abort();loading.current=false;
    const controller=new AbortController();request.current=controller;
    setBusy(true);notify(c=>c.loading,"catalogue");
    try{
      const excluded=excludedFilms(profile.history);
      const route=discoverRoute(discoveryCriteria,lang);
      const films:Film[]=[];
      let page=1, last=1;
      do {
        const response=await tmdb(key,route+`&page=${page}`,controller.signal);
        last=Math.min(500,Number(response.total_pages)||1);
        const found=movieResults(response.results).filter(f=>!excluded.has(f.id));
        films.splice(0,films.length,...mergeQueue(films,found));
        page++;
      }while(films.length<6 && page<=last && page<=4);
      if(controller.signal.aborted)return;
      if(!films.length){notify(c=>c.empty,fromSettings?"catalogue":"film");return;}
      const ranked=rankMovies(films,profile.history);
      const cards=await Promise.all(ranked.slice(0,6).map(f=>details(key,f,controller.signal,lang).catch(()=>f)));
      if(controller.signal.aborted)return;
      candidates.current=ranked.slice(6);
      touched.current=new Set(films.map(f=>f.id));
      cataloguePage.current={next:page,last};
      catalogueLanguage.current=lang;setLive(true);setQueue(cards);
      if(fromSettings){setSelectedFilm(undefined);closeSettings();}
      setNotice(undefined);
      cards.forEach(prefetchArtwork);
    }catch(e){if(!controller.signal.aborted)notify(c=>requestError(e,c),fromSettings?"catalogue":"film");}
    finally{if(!controller.signal.aborted)setBusy(false);}
  }

  useEffect(()=>{
    if(profileReady && endpoint)void loadCatalogue();
  },[profileReady,profile.id,profile.criteria,lang]);

  function next(){
    if(selectedFilm){searchRequest.current?.abort();tvFocus.current="watch";setSelectedFilm(undefined);return;}
    if(awaitingFilm)return;
    if(Date.now()-lastMove.current<160)return;
    lastMove.current=Date.now();
    if(queue.length===1){
      if(live && (candidates.current.length || cataloguePage.current.next<=cataloguePage.current.last))
        setQueue(current=>[...current]);
      else notify(c=>c.end);
      return;
    }
    tvFocus.current="watch";
    setQueue(current=>current.length>1?current.slice(1):current);
  }
  async function openStreaming(){
    if(!realFilm){
      if(film.id!==demoOffset+1)return;
      try{await Linking.openURL("https://peach.blender.org/download/");}
      catch{notify(c=>c.failed);}
      return;
    }
    if(androidTV && currentTvOffer!=="error"){
      if(currentTvOffer)setOffers(currentTvOffer);
      return;
    }
    if(!endpoint || checkingOffer)return;
    const controller=new AbortController();
    offerRequest.current?.abort();
    offerRequest.current=controller;
    setCheckingOffer(true);
    try{
      setNotice(undefined);
      const offer=await movieOffer(endpoint,film.id,profile.criteria.region,controller.signal,
        androidTV?profile.criteria.providers:undefined);
      if(!controller.signal.aborted){
        if(androidTV)setTvOffer({key:offerKey,value:offer??null});
        setOffers(offer);
        if(!offer)notify(()=>m.noOffer);
      }
    }catch(e){if(!controller.signal.aborted)notify(c=>requestError(e,c));}
    finally{if(!controller.signal.aborted)setCheckingOffer(false);}
  }

  async function runSearch(){
    const term=query.trim();
    if(!term || searching)return;
    if(tvRelease && !endpoint){notify(c=>c.catalogueUnavailable,"search");return;}
    const controller=new AbortController();
    searchRequest.current?.abort();
    searchRequest.current=controller;
    setSearching(true);
    setSearchResults(undefined);
    setNotice(undefined);
    try{
      const matches=endpoint ? await searchMovies(endpoint,term,lang,controller.signal) :
        searchLocal(demo.map(item=>localFilm(item,t)),term);
      if(!controller.signal.aborted)setSearchResults([...new Map(matches.map(item=>[item.id,item])).values()].slice(0,20));
    }catch(e){if(!controller.signal.aborted)notify(c=>requestError(e,c),"search");}
    finally{if(!controller.signal.aborted)setSearching(false);}
  }

  async function showFilm(item:Film){
    searchRequest.current?.abort();
    const controller=new AbortController();
    searchRequest.current=controller;
    tvFocus.current="watch";
    setSelectedFilm(item.id>=demoOffset?localFilm(item,t):item);
    closeSettings(false);
    if(item.id<demoOffset && endpoint){
      const result=await details(endpoint,item,controller.signal,lang).catch(()=>item);
      if(!controller.signal.aborted)setSelectedFilm(current=>current?.id===item.id?result:current);
    }
  }

  function changeHistory(update:(history:History)=>History, success?:(history:History)=>void){
    const owner=profile.id;
    changeStore(current=>updateProfileHistory(current,owner,update),updated=>{
      if(updated.activeId===owner)success?.(activeProfile(updated).history);
    });
  }

  function toggleFavorite(){
    changeHistory(history=>{
      const already=history.entries.some(entry=>entry.id===film.id && entry.liked);
      return setFavorite(history,film,!already);
    });
  }

  function confirmClassification(){
    if(!classification)return;
    changeHistory(history=>classifyFilm(history,film,classification,opinion),history=>{
      tvFocus.current="watch";
      const excluded=excludedFilms(history);
      candidates.current=candidates.current.filter(card=>!excluded.has(card.id));
      setQueue(current=>{
        const remaining=current.filter(card=>!excluded.has(card.id));
        return remaining.length?(live?rankMovies(remaining,history):remaining):[...current];
      });
      searchRequest.current?.abort();
      setSelectedFilm(undefined);
      setClassification(null);
    });
  }

  function openClassification(kind:"seen"|"rejected"){
    if(!hydrated || awaitingFilm)return;
    setOpinion(undefined);
    setClassification(kind);
  }
  const trailer=trailerFor(realFilm?film:{...film,id:film.id-demoOffset},realFilm,!tvRelease);
  function finishTrailer(){
    setNotice(undefined);
    setYoutube(undefined);
  }
  function playTrailer(){
    if(trailer?.type==="local")setVideo(true);
    if(trailer?.type==="youtube"){
      if(androidTV && film.trailer)setYoutube({id:film.trailer,url:trailer.url});
      else void Linking.openURL(trailer.url).catch(()=>notify(()=>m.trailerUnavailable));
    }
  }
  useEffect(()=>{
    if(!profileReady || !tv || Platform.OS!=="android")return;
    const listener=DeviceEventEmitter.addListener("cinechoixMediaKey",()=>{
      if(!settings && !filmMenu && !video && !youtube && !classification && !offers)playTrailer();
    });
    return ()=>listener.remove();
  },[profileReady,settings,filmMenu,video,youtube,classification,film.id,film.trailer,offers]);
  const canWatch=realFilm ? !!endpoint && currentTvOffer!==null : film.id===demoOffset+1;
  useTVEventHandler(event=>{
    if(!profileReady || !tv || settings || filmMenu || video || youtube || classification || offers)return;
    if(event.eventKeyAction===0){
      if(androidTV && directionStart.current?.key!==event.eventType)
        directionStart.current={key:event.eventType,control:tvFocus.current};
      return;
    }
    const origin=directionStart.current?.key===event.eventType ? directionStart.current.control : tvFocus.current;
    directionStart.current=undefined;
    // Let Android move between the two actions before applying the edge shortcuts.
    if(androidTV && ((event.eventType==="right" && origin==="watch" && trailer) ||
      (event.eventType==="left" && origin==="trailer" && canWatch)))return;
    const now=Date.now();
    if(lastShortcut.current.type===event.eventType && now-lastShortcut.current.at<250)return;
    lastShortcut.current={type:event.eventType,at:now};
    switch(event.eventType){
      case "up":if(androidTV)openTvSettings();else setSettings(true);break;
      case "down":next();break;
      case "left":openClassification("seen");break;
      case "right":openClassification("rejected");break;
      case "playPause":if(Platform.OS!=="android")playTrailer();break;
      case "menu":if(androidTV)setFilmMenu("actions");break;
      case "info":if(androidTV && !awaitingFilm && film.overview)setFilmMenu("synopsis");break;
    }
  });

  const backdrop=image(film.backdrop_path);
  const artwork=backdrop || image(film.poster_path,"w500");
  const localArtwork=film.id===demoOffset+1;
  const source=artwork?{uri:artwork}:localArtwork?require("./assets/big-buck-bunny.jpg"):null;

  const watchFocused=tv && !video && !classification && !settings;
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
  const focusedFallback=watchFocused && !(realFilm?endpoint:localArtwork);
  const actions=<View style={[styles.actions,!tv && styles.mobileActions]}>
    <Action label={tv?"OK  "+t.watch:realFilm?m.offer:m.demoWatch} onPress={()=>void openStreaming()}
      primary preferred={watchFocused && (realFilm || localArtwork)} disabled={realFilm?!endpoint:!localArtwork}/>
    <Action disabled={!trailer} focusable={!tv} label={"▶  "+(trailer?.type==="youtube"?t.externalTrailer:t.trailer)} onPress={playTrailer}/>
    <Action focusable={!tv || focusedFallback} preferred={focusedFallback} label={selectedFilm?m.returnDiscovery:tv?"↓  "+t.undecided:t.next} onPress={next}/>
    <Action focusable={!tv} label={(tv?"←  ":"")+t.seen} onPress={()=>openClassification("seen")}/>
    <Action focusable={!tv} label={(tv?"→  ":"")+t.rejected} onPress={()=>openClassification("rejected")}/>
    {!tv && <Action label={favorite?m.remove:m.add} onPress={toggleFavorite} disabled={!hydrated}/>}
  </View>;
  const footer=<View style={styles.footer}>
    <Text style={styles.meta} accessibilityLiveRegion="polite">{t.ahead(queue.length-1)}</Text>
    {feedback("film")}
    {checkingOffer && <Text style={styles.meta}>{m.checkingOffer}</Text>}
  </View>;
  const tvFilmActive=!settings && !filmMenu && !video && !youtube && !classification && !offers;
  const tvDefault:FilmControl=tvFocus.current==="trailer" && trailer ? "trailer" :
    canWatch ? "watch" : trailer ? "trailer" : "next";
  const shortcut=(key:string,label:string)=><Text style={[filmBar.label,filmBar.shortcut]} numberOfLines={1}
    adjustsFontSizeToFit minimumFontScale={0.72}><Text style={filmBar.key}>{key}</Text>  {label}</Text>;
  const tvCommands=androidTV && <View style={filmBar.bar}>
    {shortcut("←",t.seen)}
    {shortcut("↑",t.settings)}
    {tvDefault==="next" ? <FilmCommand label={"↓  "+(selectedFilm?m.returnDiscovery:t.undecided)} press={next}
      focusedByDefault={tvFilmActive} onLongPress={()=>setFilmMenu("actions")}
      onFocus={()=>{tvFocus.current="next";}}/> : shortcut("↓",selectedFilm?m.returnDiscovery:t.undecided)}
    {shortcut("→",t.rejected)}
    <View style={filmBar.divider} accessible={false}/>
    <FilmCommand label={"OK  "+t.watch} press={()=>void openStreaming()} disabled={!canWatch} primary
      focusedByDefault={tvFilmActive && tvDefault==="watch"} onLongPress={()=>setFilmMenu("actions")}
      onFocus={()=>{tvFocus.current="watch";}}/>
    <FilmCommand label={"▶  "+t.trailer} press={playTrailer} disabled={!trailer}
      focusedByDefault={tvFilmActive && tvDefault==="trailer"} onLongPress={()=>setFilmMenu("actions")}
      onFocus={()=>{tvFocus.current="trailer";}}/>
  </View>;
  const artworkStyle=tv?styles.poster:tablet?styles.tabletPoster:styles.mobilePoster;
  const artworkView=localArtwork
    ? <LocalImage source={source} fadeDuration={0} accessible={false} style={artworkStyle} resizeMode="cover"/>
    : source && <Image source={source} cachePolicy="memory" accessible={false}
        style={artworkStyle} contentFit={backdrop?"cover":"contain"}/>;
  function closeSettings(cancelSearch=true){
    if(cancelSearch)searchRequest.current?.abort();
    setSearching(false);
    setSettings(false);
    setPanel(undefined);
    backupPicker.current++;
    setBackupPreview(undefined);
    setJson("");
    setExported("");
    setNotice(undefined);
  }
  function openPanel(nextPanel:typeof panel){
    setNotice(undefined);
    setPanel(nextPanel);
    setSettings(true);
    if(nextPanel==="search")setSearchResults(undefined);
    if(nextPanel==="profiles")resetSettingsDraft(profile.criteria);
  }
  function resetSettingsDraft(saved:Criteria){
    setPlatformSaved(false);
    setCriteria(saved);
    setNumberFilters({runtime:String(saved.runtime),minYear:String(saved.minYear),maxYear:String(saved.maxYear)});
  }
  function openTvSettings(){
    resetSettingsDraft(profile.criteria);
    setPanel(undefined);
    setSettings(true);
  }
  function selectTvSection(section:TvSection){
    if(section===tvSection || pinBusy)return;
    if(pinForm)clearPinForm();
    setProfileEditor(undefined);
    setBackupPreview(undefined);
    setNotice(undefined);
    setTvSection(section);
  }
  function previewBackup(text:string){
    backupPicker.current++;
    setBackupPreview(undefined);
    try{setBackupPreview({owner:profile.id,data:importBackup(text)});setNotice(undefined);}
    catch{notify(c=>c.invalidBackup,"backup");}
  }
  async function pickBackup(){
    const pending=++backupPicker.current;
    setBackupPreview(undefined);
    try{
      const picked=await File.pickFileAsync({mimeTypes:["application/json","text/plain"]});
      if(picked.canceled || pending!==backupPicker.current || stored.current.activeId!==profile.id)return;
      const file=picked.result;
      if(file.size>backupLimit)throw new Error();
      const handle=file.open(FileMode.ReadOnly);
      try {
        const bytes=handle.readBytes(backupLimit+1);
        if(bytes.length>backupLimit)throw new Error();
        previewBackup(new TextDecoder("utf-8",{fatal:true}).decode(bytes));
      } finally { handle.close(); }
    }catch(e){
      if(pending===backupPicker.current && !String(e).toLowerCase().includes("cancel"))notify(c=>c.invalidBackup,"backup");
    }
  }
  async function saveBackupFile(){
    const filename="cineligia-"+new Date().toISOString().slice(0,10)+".json";
    try{
      const output=exportBackup(profile);
      if(Platform.OS==="android"){
        const directory=await Directory.pickDirectoryAsync();
        directory.createFile(filename,"application/json").write(output);
        notify(()=>m.archiveSaved,"backup");
      }else if(!tv){
        const file=new File(Paths.cache,filename);
        file.create({overwrite:true});
        file.write(output);
        try {await Share.share({url:file.uri});}
        finally {file.delete();}
      }
    }catch(error){
      if(!String(error).toLowerCase().includes("cancel"))notify(()=>m.exportError,"backup");
    }
  }
  function restoreConfirmed(){
    if(!backupPreview || backupPreview.owner!==profile.id)return;
    const {owner,data:replacement}=backupPreview;
    setBackupPreview(undefined);
    changeStore(current=>current.activeId===owner ? updateProfile(current,owner,replacement) : current,updated=>{
      if(updated.activeId!==owner)return;
      setJson("");resetDiscovery(activeProfile(updated).history);
      notify(c=>c.applied(replacement.criteria.region,replacement.history.entries.length,replacement.criteria.providers.length),"backup");
    });
  }
  function saveCriteria(platformsOnly=false){
    if(platformsOnly){setPlatformSaved(false);setNotice(undefined);}
    try{
      const values=Object.fromEntries(Object.entries(numberFilters).map(([key,value])=>[key,Number(value)]));
      const checked=criteriaFrom(platformsOnly ? {...profile.criteria,providers:criteria.providers} :
        {...criteria,...values,region:criteria.region.trim().toUpperCase(),
          providers:androidTV?profile.criteria.providers:criteria.providers});
      changeStore(current=>updateProfile(current,profile.id,{criteria:checked}),()=>{
        setCriteria(current=> !androidTV?checked : platformsOnly ? {...current,providers:checked.providers} :
          {...checked,providers:current.providers});
        resetDiscovery();
        if(platformsOnly)setPlatformSaved(true);
        else notify(()=>m.saved,"criteria");
      },platformsOnly?()=>notify(()=>m.diskError,"criteria"):undefined);
    }catch{notify(()=>m.badCriteria,"criteria");}
  }
  function setChoice(key:"providers"|"genres",value:number,aliases:readonly number[]=[]){
    const group=[value,...aliases];
    if(androidTV && tvSection==="platforms"){setPlatformSaved(false);setNotice(undefined);}
    setCriteria(current=>({...current,[key]:current[key].some(id=>group.includes(id))?
      current[key].filter(id=>!group.includes(id)):[...current[key],value]}));
  }
  function changeLanguage(language:Language=lang==="fr"?"en":"fr"){
    if(language===lang)return;
    setLang(language);
    try{saveLanguage(language);setNotice(undefined);}
    catch{notify(c=>c.unsavedLanguage,"language");}
  }
  const settingsBack=()=>{
    if(pinBusy)return;
    if(profileEditor){setProfileEditor(undefined);setNotice(undefined);return;}
    if(pinForm){clearPinForm();return;}
    if(backupPreview){setBackupPreview(undefined);return;}
    if(androidTV && (panel==="search" || panel==="favorites")){closeSettings();setFilmMenu("actions");return;}
    if(panel){searchRequest.current?.abort();setSearching(false);setPanel(undefined);}
    else closeSettings();
  };
  useEffect(()=>{
    if(!androidTV || profileReady || (!profileEditor && !pinForm))return;
    const listener=BackHandler.addEventListener("hardwareBackPress",()=>{
      if(!pinBusy){
        if(pinForm)clearPinForm();
        else {setProfileEditor(undefined);setNotice(undefined);}
      }
      return true;
    });
    return ()=>listener.remove();
  },[profileReady,profileEditor,pinForm,pinBusy]);
  const entries=panel==="favorites"?profile.history.entries.filter(entry=>entry.liked && (!tvRelease || entry.id<demoOffset)).map(entry=>{
    const item={id:entry.id,title:entry.title,overview:"",release_date:"",vote_average:0,genre_ids:entry.genres};
    return item.id>=demoOffset?localFilm(item,t):item;
  }):searchResults;

  const pinInput=(field:typeof pinField,label:string,value:string)=><Action
    label={`${label}  ${"•".repeat(value.length)}`.trimEnd()}
    selected={pinField===field} onPress={()=>setPinField(field)} disabled={pinBusy}/>;
  const updatePin={current:setPin,new:setNewPin,confirm:setConfirmPin}[pinField];
  const pinFields=pinForm && <View style={styles.section}>
    <Text accessibilityRole="header" style={styles.sectionTitle}>{pinForm.target.id==="default"?m.family:pinForm.target.name}</Text>
    {pinForm.target.pin && pinInput("current",m.currentPin,pin)}
    {pinForm.kind==="edit" && <>
      {pinInput("new",m.newPin,newPin)}
      {pinInput("confirm",m.confirmPin,confirmPin)}
    </>}
    <View style={styles.actions}>
      {"1234567890".split("").map(digit=><Action key={digit} label={digit} disabled={pinBusy}
        onPress={()=>updatePin(value=>value.length<4?value+digit:value)}/>)}
      <Action label={m.erasePinDigit} disabled={pinBusy} onPress={()=>updatePin(value=>value.slice(0,-1))}/>
    </View>
    {feedback("pin")}
    <Action label={t.confirm} onPress={()=>submitPin()} disabled={pinBusy} primary preferred={tv}/>
    {pinForm.kind==="edit" && pinForm.target.pin &&
      <Action label={m.removePin} onPress={()=>submitPin(true)} disabled={pinBusy}/>}
    <Action label={t.cancel} onPress={clearPinForm} disabled={pinBusy}/>
  </View>;
  const profileChoices=<>
    {store.profiles.map((item,index)=><Action key={item.id} label={item.id==="default"?m.family:item.name}
      selected={profileReady && item.id===profile.id} preferred={tv && !profileReady && index===0}
      disabled={pinBusy} onPress={()=>chooseProfile(item)}/>)}
    <TextInput style={styles.input} accessibilityLabel={m.profileName} placeholder={m.profileName} maxLength={40}
      placeholderTextColor={tv?colors.ice:colors.slate} value={profileName} onChangeText={setProfileName}/>
    <Action label={m.addProfile} disabled={pinBusy || !profileName.trim()} onPress={()=>{
      try {
        createProfile(stored.current,profileName);
        changeProfile(current=>createProfile(current,profileName));
      } catch {notify(()=>m.badProfileName,"pin");}
    }}/>
    {!profileReady && feedback("pin")}
  </>;
  function editTvProfile(kind:"add"|"rename"){
    setNotice(undefined);
    setProfileName(kind==="rename"?profile.name:"");
    setProfileEditor(kind);
  }
  const tvProfileChoices=<TvProfiles profiles={store.profiles} preferredId={profileReady?undefined:profile.id} family={m.family}
    add={m.addProfileAction} locked={m.locked} disabled={pinBusy} choose={chooseProfile} create={()=>editTvProfile("add")}/>;
  const tvProfileForm=profileEditor && <View style={tvSetup.form}>
    <Text accessibilityRole="header" style={styles.sectionTitle}>{profileEditor==="rename"?m.renameProfile:m.addProfileAction}</Text>
    <TextInput style={styles.input} accessibilityLabel={m.newName} placeholder={m.newName} maxLength={40}
      placeholderTextColor={colors.ice} value={profileName} onChangeText={setProfileName}/>
    <View style={styles.actions}>
      <Action label={t.cancel} preferred onPress={()=>{setNotice(undefined);setProfileEditor(undefined);}} disabled={pinBusy}/>
      <Action label={profileEditor==="rename"?t.confirm:m.addProfile} primary disabled={pinBusy || !profileName.trim()} onPress={()=>{
        if(profileEditor==="add"){
          changeProfile(current=>createProfile(current,profileName));
        }else{
          setPinBusy(true);
          changeStore(current=>renameProfile(current,profile.id,profileName),()=>{
            setPinBusy(false);setProfileEditor(undefined);
          },()=>{setPinBusy(false);notify(()=>m.badProfileName,"pin");});
        }
      }}/>
    </View>
    {feedback("pin")}
  </View>;
  const aboutContent=<>
          <Signature/><Text style={styles.studio}>{t.studio}</Text>
          <Text style={styles.overview}>{t.slogan}</Text>
          <View style={styles.section}>
            <Text accessibilityRole="header" style={styles.sectionTitle}>{t.data}</Text>
            <Image source={require("./assets/brand/tmdb.png")} style={{width:120,height:16}} contentFit="contain"
              accessible accessibilityLabel="TMDB"/>
            <Text style={styles.overview}>{t.tmdbCredit}</Text>
            <Text style={styles.overview}>{m.source}</Text>
            <Text style={styles.overview}>{androidTV
              ? lang==="fr"?"Le lecteur intégré utilise YouTube, qui peut diffuser ses propres annonces."
                :"The embedded player uses YouTube, which may show its own ads."
              : m.externalVideoInfo}</Text>
            {androidTV && <Action label={lang==="fr"?"Confidentialité Google":"Google Privacy Policy"}
              onPress={()=>void Linking.openURL("https://policies.google.com/privacy").catch(()=>notify(c=>c.failed,"data"))}/>}
            {!tvRelease && <>
              <Text accessibilityRole="header" style={styles.sectionTitle}>{t.videoCredit}</Text>
              <Text style={styles.overview}>{t.blenderCredit}</Text>
            </>}
          </View>

  </>;
  const criteriaContent=<>
            <View style={androidTV?tvSettingsStyles.field:undefined}>
              <Text style={styles.meta}>{m.region}</Text>
              <TextInput style={androidTV?[styles.input,tvSettingsStyles.input,tvSettingsStyles.value]:styles.input}
                accessibilityLabel={m.region} value={criteria.region} autoCapitalize="characters"
                maxLength={2} onChangeText={region=>setCriteria(current=>({...current,region}))}/>
            </View>
            {(["runtime","minYear","maxYear"] as const).map(key=><View key={key} style={androidTV?tvSettingsStyles.field:undefined}>
              <Text style={styles.meta}>{m[key]}</Text>
              <TextInput style={androidTV?[styles.input,tvSettingsStyles.input,tvSettingsStyles.value]:styles.input} accessibilityLabel={m[key]} keyboardType="number-pad" maxLength={4}
                value={numberFilters[key]} onChangeText={value=>setNumberFilters(current=>({...current,[key]:value}))}/>
            </View>)}
            {!androidTV && <><Text style={styles.meta}>{m.platforms}</Text>
            <View style={styles.actions}>{services.map(([id,name,...aliases])=><Action key={id} label={name}
              selected={criteria.providers.some(value=>value===id || aliases.some(alias=>alias===value))}
              onPress={()=>setChoice("providers",id,aliases)}/>)}</View></>}
            <Text style={styles.meta}>{m.genres}</Text>
            <View style={styles.actions}>{categories.map(([id,fr,en])=><Action key={id} label={lang==="fr"?fr:en}
              selected={criteria.genres.includes(id)} onPress={()=>setChoice("genres",id)}/>)}</View>
            <Action label={m.save} onPress={()=>saveCriteria()}/>
            {feedback("criteria")}
  </>;
  const backupContent=<>
            <Text style={styles.overview}>{t.legacyInfo}</Text>
            <TextInput value={json} onChangeText={setJson} multiline autoCorrect={false} autoCapitalize="none" accessibilityLabel={t.json}
              placeholder={t.paste} placeholderTextColor={tv?colors.ice:colors.slate}
              style={androidTV?[styles.input,tvSettingsStyles.input]:styles.input}/>
            <Action label={t.restore} disabled={!hydrated || !json.trim()} onPress={()=>previewBackup(json)}/>
            {(!tv || Platform.OS==="android") && <Action label={m.chooseFile} disabled={!hydrated} onPress={()=>void pickBackup()}/>}
            {backupPreview && <View style={styles.section}>
              <Text accessibilityRole="header" style={styles.sectionTitle}>{m.importTitle}</Text>
              <Text style={styles.meta}>{profile.id==="default"?m.family:profile.name}</Text>
              <Text style={styles.overview}>{m.importBody}</Text>
              <View style={styles.actions}>
                <Action label={t.cancel} onPress={()=>setBackupPreview(undefined)} preferred={tv}/>
                <Action label={t.confirm} onPress={restoreConfirmed} primary/>
              </View>
            </View>}
            {(!tv || Platform.OS==="android") && <Action label={m.saveArchive} disabled={!hydrated} onPress={()=>void saveBackupFile()}/>}
            <Action label={m.exportJson} disabled={!hydrated} onPress={()=>{
              try{setExported(exportBackup(profile));}
              catch{notify(()=>m.exportError,"backup");}
            }}/>
            {exported!=="" && <>
              <Text style={styles.meta} selectable>{exported}</Text>
              {!tv && <Action label={m.share} onPress={()=>void Share.share({message:exported})
                .catch(()=>notify(()=>m.exportError,"backup"))}/>}
            </>}
            {feedback("backup")}
  </>;
  const tvSections:readonly (readonly [TvSection,string])[]=[
    ["platforms",m.tvPlatforms],["criteria",m.tvCriteria],["profiles",m.tvProfiles],
    ["language",t.language],["backup",m.tvBackup],["about",t.about],
  ];
  const tvDetails={
    platforms:<>
      <Text style={styles.meta}>{m.platformsHint}</Text>
      <View style={tvSettingsStyles.grid}>{services.map(([id,name,...aliases])=>
        <View key={id} style={tvSettingsStyles.cell}>
          <TvSettingOption label={name} logo={platformLogos[id]}
            selected={criteria.providers.some(value=>value===id || aliases.some(alias=>alias===value))}
            onPress={()=>setChoice("providers",id,aliases)}/>
        </View>)}</View>
      <View style={tvSettingsStyles.actions}><Action label={m.savePlatforms} primary onPress={()=>saveCriteria(true)}/></View>
      {platformSaved && <Text style={styles.meta} accessibilityLiveRegion="polite">{m.saved}</Text>}
      {feedback("criteria")}
    </>,
    criteria:criteriaContent,
    profiles:pinFields ?? tvProfileForm ?? <>
      <View style={tvSettingsStyles.actions}>
        <Action label={m.managePin} onPress={()=>{
          clearPinForm();setPinField(profile.pin?"current":"new");setPinForm({kind:"edit",target:profile});
        }}/>
        {profile.id!=="default" && <Action label={m.renameProfile} onPress={()=>editTvProfile("rename")}/>}
      </View>
      {feedback("pin")}
      {tvProfileChoices}
    </>,
    language:<>
      <TvSettingOption selected={lang==="fr"} label="Français" onPress={()=>changeLanguage("fr")}/>
      <TvSettingOption selected={lang==="en"} label="English" onPress={()=>changeLanguage("en")}/>
      {feedback("language")}
    </>,
    backup:backupContent,
    about:aboutContent,
  };
  if(!profileReady) return <InsetsView style={styles.safe}>
    <ScrollView contentContainerStyle={androidTV?tvSetup.welcome:styles.settingsContent} keyboardShouldPersistTaps="handled">
      <Signature/>
      <Text accessibilityRole="header" style={styles.title}>{m.chooseProfile}</Text>
      {hydrated ? pinFields ?? (androidTV ? tvProfileForm ?? tvProfileChoices : profileChoices) :
        <Text style={styles.meta}>{loadFailed?m.diskError:m.pending}</Text>}
      {loadFailed && <Action label={m.retry} onPress={hydrate} preferred={tv}/>}
    </ScrollView>
  </InsetsView>;

  return <InsetsView style={styles.safe}>
    <StatusBar barStyle={tv?"light-content":"dark-content"} hidden={tv}/>
    {androidTV ? awaitingFilm ? <View style={tvSetup.emptyFilm}>
      <Signature/>
      <Text accessibilityRole="header" style={styles.sectionTitle}>{busy?t.loading:t.catalog}</Text>
      {!busy && (feedback("film") || feedback("catalogue") || <Text style={styles.meta}>{t.catalogueUnavailable}</Text>)}
      <FilmCommand label={busy?t.loading:m.retry} compact focusedByDefault={tvFilmActive}
        press={()=>{if(!busy)void loadCatalogue();}} onLongPress={()=>setFilmMenu("actions")}/>
      <Text style={styles.meta}>↑  {t.settings}   ·   {m.tvActionHint}</Text>
    </View> : <TvFilm film={film} lang={lang} profile={profile.id==="default"?m.family:profile.name}
      local={localArtwork} reading={tvFilmActive}
      logos={currentTvOffer && currentTvOffer!=="error"?currentTvOffer.logos:undefined}
      noOffer={currentTvOffer===null ? (profile.criteria.providers.length?m.noSelectedOffer:m.noOffer) : undefined}
      signature={<Signature/>} commands={tvCommands} hint={m.tvActionHint}
      feedback={<>{feedback("film")}{(checkingOffer || (realFilm && currentTvOffer===undefined)) &&
        <Text style={styles.meta} accessibilityLiveRegion="polite">{m.checkingOffer}</Text>}</>}/>
    : <View style={styles.screen}>
      <View style={styles.header}>
        <Signature/>
        <View style={styles.actions}>
          {!tv && <Action label={m.search} onPress={()=>openPanel("search")}/>}
          {!tv && <Action label={m.favorites} onPress={()=>openPanel("favorites")}/>}
          <Action label={(tv?"↑  ":"")+t.settings} onPress={()=>setSettings(true)} focusable={!tv}/>
        </View>
      </View>
      {tv?<><View style={styles.card}>{info}{artworkView}</View><View style={styles.toolbar}>{actions}{footer}</View></>:
        <ScrollView contentContainerStyle={styles.mobileCard}>
          {tablet?<View style={styles.tabletCard}>{artworkView}<View style={styles.tabletCopy}>{info}{actions}{footer}</View></View>:
            <>{artworkView}{info}{actions}{footer}</>}
        </ScrollView>}
    </View>}
    {offers && <Modal visible onRequestClose={()=>setOffers(undefined)}>
      <InsetsView style={styles.safe}><ScrollView contentContainerStyle={styles.settingsContent}>
        <Text accessibilityRole="header" style={styles.title}>{m.offer}</Text>
        <Text style={styles.overview}>{offers.providers.join(" · ")}</Text>
        <Text style={styles.meta}>{m.source}</Text>
        <Action label={m.offer} preferred={tv} primary onPress={()=>void Linking.openURL(offers.url)
          .catch(()=>notify(c=>c.failed)).finally(()=>setOffers(undefined))}/>
        <Action label={t.cancel} onPress={()=>setOffers(undefined)}/>
      </ScrollView></InsetsView>
    </Modal>}
    {preload && <PreparedPlayer onReady={setPrepared}/>}
    {video && <Trailer close={()=>setVideo(false)} prepared={preload?prepared:undefined} t={t} lang={lang}/>}
    {youtube && <Modal visible statusBarTranslucent navigationBarTranslucent onRequestClose={finishTrailer}>
      <YouTube id={youtube.id} lang={lang} close={finishTrailer} fallback={<>
        <Action label={lang==="fr"?"Ouvrir dans YouTube":"Open in YouTube"} onPress={()=>void Linking.openURL(youtube.url)
          .then(finishTrailer).catch(()=>notify(()=>m.trailerUnavailable,"youtube"))}/>
        {feedback("youtube")}
      </>} commands={(toggle,playing)=><TvPlaybackBar lang={lang} toggle={toggle} playing={playing} close={finishTrailer}
        actions={[
          {arrow:"←",label:t.seen,press:()=>{finishTrailer();openClassification("seen");}},
          {arrow:"↑",label:t.settings,press:()=>{finishTrailer();openTvSettings();}},
          ...(!selectedFilm ? [{arrow:"↓",label:t.undecided,press:()=>{finishTrailer();next();}}] : []),
          {arrow:"→",label:t.rejected,press:()=>{finishTrailer();openClassification("rejected");}},
        ]} watch={{disabled:!canWatch || currentTvOffer===undefined,
          press:()=>{finishTrailer();void openStreaming();}}}/>}/>
    </Modal>}
    {classification && <Modal visible onRequestClose={()=>setClassification(null)}>
      <InsetsView style={styles.safe}><ScrollView contentContainerStyle={styles.settingsContent}>
        <Text accessibilityRole="header" style={styles.title}>{classification==="seen"?t.seen:t.rejected}</Text>
        <Text style={styles.overview}>{film.title}</Text>
        {classification==="seen" && <View style={styles.actions}>
          <Action label={m.like} selected={opinion===true} onPress={()=>setOpinion(true)}/>
          <Action label={m.dislike} selected={opinion===false} onPress={()=>setOpinion(false)}/>
          <Action label={m.neutral} selected={opinion===undefined} onPress={()=>setOpinion(undefined)}/>
        </View>}
        {feedback("data")}
        <Action label={t.confirm} onPress={confirmClassification} preferred={tv} primary/>
        <Action label={t.cancel} onPress={()=>setClassification(null)}/>
      </ScrollView></InsetsView>
    </Modal>}
    {filmMenu && <Modal visible onRequestClose={()=>setFilmMenu(filmMenu==="synopsis"?"actions":undefined)}>
      <View style={[styles.safe,tvSetup.filmMenu]}>
        <TvSettingAppearance.Provider value>
          {filmMenu==="synopsis"?<>
            <Text accessibilityRole="header" numberOfLines={2} style={styles.sectionTitle}>{film.title}</Text>
            <TvSynopsis key={film.id} text={film.overview || t.noSynopsis} lang={lang}/>
            <View style={tvSettingsStyles.actions}>
              <Action label={m.backActions} preferred onPress={()=>setFilmMenu("actions")}/>
            </View>
          </>:<>
            <Text accessibilityRole="header" style={styles.title}>{m.tvActions}</Text>
            {!awaitingFilm && !!film.overview && <Action label={m.readSynopsis} preferred onPress={()=>setFilmMenu("synopsis")}/>}
            <Action label={m.search} preferred={awaitingFilm || !film.overview}
              onPress={()=>{setFilmMenu(undefined);openPanel("search");}}/>
            <Action label={m.favorites} onPress={()=>{setFilmMenu(undefined);openPanel("favorites");}}/>
            {!awaitingFilm && <Action label={favorite?m.remove:m.add} disabled={!hydrated} onPress={toggleFavorite}/>}
            <Action label={m.undo} disabled={!profile.history.undoId} onPress={()=>changeHistory(
              undoClassification,history=>{resetDiscovery(history);setFilmMenu(undefined);notify(()=>m.undone);})}/>
            {feedback("data")}
            <Action label={t.back} onPress={()=>setFilmMenu(undefined)}/>
          </>}
        </TvSettingAppearance.Provider>
      </View>
    </Modal>}
    <Modal visible={settings} onRequestClose={settingsBack}>
      <InsetsView style={styles.safe}>
        {androidTV && !panel ? <TvSettings title={t.settings} entries={tvSections} active={tvSection} onSelect={selectTvSection}>
          {tvDetails[tvSection]}
        </TvSettings>:panel==="about"?<ScrollView key="about" contentContainerStyle={styles.settingsContent}>
          <Text accessibilityRole="header" style={styles.title}>{t.about}</Text>
          {aboutContent}
          <Action label={t.backSettings} onPress={settingsBack} preferred={tv} primary/>
        </ScrollView>:panel==="search" || panel==="favorites"?<FlatList key={panel} contentContainerStyle={styles.settingsContent} keyboardShouldPersistTaps="handled"
          data={entries ?? []} keyExtractor={item=>String(item.id)}
          renderItem={({item})=><Action label={[item.title,item.release_date?.slice(0,4)].filter(Boolean).join(" · ")}
            onPress={()=>void showFilm(item)}/>}
          ListHeaderComponent={<View style={styles.section}>
          <Text accessibilityRole="header" style={styles.title}>{m[panel]}</Text>
          <Action label={androidTV?m.backActions:t.backSettings} onPress={settingsBack} preferred={tv} primary/>
          {panel==="search" && <View style={styles.section}>
            <TextInput value={query} onChangeText={setQuery} accessibilityLabel={m.searchHint} placeholder={m.searchHint}
              placeholderTextColor={tv?colors.ice:colors.slate} style={styles.input}
              maxLength={120} returnKeyType="search" onSubmitEditing={()=>void runSearch()}/>
            <Action label={searching?m.searching:m.submit} disabled={searching || !query.trim()} onPress={()=>void runSearch()}/>
            {feedback("search")}
          </View>}
          {entries?.length===0 && <Text style={styles.meta}>{panel==="favorites"?m.noFavorites:t.empty}</Text>}
          </View>}/>
        :panel==="profiles"?<ScrollView key="profiles" contentContainerStyle={styles.settingsContent} keyboardShouldPersistTaps="handled">
          <Text accessibilityRole="header" style={styles.title}>{m.profiles}</Text>
          <Action label={t.backSettings} onPress={settingsBack} preferred={tv} primary/>
          {pinFields ?? (androidTV?tvProfileForm:undefined) ?? <>
          <Action label={m.managePin} onPress={()=>{
            clearPinForm();setPinField(profile.pin?"current":"new");setPinForm({kind:"edit",target:profile});
          }}/>
          {androidTV && profile.id!=="default" && <Action label={m.renameProfile} onPress={()=>editTvProfile("rename")}/>}
          {feedback("pin")}
          {androidTV?tvProfileChoices:profileChoices}
          <View style={styles.section}>
            <Text accessibilityRole="header" style={styles.sectionTitle}>{m.criteria}</Text>
            {criteriaContent}
          </View>
          </>}
        </ScrollView>:<ScrollView key="settings" contentContainerStyle={styles.settingsContent} keyboardShouldPersistTaps="handled">
          <Text accessibilityRole="header" style={styles.title}>{t.settings}</Text>
          <View style={styles.actions}>
            <Action label={t.back} onPress={()=>closeSettings()} preferred={tv} primary/>
            <Action label={t.about} onPress={()=>openPanel("about")}/>
          </View>
          <Text style={styles.meta}>{t.language} · {lang==="fr"?"Français":"English"}</Text>
          <View style={styles.actions}>
            <Action label={lang==="fr"?"English":"Français"} onPress={()=>changeLanguage()}/>
          </View>
          {feedback("language")}
          <View style={styles.section}>
            <View style={styles.actions}>
              <Action label={m.search} onPress={()=>openPanel("search")}/>
              <Action label={m.favorites} onPress={()=>openPanel("favorites")}/>
              <Action label={m.profiles} disabled={!hydrated} onPress={()=>openPanel("profiles")}/>
              <Action label={favorite?m.remove:m.add} disabled={!hydrated} onPress={toggleFavorite}/>
              <Action label={m.undo} disabled={!profile.history.undoId} onPress={()=>changeHistory(
                undoClassification,history=>{resetDiscovery(history);notify(()=>m.undone,"data");})}/>
            </View>
            {!hydrated && <Text style={styles.meta}>{loadFailed?m.diskError:m.pending}</Text>}
            {loadFailed && <Action label={m.retry} onPress={hydrate}/>}
            {feedback("data")}
          </View>
          <View style={styles.section}>
            <Text accessibilityRole="header" style={styles.sectionTitle}>{t.players}</Text>
            <Action label={preload?t.disablePreload:t.preload} onPress={()=>setPreload(!preload)}/>
          </View>
          <View style={styles.section}>
            <Text accessibilityRole="header" style={styles.sectionTitle}>{t.catalog}</Text>
            {endpoint?<Action label={busy?t.reload:t.load} onPress={()=>void loadCatalogue(true)}/>:
              <Text style={styles.meta}>{t.catalogueUnavailable}</Text>}
            {feedback("catalogue")}
          </View>
          <View style={styles.section}>
            <Text accessibilityRole="header" style={styles.sectionTitle}>{t.legacy}</Text>
            {backupContent}
          </View>

        </ScrollView>}
      </InsetsView>
    </Modal>
  </InsetsView>;
}
