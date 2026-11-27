import {useEffect, useRef, useState} from "react";
import * as ReactNative from "react-native";
import {DeviceEventEmitter, Linking, Modal, Platform, Pressable, ScrollView, StyleSheet, Text, TextInput, View} from "react-native";
import {useEvent} from "expo";
import {Image} from "expo-image";
import {useVideoPlayer, VideoView, VideoPlayer} from "expo-video";
import {YouTube, supportsYouTube} from "./YouTube";
import {openApplication} from "expo-intent-launcher";
import {details, discoverRoute, driveDeviceCode, driveProbe, Film, image, mergeQueue, restoreBackup, tmdb} from "./model";

const tv = Platform.isTV;
const {useTVEventHandler}=ReactNative as typeof ReactNative & {
  useTVEventHandler: (handler: (event: {eventType:string;eventKeyAction?:number})=>void)=>void;
};
const accent = "#f0cc83";
const trailerSource = require("./assets/big-buck-bunny-trailer.mp4");
const demo: Film[] = [
  {id:1,title:"Big Buck Bunny",release_date:"2008-01-01",runtime:10,director:"Sacha Goedegebure",vote_average:7.5,
    backdrop_path:"",overview:"Un lapin géant et paisible se retrouve aux prises avec trois rongeurs malicieux."},
  ...["La ville après minuit","Le dernier départ","Un été en montagne","Les chemins de traverse","Le grand large","Un retour inattendu",
    ...Array.from({length:54}, (_, index) => `Film de test ${index+8}`)].map((title,index) => ({
    id:index+2,title,release_date:"2024-01-01",vote_average:7.2,overview:"Fiche fictive pour vérifier le passage au film suivant."
  }))
];

function Action({label, onPress, primary=false, preferred=false, focusable=true}: {
  label:string;onPress:()=>void;primary?:boolean;preferred?:boolean;focusable?:boolean;
}) {
  const [focused,setFocused] = useState(false);
  return <Pressable accessibilityRole="button" accessibilityLabel={label} hasTVPreferredFocus={preferred} focusable={focusable}
    onFocus={()=>setFocused(true)} onBlur={()=>setFocused(false)} onPress={onPress}
    style={({pressed})=>[styles.button,primary && styles.primary,focused && styles.focus,focused && primary && styles.primaryFocus,pressed && styles.pressed]}>
    <Text style={[styles.buttonText,primary && styles.darkText]}>{label}</Text>
  </Pressable>;
}

function Trailer({close,prepared}: {close:()=>void;prepared?:VideoPlayer}) {
  const started=useRef(performance.now());
  const [firstFrame,setFirstFrame]=useState<number>();
  const coldPlayer=useVideoPlayer(prepared?null:trailerSource);
  const player=prepared??coldPlayer;
  useEffect(()=>{
    player.currentTime=0;player.play();
    if(prepared)return ()=>{try{prepared.pause();}catch{ /* Native player may already be released during shutdown. */ }};
  },[player,prepared]);
  const {status,error}=useEvent(player,"statusChange",{status:player.status});
  const {isPlaying}=useEvent(player,"playingChange",{isPlaying:player.playing});
  return <Modal visible onRequestClose={close}>
    <View style={styles.videoPage}>
      <VideoView player={player} style={styles.video} nativeControls contentFit="contain" onFirstFrameRender={()=>setFirstFrame(value=>value??Math.round(performance.now()-started.current))}/>
      <Text style={styles.meta}>{status==="error"?error?.message:isPlaying?"Vidéo en cours":"© 2008 Blender Foundation · Big Buck Bunny · CC BY 3.0"}</Text>
      {firstFrame!==undefined && <Text style={styles.meta}>Premier rendu vidéo : {firstFrame} ms · {prepared?"préchargé":"à la demande"}</Text>}
      <Action label="Retour à la fiche" onPress={close} preferred={tv}/>
    </View>
  </Modal>;
}

function PreparedPlayer({onReady}: {onReady:(player:VideoPlayer|undefined)=>void}) {
  const player=useVideoPlayer(trailerSource);
  useEffect(()=>{onReady(player);return ()=>onReady(undefined);},[player,onReady]);
  return null;
}

