import {useRef, useState} from "react";
import {Platform, Text, View} from "react-native";

export const supportsYouTube = !(Platform.OS === "ios" && Platform.isTV);

function playerPage(id: string, origin: string) {
  const params = new URLSearchParams({autoplay:"1", playsinline:"1", enablejsapi:"1", origin});
  return `<!doctype html><meta name="viewport" content="width=device-width, initial-scale=1">
    <style>html,body,iframe{margin:0;width:100%;height:100%;border:0;background:black}body{overflow:hidden}</style>
    <iframe id="player" title="YouTube" src="https://www.youtube.com/embed/${id}?${params}"
      allow="autoplay; encrypted-media; fullscreen" allowfullscreen></iframe>
    <script>
      function send(message) { window.ReactNativeWebView.postMessage(message); }
      function onYouTubeIframeAPIReady() {
        new YT.Player("player", {events: {
          onStateChange: (event) => { if (event.data === YT.PlayerState.PLAYING) send("playing"); },
          onAutoplayBlocked: () => send("blocked"),
          onError: (event) => send("error:" + event.data)
        }});
      }
    </script>
    <script src="https://www.youtube.com/iframe_api"></script>`;
}

export function YouTube({id, requestedAt}: {id:string; requestedAt:number}) {
  const [visible,setVisible]=useState(false);
  const [status,setStatus]=useState("En attente du lecteur YouTube");
  const played=useRef(false);
  if(!supportsYouTube || !/^[A-Za-z0-9_-]{11}$/.test(id))return <Text>Lecteur YouTube indisponible sur cette cible.</Text>;
  const {WebView}=require("react-native-webview") as typeof import("react-native-webview");
  const origin=Platform.isTV?"https://fr.cinechoix.prototype.tv":"https://fr.cinechoix.prototype";
  const measuresPlayback=Platform.OS==="android";
  // shortcut: iOS uses the direct embed until the instrumented page is validated on an iPhone.
  const source=measuresPlayback
    ? {html:playerPage(id,origin),baseUrl:origin+"/"}
    : {uri:`https://www.youtube.com/embed/${id}?autoplay=1&playsinline=1`,headers:{Referer:origin+"/"}};
  return <View style={{flex:1}}>
    <View style={{flex:1}} onLayout={({nativeEvent:{layout}})=>setVisible(layout.width>=200 && layout.height>=200)}>
      {visible && <WebView
        source={source}
        onMessage={({nativeEvent:{data}})=>{
          if(played.current)return;
          if(data==="playing"){
            played.current=true;
            setStatus(`YouTube en lecture · ${Math.round(performance.now()-requestedAt)} ms`);
          }else if(data==="blocked"){
            setStatus("Lecture automatique refusée par le lecteur YouTube");
          }else if(/^error:\d{1,3}$/.test(data)){
            setStatus(`Erreur du lecteur YouTube · ${data.slice(6)}`);
          }
        }}
        allowsInlineMediaPlayback mediaPlaybackRequiresUserAction={false} allowsFullscreenVideo
        accessibilityLabel="Lecteur officiel YouTube" style={{flex:1}}/>}
    </View>
    {measuresPlayback && <Text style={{color:"#aebacb",paddingVertical:4}}>{status}</Text>}
  </View>;
}
