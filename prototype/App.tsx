import {useEffect, useRef, useState} from "react";
import * as ReactNative from "react-native";
import {BackHandler, DeviceEventEmitter, FlatList, Image as LocalImage, Linking, Modal, Platform, Pressable, SafeAreaView, ScrollView, Share, StatusBar, Text, TextInput, useWindowDimensions, View} from "react-native";
import {useEvent} from "expo";
import {getRandomBytesAsync} from "expo-crypto";
import {Image} from "expo-image";
import {useVideoPlayer, VideoView, VideoPlayer} from "expo-video";
import {Directory, File, FileMode, Paths} from "expo-file-system";
import {catalogueEndpoint, details, discoverRoute, Film, image, mergeQueue, tmdb} from "./model";

import {colors, copy, Copy, demoFilm, Language, requestError, trailerFor} from "./presentation";
import {styles} from "./styles";
import {readLanguage, saveLanguage} from "./languagePreference";
import {libraryCopy, categories, services} from "./libraryCopy";
import {movieOffer, movieResults, rankMovies, searchLocal, searchMovies} from "./catalogue";
import {
  activeProfile, backupLimit, classifyFilm, createProfile, criteriaFrom, excludedFilms, exportBackup, importBackup, initialProfiles,
  IncorrectPin, selectProfile, setFavorite, setProfilePin, undoClassification, updateProfile, updateProfileHistory, type Criteria, type History, type Profile, type ProfileStore,
} from "./profiles";
import {loadProfiles, saveProfiles} from "./profileStorage";
import {createPin, validPin} from "./profilePin";

const tv = Platform.isTV;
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

function Signature(){
  return <View style={styles.signature}>
    <LocalImage source={mark} fadeDuration={0} style={styles.mark} tintColor={tv?colors.ice:colors.slate} accessible={false} />
    <Text style={styles.brand}>Cineligia</Text>
  </View>;
}