export default function App(){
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
  const [message,setMessage]=useState("");
  const [json,setJson]=useState("");
  const [googleClient,setGoogleClient]=useState("");
  const [driveToken,setDriveToken]=useState("");
  const [busy,setBusy]=useState(false);
  const candidates=useRef<Film[]>(demo.slice(6));
  const loading=useRef(false);
  const touched=useRef(new Set(demo.slice(0,6).map(f=>f.id)));
  const request=useRef<AbortController|null>(null);
  const lastMove=useRef(0);
  const film=queue[0];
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
      const card=await details(token,f,controller.signal).catch(()=>f);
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
    setBusy(true);setMessage("Chargement du catalogue…");
    try{
      const response=await tmdb(key,discoverRoute(backup),controller.signal);
      const films=(response.results as Film[]).filter(f=>Number.isInteger(f.id)&&typeof f.title==="string"&&!backup?.excluded.has(f.id));
      if(!films.length)throw new Error("Aucun film trouvé");
      const cards=await Promise.all(films.slice(0,6).map(f=>details(key,f,controller.signal).catch(()=>f)));
      if(controller.signal.aborted)return;
      candidates.current=films.slice(6);
      touched.current=new Set(cards.map(f=>f.id));
      setToken(key);setLive(true);setQueue(cards);setSettings(false);setMessage("Catalogue TMDB · non approuvé ni certifié par TMDB");
      for(const card of cards)for(const url of [image(card.poster_path,"w342"),image(card.backdrop_path)])if(url)void Image.prefetch(url).catch(()=>false);
    }catch(e){if(!controller.signal.aborted)setMessage(String(e));}
    finally{if(!controller.signal.aborted)setBusy(false);}
  }

  function next(){
    if(Date.now()-lastMove.current<160)return;
    lastMove.current=Date.now();
    if(queue.length===1){setMessage("File épuisée pour ce lot.");return;}
    setQueue(current=>current.length>1?current.slice(1):current);
  }
  async function openStreaming(){
    try{
      if(Platform.OS==="android"){
        openApplication(tv?"com.netflix.ninja":"com.netflix.mediaclient");
      }else{await Linking.openURL("https://www.netflix.com/browse");}
      setMessage("Ouverture de Netflix demandée.");
    }catch{
      try{await Linking.openURL("https://www.netflix.com/browse");}
      catch{setMessage("Netflix ne peut pas être ouvert sur cet appareil.");}
    }
  }
  function openYouTube(id:string){setYouTube({id,requestedAt:performance.now()});}
  function playTrailer(){
    if(!live && film.id===1){setVideo(true);return;}
    if(film.trailer && supportsYouTube)openYouTube(film.trailer);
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
  const poster=image(film.poster_path,"w342");
  const demoArtwork=!live && film.id===1?require("./assets/big-buck-bunny.jpg"):null;
  const backdropSource=backdrop?{uri:backdrop}:demoArtwork;
  const posterSource=poster?{uri:poster}:demoArtwork;
  const actions=<View style={[styles.actions,!tv && styles.mobileActions]}>
    <Action focusable={!tv} label={tv?"←  Déjà vu":"Déjà vu"} onPress={()=>setClassification("seen")}/>
    {tv && <Action focusable={false} label="↑  Réglages" onPress={()=>setSettings(true)}/>}
    <Action focusable={!tv} label={tv?"↓  Indécis":"Film suivant"} onPress={next}/>
    <Action focusable={!tv} label={tv?"→  Pas intéressé":"Pas intéressé"} onPress={()=>setClassification("rejected")}/>
    <Action label={tv?"OK  Regarder":"Ouvrir Netflix"} onPress={()=>void openStreaming()} primary preferred={tv}/>
    {((!live && film.id===1)||(film.trailer && supportsYouTube)) &&
      <Action focusable={!tv} label="▶  Bande-annonce" onPress={playTrailer}/>}
  </View>;
  const info=<View style={styles.info}>
    <Text accessibilityRole="header" numberOfLines={tv?2:undefined} style={[styles.title,!tv && styles.mobileTitle]}>{film.title}</Text>
    {film.director && <Text style={styles.meta}>Réalisation : {film.director}</Text>}
    <Text style={styles.meta}>{film.release_date?.slice(0,4)}{film.runtime? `  ·  ${film.runtime} min`:""}</Text>
    <View style={styles.rating}><Text style={styles.ratingText}>{film.vote_average?.toFixed(1).replace(".",",")}</Text></View>
    <Text style={[styles.overview,!tv && styles.mobileOverview]} numberOfLines={tv?7:undefined}>{film.overview}</Text>
    {demoArtwork && <Text style={styles.meta}>© 2008 Blender Foundation · CC BY 3.0</Text>}
    <Text style={styles.meta} accessibilityLiveRegion="polite">{queue.length-1} fiche(s) d’avance{message? ` · ${message}`:""}</Text>
  </View>;
  return <View style={[styles.screen,!tv && styles.mobileScreen]}>
    {backdropSource && <Image source={backdropSource} style={StyleSheet.absoluteFill} contentFit="cover"/>}
    {backdropSource && <View style={[StyleSheet.absoluteFill,styles.scrim]}/>}
    <View style={styles.header}><Text style={styles.brand}>▹  CINÉCHOIX</Text>
      {tv?<Text style={styles.profile}>Famille  ●</Text>:<Action label="Réglages" onPress={()=>setSettings(true)}/>}</View>
    {tv?<View style={styles.card}>{info}{posterSource && <Image source={posterSource} style={styles.poster} contentFit="contain"/>}</View>:
      <ScrollView contentContainerStyle={styles.mobileCard}>{posterSource && <Image source={posterSource} style={styles.mobilePoster} contentFit="contain"/>}
        {info}{actions}</ScrollView>}
    {tv && actions}
    {preload && <PreparedPlayer onReady={setPrepared}/>}
    {video && <Trailer close={()=>setVideo(false)} prepared={preload?prepared:undefined}/>}
    {youtube && <Modal visible onRequestClose={()=>setYouTube(null)}>
      <View style={styles.videoPage}><YouTube id={youtube.id} requestedAt={youtube.requestedAt}/>
        <Action label="Retour à la fiche" onPress={()=>setYouTube(null)}/></View>
    </Modal>}
    {classification && <Modal visible onRequestClose={()=>setClassification(null)}>
      <View style={[styles.settings,styles.settingsContent]}>
        <Text style={styles.title}>{classification==="seen"?"Déjà vu":"Pas intéressé"}</Text>
        <Text style={styles.meta}>{film.title}</Text>
        <Action label="Valider" onPress={()=>{setClassification(null);next();}} preferred={tv}/>
        <Action label="Annuler" onPress={()=>setClassification(null)}/>
      </View>
    </Modal>}
    <Modal visible={settings} onRequestClose={()=>setSettings(false)}>
      <ScrollView style={styles.settings} contentContainerStyle={styles.settingsContent}>
        <Text style={styles.title}>Réglages du prototype</Text>
        <Text style={styles.meta}>{tv?"Télévision":"Mobile"} · {Platform.OS}</Text>
        <TextInput value={token} onChangeText={setToken} secureTextEntry autoCapitalize="none"
          accessibilityLabel="Jeton TMDB" placeholder="Jeton de lecture TMDB" placeholderTextColor="#aebacb" style={styles.input}/>
        <Action label={busy?"Relancer TMDB":"Charger les films TMDB"} onPress={()=>void loadCatalogue()}/>
        <TextInput value={json} onChangeText={setJson} multiline accessibilityLabel="Sauvegarde JSON"
          placeholder="Coller une sauvegarde JSON CinéChoix" placeholderTextColor="#aebacb" style={styles.input}/>
        <Action label="Restaurer dans le prototype" onPress={()=>{
          try{
            const b=restoreBackup(json);setBackup(b);setJson("");if(b.token)setToken(b.token);
            setMessage(`Sauvegarde v1 appliquée · ${b.region} · ${b.filmCount} films · ${b.providers.length} plateformes`);
          }
          catch(e){setMessage(String(e));}
        }}/>
        <TextInput value={googleClient} onChangeText={setGoogleClient} autoCapitalize="none"
          accessibilityLabel="Client OAuth TV" placeholder="ID client Google OAuth TV" placeholderTextColor="#aebacb" style={styles.input}/>
        <Action label="Tester le code Google pour TV" onPress={()=>
          void driveDeviceCode(googleClient.trim()).then(code=>setMessage(`Google · ${code.url} · ${code.userCode}`))
            .catch(e=>setMessage(String(e)))}/>
        <TextInput value={driveToken} onChangeText={setDriveToken} secureTextEntry autoCapitalize="none"
          accessibilityLabel="Jeton d’accès Drive temporaire" placeholder="Jeton d’accès Drive temporaire" placeholderTextColor="#aebacb" style={styles.input}/>
        <Action label="Tester la lecture de Google Drive" onPress={()=>{
          const value=driveToken.trim();setDriveToken("");
          if(value)void driveProbe(value).then(count=>setMessage(`Drive · ${count} sauvegarde(s) dans cette page`)).catch(e=>setMessage(String(e)));
        }}/>
        <Action label={preload?"Désactiver le préchargement Blender":"Précharger le clip Blender"} onPress={()=>setPreload(!preload)}/>
        {supportsYouTube && <Action label="Essayer le lecteur officiel YouTube" onPress={()=>{setSettings(false);openYouTube("YE7VzlLtp-4");}}/>}
        <Text style={styles.meta}>{message}</Text>
        <Action label="Retour à la fiche" onPress={()=>setSettings(false)} preferred={tv}/>
      </ScrollView>
    </Modal>
  </View>;
}

