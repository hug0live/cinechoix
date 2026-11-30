import {createContext, useRef, useState, type ElementRef, type ReactNode, type Ref} from "react";
import {Image} from "expo-image";
import {Pressable, ScrollView, StyleSheet, Text, TVFocusGuideView, View} from "react-native";
import {colors} from "./presentation";
import {tvColors} from "./TvFilm";

export const TvSettingAppearance=createContext(false);

export const platformLogos:Record<number,number>={
  8:require("./assets/platforms/netflix.png"),
  119:require("./assets/platforms/prime.png"),
  381:require("./assets/platforms/canal.png"),
  337:require("./assets/platforms/disney.png"),
  1899:require("./assets/platforms/hbo_max.png"),
  147:require("./assets/platforms/m6.png"),
  531:require("./assets/platforms/paramount.png"),
  350:require("./assets/platforms/apple_tv.png"),
  234:require("./assets/platforms/arte.png"),
  2670:require("./assets/platforms/novo19.png"),
};

export function TvSettingOption({label, selected, preferred, logo, buttonRef, onFocus, onPress}: {
  label:string;selected?:boolean;preferred?:boolean;logo?:number;buttonRef?:Ref<View>;onFocus?:()=>void;onPress:()=>void;
}) {
  const [focused,setFocused]=useState(false);
  return <Pressable ref={buttonRef} accessibilityLabel={label} accessibilityRole={logo?"checkbox":"button"}
    accessibilityState={logo?{checked:selected}:{selected}} hasTVPreferredFocus={preferred}
    onFocus={()=>{setFocused(true);onFocus?.();}} onBlur={()=>setFocused(false)} onPress={onPress}
    style={[s.option,!!logo && s.service,selected && s.selected,focused && s.focus]}>
    {!!logo && <Image source={logo} accessible={false} contentFit="contain" style={s.logo}/>}
    <Text numberOfLines={1} adjustsFontSizeToFit minimumFontScale={0.8} style={[s.optionText,focused && s.focusText]}>{label}</Text>
    {!!logo && <Text accessible={false} style={[s.check,selected && s.checked,focused && s.focusText]}>{selected?"✓":"○"}</Text>}
  </Pressable>;
}

export function TvSettings<Id extends string>({title, entries, active, onSelect, children}: {
  title:string;entries:readonly (readonly [Id,string])[];active:Id;onSelect:(id:Id)=>void;
  children:ReactNode;
}) {
  const detail=useRef<ElementRef<typeof TVFocusGuideView>>(null);
  const initial=useRef(active);
  const menuButtons=useRef(new Map<Id,View>());
  const fromDetail=useRef(false);
  function focusMenu(id:Id) {
    if(fromDetail.current && id!==active){
      menuButtons.current.get(active)?.requestTVFocus();
      return;
    }
    fromDetail.current=false;
    onSelect(id);
  }
  return <View style={s.shell}>
    <TVFocusGuideView trapFocusUp trapFocusDown style={s.menu}>
      <Text accessibilityRole="header" style={s.title}>{title}</Text>
      {entries.map(([id,label])=><TvSettingOption key={id} label={label} selected={id===active}
        preferred={id===initial.current} buttonRef={node=>{
          if(node)menuButtons.current.set(id,node);
          else menuButtons.current.delete(id);
        }} onFocus={()=>focusMenu(id)}
        onPress={()=>{onSelect(id);requestAnimationFrame(()=>detail.current?.requestTVFocus());}}/>)}
    </TVFocusGuideView>
    <TVFocusGuideView ref={detail} trapFocusRight style={s.detail} onFocus={()=>{fromDetail.current=true;}}>
      <ScrollView key={active} contentContainerStyle={s.content} keyboardShouldPersistTaps="handled">
        <Text accessibilityRole="header" style={s.heading}>{entries.find(([id])=>id===active)?.[1]}</Text>
        <TvSettingAppearance.Provider value>{children}</TvSettingAppearance.Provider>
      </ScrollView>
    </TVFocusGuideView>
  </View>;
}

export const tvSettingsStyles=StyleSheet.create({
  actions:{flexDirection:"row",flexWrap:"wrap",alignItems:"center",gap:8},
  button:{minHeight:38,paddingVertical:6,paddingHorizontal:12,borderRadius:7,borderWidth:0,backgroundColor:"#28384E"},
  focus:{backgroundColor:colors.ice,outlineWidth:0},
  selected:{backgroundColor:"#344965"},
  text:{fontSize:16,color:colors.paper,fontWeight:"600"},
  input:{minHeight:38,paddingVertical:5,borderWidth:1,borderColor:"#4B5C73",borderRadius:6},
  grid:{flexDirection:"row",flexWrap:"wrap",gap:8},
  cell:{width:"31.5%"},
  field:{flexDirection:"row",alignItems:"center",justifyContent:"space-between",gap:16},
  value:{width:112},
});

const s=StyleSheet.create({
  shell:{flex:1,flexDirection:"row",backgroundColor:"#131F30"},
  menu:{width:"31%",maxWidth:300,paddingVertical:31,paddingHorizontal:22,gap:7,backgroundColor:"#18263A"},
  title:{color:colors.paper,fontSize:29,fontWeight:"700",marginBottom:13},
  detail:{flex:1,minWidth:0},
  content:{paddingTop:31,paddingBottom:28,paddingHorizontal:32,gap:10},
  heading:{color:colors.paper,fontSize:32,fontWeight:"700",marginBottom:7},
  option:{minHeight:42,flexDirection:"row",alignItems:"center",gap:8,borderRadius:7,paddingVertical:7,paddingHorizontal:10},
  service:{backgroundColor:"#25354B",minHeight:47},
  selected:{backgroundColor:"#344965"},
  focus:{backgroundColor:colors.ice},
  focusText:{color:"#101725"},
  optionText:{flex:1,color:colors.paper,fontSize:16,fontWeight:"600"},
  logo:{width:29,height:29,borderRadius:4},
  check:{fontSize:17,color:"#A7B4C4",fontWeight:"700"},
  checked:{color:tvColors.accent},
});
