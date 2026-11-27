import {useState} from "react";
import {Platform, Text, View} from "react-native";

export const supportsYouTube = !(Platform.OS === "ios" && Platform.isTV);

export function YouTube({id}: {id:string}) {
  const [visible,setVisible]=useState(false);
  if(!supportsYouTube || !/^[A-Za-z0-9_-]{11}$/.test(id))return <Text>Lecteur YouTube indisponible sur cette cible.</Text>;
  const {WebView}=require("react-native-webview") as typeof import("react-native-webview");
  const appId=Platform.isTV?"fr.cinechoix.prototype.tv":"fr.cinechoix.prototype";
  const referrer=`https://${appId}/`;
  return <View style={{flex:1}} onLayout={({nativeEvent:{layout}})=>setVisible(layout.width>=200 && layout.height>=200)}>
    {visible && <WebView
      source={{uri:`https://www.youtube.com/embed/${id}?autoplay=1&playsinline=1`,headers:{Referer:referrer}}}
      allowsInlineMediaPlayback mediaPlaybackRequiresUserAction={false} allowsFullscreenVideo
      accessibilityLabel="Lecteur officiel YouTube" style={{flex:1}}/>}
  </View>;
}