const styles=StyleSheet.create({
  screen:{flex:1,backgroundColor:"#101725",padding:36,gap:18},
  mobileScreen:{paddingHorizontal:16,paddingTop:44,paddingBottom:12},
  scrim:{backgroundColor:"#101725d9"},
  header:{flexDirection:"row",justifyContent:"space-between",alignItems:"center"},
  brand:{color:accent,fontSize:23,fontWeight:"800",letterSpacing:3},
  profile:{color:"#aebacb",fontSize:16,backgroundColor:"#1b2638",paddingVertical:10,paddingHorizontal:14,borderRadius:23},
  card:{flex:1,flexDirection:"row",gap:24,alignItems:"center"},
  info:{flexShrink:1,flexGrow:1,gap:10},
  title:{color:"#fff4eb",fontSize:42,fontWeight:"800"},
  meta:{color:"#aebacb",fontSize:15},
  rating:{width:52,height:52,borderRadius:26,borderWidth:4,borderColor:accent,alignItems:"center",justifyContent:"center"},
  ratingText:{color:"#fff4eb",fontSize:18,fontWeight:"700"},
  overview:{color:"#fff4eb",fontSize:22,lineHeight:29},
  mobileTitle:{fontSize:32},
  mobileOverview:{fontSize:17,lineHeight:24},
  poster:{width:"24%",height:"95%",borderRadius:8},
  mobileCard:{gap:18,paddingBottom:18},
  mobilePoster:{width:"100%",height:250},
  actions:{flexDirection:"row",justifyContent:"space-between",alignItems:"center",gap:6,padding:5,
    backgroundColor:"#172234",borderRadius:18,borderColor:"#54627b",borderWidth:1},
  mobileActions:{flexWrap:"wrap",justifyContent:"flex-start"},
  button:{borderRadius:18,borderWidth:2,borderColor:"transparent",paddingHorizontal:12,paddingVertical:8},
  buttonText:{fontWeight:"600",fontSize:15,color:"#fff4eb"},
  primary:{backgroundColor:accent},
  darkText:{color:"#101725"},
  primaryFocus:{backgroundColor:accent,borderColor:"#fff4eb"},
  focus:{borderColor:accent,backgroundColor:"#33435d"},
  pressed:{opacity:.65},
  input:{color:"#fff4eb",backgroundColor:"#202d42",fontSize:17,padding:12,borderRadius:10},
  settings:{flex:1,backgroundColor:"#101725"},
  settingsContent:{padding:28,gap:12},
  videoPage:{flex:1,backgroundColor:"#101725",padding:16,gap:6},
  video:{flex:1}
});