function Action({label, onPress, primary=false, preferred=false, focusable=true, disabled=false, selected}: {
  label:string;onPress:()=>void;primary?:boolean;preferred?:boolean;focusable?:boolean;disabled?:boolean;selected?:boolean;
}) {
  const [focused,setFocused] = useState(false);
  return <Pressable accessibilityRole="button" accessibilityLabel={label} accessibilityState={{disabled,selected}} disabled={disabled}
    hasTVPreferredFocus={preferred} focusable={focusable && !disabled}
    onFocus={()=>setFocused(true)} onBlur={()=>setFocused(false)} onPress={onPress}
    style={({pressed})=>[styles.button,(primary || selected) && styles.primary,focused && styles.focus,pressed && styles.pressed]}>
    <Text style={[styles.buttonText,(primary || selected) && styles.primaryText,focused && styles.focusText,disabled && styles.disabledText]}>{label}</Text>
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
  const m=libraryCopy[lang];
  const {width,fontScale}=useWindowDimensions();
  const tablet=!tv && width>=720 && width/fontScale>=620;
  const [panel,setPanel]=useState<"about"|"search"|"favorites"|"profiles">();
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
  const [profileReady,setProfileReady]=useState(false);
  const [pinForm,setPinForm]=useState<{kind:"unlock"; target:Profile}|{kind:"edit"; target:Profile}>();
  const [pin,setPin]=useState("");
  const [newPin,setNewPin]=useState("");
  const [confirmPin,setConfirmPin]=useState("");
  const [pinField,setPinField]=useState<"current"|"new"|"confirm">("current");
  const [pinBusy,setPinBusy]=useState(false);
  const [criteria,setCriteria]=useState<Criteria>(profile.criteria);
  const [numberFilters,setNumberFilters]=useState({runtime:"0",minYear:"0",maxYear:"0"});
  const [backupPreview,setBackupPreview]=useState<{owner:string; data:ReturnType<typeof importBackup>}>();
  const backupPicker=useRef(0);
  const [exported,setExported]=useState("");
  const [opinion,setOpinion]=useState<boolean>();
  const [offers,setOffers]=useState<Awaited<ReturnType<typeof movieOffer>>>();
  const [checkingOffer,setCheckingOffer]=useState(false);
  const offerRequest=useRef<AbortController | undefined>(undefined);
  const [queue,setQueue]=useState(demo.slice(0,6));
  const [live,setLive]=useState(false);
  const [settings,setSettings]=useState(false);
  const [video,setVideo]=useState(false);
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
      setProfileName("");setExported("");setBackupPreview(undefined);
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
          const response=await tmdb(endpoint,discoverRoute(profile.criteria,catalogueLanguage.current)+`&page=${page}`,controller.signal);
          if(controller.signal.aborted)return;
          cataloguePage.current.next++;
          const films=movieResults(response.results).filter(f=>!excluded.has(f.id) && !touched.current.has(f.id));
          films.forEach(f=>touched.current.add(f.id));
          candidates.current.push(...rankMovies(films,profile.history));
        }
        const upcoming=candidates.current.splice(0,missing).filter(item=>!excluded.has(item.id));
        const cards=await Promise.all(upcoming.map(f=>details(endpoint,f,controller.signal,catalogueLanguage.current).catch(()=>f)));
        if(controller.signal.aborted)return;
        for(const card of cards) {
          const url=image(card.backdrop_path) || image(card.poster_path,"w500");
          if(url)void Image.prefetch(url,"memory").catch(()=>false);
        }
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
      const route=discoverRoute(profile.criteria,lang);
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
      for(const card of cards)for(const url of [image(card.backdrop_path)||image(card.poster_path,"w500")])
        if(url)void Image.prefetch(url,"memory").catch(()=>false);
    }catch(e){if(!controller.signal.aborted)notify(c=>requestError(e,c),fromSettings?"catalogue":"film");}
    finally{if(!controller.signal.aborted)setBusy(false);}
  }

  useEffect(()=>{
    if(profileReady && endpoint)void loadCatalogue();
  },[profileReady,profile.id,profile.criteria,lang]);

  function next(){
    if(selectedFilm){searchRequest.current?.abort();setSelectedFilm(undefined);return;}
    if(Date.now()-lastMove.current<160)return;
    lastMove.current=Date.now();
    if(queue.length===1){
      if(live && (candidates.current.length || cataloguePage.current.next<=cataloguePage.current.last))
        setQueue(current=>[...current]);
      else notify(c=>c.end);
      return;
    }
    setQueue(current=>current.length>1?current.slice(1):current);
  }
  async function openStreaming(){
    if(!realFilm){
      if(film.id!==demoOffset+1)return;
      try{await Linking.openURL("https://peach.blender.org/download/");}
      catch{notify(c=>c.failed);}
      return;
    }
    if(!endpoint || checkingOffer)return;
    const controller=new AbortController();
    offerRequest.current?.abort();
    offerRequest.current=controller;
    setCheckingOffer(true);
    try{
      setNotice(undefined);
      const offer=await movieOffer(endpoint,film.id,profile.criteria.region,controller.signal);
      if(!controller.signal.aborted){
        setOffers(offer);
        if(!offer)notify(()=>m.noOffer);
      }
    }catch(e){if(!controller.signal.aborted)notify(c=>requestError(e,c));}
    finally{if(!controller.signal.aborted)setCheckingOffer(false);}
  }

  async function runSearch(){
    const term=query.trim();
    if(!term || searching)return;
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
    if(!hydrated)return;
    setOpinion(undefined);
    setClassification(kind);
  }
  const trailer=trailerFor(realFilm?film:{...film,id:film.id-demoOffset},realFilm);
  function playTrailer(){
    if(trailer?.type==="local")setVideo(true);
    if(trailer?.type==="youtube")void Linking.openURL(trailer.url).catch(()=>notify(()=>m.trailerUnavailable));
  }
  useEffect(()=>{
    if(!profileReady || !tv || Platform.OS!=="android")return;
    const listener=DeviceEventEmitter.addListener("cinechoixMediaKey",()=>{
      if(!settings && !video && !classification && !offers)playTrailer();
    });
    return ()=>listener.remove();
  },[profileReady,settings,video,classification,film.id,film.trailer,offers]);
  useTVEventHandler(event=>{
    if(!profileReady || !tv || settings || video || classification || offers || event.eventKeyAction===0)return;
    const now=Date.now();
    if(lastShortcut.current.type===event.eventType && now-lastShortcut.current.at<250)return;
    lastShortcut.current={type:event.eventType,at:now};
    switch(event.eventType){
      case "up":setSettings(true);break;
      case "down":next();break;
      case "left":openClassification("seen");break;
      case "right":openClassification("rejected");break;
      case "playPause":if(Platform.OS!=="android")playTrailer();break;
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
    if(nextPanel==="profiles"){
      setCriteria(profile.criteria);
      setNumberFilters({runtime:String(profile.criteria.runtime),minYear:String(profile.criteria.minYear),maxYear:String(profile.criteria.maxYear)});
    }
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
  function saveCriteria(){
    try{
      const values=Object.fromEntries(Object.entries(numberFilters).map(([key,value])=>[key,Number(value)]));
      const checked=criteriaFrom({...criteria,...values,region:criteria.region.trim().toUpperCase()});
      changeStore(current=>updateProfile(current,profile.id,{criteria:checked}),()=>{
        setCriteria(checked);resetDiscovery();notify(()=>m.saved,"criteria");
      });
    }catch{notify(()=>m.badCriteria,"criteria");}
  }
  function setChoice(key:"providers"|"genres",value:number,aliases:readonly number[]=[]){
    const group=[value,...aliases];
    setCriteria(current=>({...current,[key]:current[key].some(id=>group.includes(id))?
      current[key].filter(id=>!group.includes(id)):[...current[key],value]}));
  }
  function changeLanguage(){
    const language=lang==="fr"?"en":"fr";
    setLang(language);
    try{saveLanguage(language);setNotice(undefined);}
    catch{notify(c=>c.unsavedLanguage,"language");}
  }
  const settingsBack=()=>{
    if(pinBusy)return;
    if(pinForm){clearPinForm();return;}
    if(backupPreview){setBackupPreview(undefined);return;}
    if(panel){searchRequest.current?.abort();setSearching(false);setPanel(undefined);}
    else closeSettings();
  };
  const entries=panel==="favorites"?profile.history.entries.filter(entry=>entry.liked).map(entry=>{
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
  if(!profileReady) return <InsetsView style={styles.safe}>
    <ScrollView contentContainerStyle={styles.settingsContent} keyboardShouldPersistTaps="handled">
      <Signature/>
      <Text accessibilityRole="header" style={styles.title}>{m.chooseProfile}</Text>
      {hydrated ? pinFields ?? profileChoices : <Text style={styles.meta}>{loadFailed?m.diskError:m.pending}</Text>}
      {loadFailed && <Action label={m.retry} onPress={hydrate} preferred={tv}/>}
    </ScrollView>
  </InsetsView>;

  return <InsetsView style={styles.safe}>
    <StatusBar barStyle={tv?"light-content":"dark-content"} hidden={tv}/>
    <View style={styles.screen}>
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
    </View>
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
    {video && <Trailer close={()=>setVideo(false)} prepared={preload?prepared:undefined} t={t}/>}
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
    <Modal visible={settings} onRequestClose={settingsBack}>
      <InsetsView style={styles.safe}>
        {panel==="about"?<ScrollView key="about" contentContainerStyle={styles.settingsContent}>
          <Text accessibilityRole="header" style={styles.title}>{t.about}</Text>
          <Signature/><Text style={styles.studio}>{t.studio}</Text>
          <Text style={styles.overview}>{t.slogan}</Text>
          <View style={styles.section}>
            <Text accessibilityRole="header" style={styles.sectionTitle}>{t.data}</Text>
            <Image source={require("./assets/brand/tmdb.png")} style={{width:120,height:16}} contentFit="contain"
              accessible accessibilityLabel="TMDB"/>
            <Text style={styles.overview}>{t.tmdbCredit}</Text>
            <Text style={styles.overview}>{m.source}</Text>
            <Text style={styles.overview}>{m.externalVideoInfo}</Text>
            <Text accessibilityRole="header" style={styles.sectionTitle}>{t.videoCredit}</Text>
            <Text style={styles.overview}>{t.blenderCredit}</Text>
          </View>
          <Action label={t.backSettings} onPress={settingsBack} preferred={tv} primary/>
        </ScrollView>:panel==="search" || panel==="favorites"?<FlatList key={panel} contentContainerStyle={styles.settingsContent} keyboardShouldPersistTaps="handled"
          data={entries ?? []} keyExtractor={item=>String(item.id)}
          renderItem={({item})=><Action label={[item.title,item.release_date?.slice(0,4)].filter(Boolean).join(" · ")}
            onPress={()=>void showFilm(item)}/>}
          ListHeaderComponent={<View style={styles.section}>
          <Text accessibilityRole="header" style={styles.title}>{m[panel]}</Text>
          <Action label={t.backSettings} onPress={settingsBack} preferred={tv} primary/>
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
          {pinFields ?? <>
          <Action label={m.managePin} onPress={()=>{
            clearPinForm();setPinField(profile.pin?"current":"new");setPinForm({kind:"edit",target:profile});
          }}/>
          {feedback("pin")}
          {profileChoices}
          <View style={styles.section}>
            <Text accessibilityRole="header" style={styles.sectionTitle}>{m.criteria}</Text>
            <Text style={styles.meta}>{m.region}</Text>
            <TextInput style={styles.input} accessibilityLabel={m.region} value={criteria.region} autoCapitalize="characters"
              maxLength={2} onChangeText={region=>setCriteria(current=>({...current,region}))}/>
            {(["runtime","minYear","maxYear"] as const).map(key=><View key={key}>
              <Text style={styles.meta}>{m[key]}</Text>
              <TextInput style={styles.input} accessibilityLabel={m[key]} keyboardType="number-pad" maxLength={4}
                value={numberFilters[key]} onChangeText={value=>setNumberFilters(current=>({...current,[key]:value}))}/>
            </View>)}
            <Text style={styles.meta}>{m.platforms}</Text>
            <View style={styles.actions}>{services.map(([id,name,...aliases])=><Action key={id} label={name}
              selected={criteria.providers.some(value=>value===id || aliases.some(alias=>alias===value))}
              onPress={()=>setChoice("providers",id,aliases)}/>)}</View>
            <Text style={styles.meta}>{m.genres}</Text>
            <View style={styles.actions}>{categories.map(([id,fr,en])=><Action key={id} label={lang==="fr"?fr:en}
              selected={criteria.genres.includes(id)} onPress={()=>setChoice("genres",id)}/>)}</View>
            <Action label={m.save} onPress={saveCriteria}/>
            {feedback("criteria")}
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
            <Action label={lang==="fr"?"English":"Français"} onPress={changeLanguage}/>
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
            <Text style={styles.overview}>{t.legacyInfo}</Text>
            <TextInput value={json} onChangeText={setJson} multiline autoCorrect={false} autoCapitalize="none" accessibilityLabel={t.json}
              placeholder={t.paste} placeholderTextColor={tv?colors.ice:colors.slate} style={styles.input}/>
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
          </View>

        </ScrollView>}
      </InsetsView>
    </Modal>
  </InsetsView>;
}
