import {useEffect, useMemo, useRef, useState, type ReactNode} from "react";
import {DeviceEventEmitter, Text, TVFocusGuideView, useTVEventHandler, View} from "react-native";
import type {WebView as WebViewHandle} from "react-native-webview";
import {colors, copy, type Language} from "./presentation";

const origin = "https://fr.cinechoix.prototype.tv";

function playerPage(id: string) {
  const params = new URLSearchParams({autoplay:"1", controls:"0", playsinline:"1", enablejsapi:"1", origin});
  return `<!doctype html><meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="referrer" content="strict-origin-when-cross-origin">
    <style>html,body,iframe{margin:0;width:100%;height:100%;border:0;background:black}body{overflow:hidden}</style>
    <iframe id="player" title="YouTube" src="https://www.youtube.com/embed/${id}?${params}"
      allow="autoplay; encrypted-media; fullscreen" allowfullscreen></iframe>
    <script>
      function send(message) { window.ReactNativeWebView.postMessage(message); }
      function onYouTubeIframeAPIReady() {
        const player = new YT.Player("player", {events: {
          onReady: ({target}) => {
            send("ready");
            const state = target.getPlayerState();
            if (state === YT.PlayerState.UNSTARTED || state === YT.PlayerState.CUED) target.playVideo();
          },
          onStateChange: ({data}) => {
            if (data === YT.PlayerState.PLAYING) send("playing");
            if (data === YT.PlayerState.PAUSED) send("paused");
            if (data === YT.PlayerState.ENDED) send("ended");
          },
          onAutoplayBlocked: () => send("blocked"),
          onError: () => send("error")
        }});
        window.playTrailer = () => player.playVideo();
        window.pauseTrailer = () => player.pauseVideo();
        window.toggleTrailer = () => player.getPlayerState() === YT.PlayerState.PLAYING
          ? window.pauseTrailer() : window.playTrailer();
      }
    </script>
    <script src="https://www.youtube.com/iframe_api"></script>`;
}

const messages = {
  fr:{loading:"Chargement de la bande-annonce…", blocked:"Le démarrage automatique a été refusé. Essayez Lecture.",
    slow:"Le démarrage prend plus de temps que prévu.",
    error:"Bande-annonce indisponible dans le lecteur intégré."},
  en:{loading:"Loading trailer…", blocked:"Autoplay was blocked. Try Play.",
    slow:"The trailer is taking longer than expected to start.",
    error:"The trailer is unavailable in the embedded player."},
};

export function YouTube({id, lang, close, fallback, commands}: {
  id:string; lang:Language; close:()=>void; fallback:ReactNode;
  commands:(toggle:(()=>void)|undefined,playing:boolean)=>ReactNode;
}) {
  const {WebView} = require("react-native-webview") as typeof import("react-native-webview");
  const valid = /^[A-Za-z0-9_-]{11}$/.test(id);
  const source = useMemo(() => ({html:valid ? playerPage(id) : "",baseUrl:origin+"/"}),[id,valid]);
  const view=useRef<WebViewHandle>(null);
  const bar=useRef<React.ElementRef<typeof TVFocusGuideView>>(null);
  const [visible,setVisible] = useState(false);
  const [status,setStatus] = useState<"loading"|"ready"|"playing"|"paused"|"blocked"|"error">(valid ? "loading" : "error");
  const [slow,setSlow] = useState(false);
  const toggle=status==="loading" || status==="error" ? undefined :
    ()=>view.current?.injectJavaScript("window.toggleTrailer?.();true;");
  useTVEventHandler(event=>{
    if(event.eventType==="playPause" && event.eventKeyAction===1)toggle?.();
    if(event.eventType==="down" && event.eventKeyAction===1)bar.current?.requestTVFocus();
  });
  useEffect(()=>{
    const listener=DeviceEventEmitter.addListener("cinechoixMediaKey",(key?:string)=>{
      if(key==="play" || key==="pause")
        view.current?.injectJavaScript(key==="play" ? "window.playTrailer?.();true;" : "window.pauseTrailer?.();true;");
    });
    return ()=>listener.remove();
  },[]);
  useEffect(() => {
    if (!visible || (status !== "loading" && status !== "ready")) return;
    const timeout = setTimeout(() => setSlow(true),15000);
    return () => clearTimeout(timeout);
  },[status,visible]);
  const message=status==="blocked" ? messages[lang].blocked :
    slow && (status==="loading" || status==="ready") ? messages[lang].slow : undefined;
  return <View style={{flex:1}}>
    <View style={{flex:1,backgroundColor:"black"}} onLayout={({nativeEvent:{layout}})=>setVisible(layout.width>=200 && layout.height>=200)}>
      {visible && valid && status!=="error" && <WebView ref={view} source={source}
        accessibilityLabel={status==="playing" ? `YouTube · ${copy[lang].playing}` :
          status==="loading" || status==="ready" ? messages[lang].loading : "YouTube"}
        onMessage={({nativeEvent:{data}})=>{
          if (data==="ended") close();
          else if (data==="ready") setStatus(previous=>previous==="loading" ? "ready" : previous);
          else if (data==="playing" || data==="paused" || data==="blocked" || data==="error") setStatus(data);
        }}
        onError={()=>setStatus("error")} onHttpError={()=>setStatus("error")}
        allowsInlineMediaPlayback mediaPlaybackRequiresUserAction={false} allowsFullscreenVideo
        style={{flex:1,backgroundColor:"black"}}/>}
      {status==="error" && <View style={{flex:1,alignItems:"center",justifyContent:"center",gap:14}}>
        <Text accessibilityLiveRegion="polite" style={{color:colors.paper,fontSize:20}}>{messages[lang].error}</Text>
        {valid && fallback}
      </View>}
    </View>
    {message && <View style={{flexDirection:"row",alignItems:"center",justifyContent:"center",gap:14}}>
      <Text accessibilityLiveRegion="polite" style={{color:colors.ice}}>{message}</Text>
      {fallback}
    </View>}
    <TVFocusGuideView ref={bar} autoFocus trapFocusLeft trapFocusRight>
      {commands(toggle,status==="playing")}
    </TVFocusGuideView>
  </View>;
}
