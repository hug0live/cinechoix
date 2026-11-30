import {useState} from "react";
import {Pressable, StyleSheet, Text, View} from "react-native";
import type {Profile} from "./profiles";
import {colors} from "./presentation";

const avatarColors=["#345A75","#68536B","#365D56","#74564B"];

function Tile({label, symbol, color, preferred, disabled, locked, onPress}: {
  label:string;symbol:string;color:string;preferred?:boolean;disabled:boolean;locked?:string;onPress:()=>void;
}) {
  const [focus,setFocus]=useState(false);
  return <Pressable style={s.tile} accessibilityRole="button" accessibilityLabel={label} accessibilityHint={locked}
    hasTVPreferredFocus={preferred} focusable={!disabled} disabled={disabled} onPress={onPress}
    onFocus={()=>setFocus(true)} onBlur={()=>setFocus(false)}>
    <View style={[s.avatar,{backgroundColor:color},focus && s.focus]}>
      <Text style={s.symbol}>{symbol}</Text>
    </View>
    <Text numberOfLines={2} style={[s.name,focus && s.focusName]}>{label}</Text>
    {locked && <Text style={s.locked}>{locked}</Text>}
  </Pressable>;
}

export function TvProfiles({profiles, preferredId, family, add, locked, disabled, choose, create}: {
  profiles:readonly Profile[];preferredId?:string;family:string;add:string;locked:string;disabled:boolean;
  choose:(profile:Profile)=>void;create:()=>void;
}) {
  return <View style={s.tiles}>
    {profiles.map((profile,index)=>{
      const label=profile.id==="default"?family:profile.name;
      return <Tile key={profile.id} label={label} symbol={Array.from(label)[0]?.toLocaleUpperCase() || "?"}
        color={avatarColors[index%avatarColors.length]} preferred={profile.id===preferredId} disabled={disabled}
        locked={profile.pin?locked:undefined} onPress={()=>choose(profile)}/>;
    })}
    <Tile label={add} symbol="+" color="#26344A" disabled={disabled} onPress={create}/>
  </View>;
}

const s=StyleSheet.create({
  tiles:{flexDirection:"row",flexWrap:"wrap",justifyContent:"center",alignItems:"flex-start",columnGap:20,rowGap:16},
  tile:{width:144,minHeight:145,alignItems:"center",paddingHorizontal:6,paddingVertical:9,gap:7},
  avatar:{width:88,height:88,borderRadius:44,borderWidth:3,borderColor:"transparent",alignItems:"center",justifyContent:"center"},
  focus:{borderColor:"#F3CB80",transform:[{scale:1.07}]},
  symbol:{fontSize:37,fontWeight:"700",color:colors.paper},
  name:{fontSize:17,fontWeight:"600",color:colors.paper,textAlign:"center"},
  focusName:{color:"#F3CB80"},
  locked:{fontSize:13,color:colors.ice},
});
