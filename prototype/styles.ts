import {Platform, StyleSheet} from "react-native";
import {colors} from "./presentation";

const tv=Platform.isTV;
const {night,paper,ice,slate}=colors;
const ink=tv?paper:night;
const secondary=tv?ice:slate;
const surface=tv?night:paper;

export const styles=StyleSheet.create({
  safe:{flex:1,backgroundColor:surface},
  screen:{flex:1,paddingHorizontal:tv?36:20,paddingVertical:tv?23:8,gap:tv?14:10},
  header:{flexDirection:"row",alignItems:"center",justifyContent:"space-between",flexWrap:"wrap",gap:8},
  signature:{flexDirection:"row",alignItems:"center",gap:8},
  mark:{width:tv?36:29,height:tv?36:29},
  brand:{color:ink,fontSize:tv?31:25,letterSpacing:-1.1,fontWeight:"700"},
  studio:{color:secondary,fontSize:tv?17:14},
  card:{flex:1,flexDirection:"row",alignItems:"center",gap:24,minHeight:0},
  info:{flex:1,gap:tv?8:6,minWidth:0},
  title:{color:ink,fontSize:tv?41:34,fontWeight:"700",letterSpacing:-1.1},
  sectionTitle:{color:ink,fontSize:tv?26:22,fontWeight:"700",marginTop:6},
  meta:{color:secondary,fontSize:tv?16:15},
  metadata:{flexDirection:"row",alignItems:"center",flexWrap:"wrap",gap:10},
  rating:{color:ink,fontSize:tv?17:16,fontWeight:"700"},
  overview:{color:ink,fontSize:tv?20:17},
  poster:{width:"49%",height:"96%",borderTopLeftRadius:12,borderBottomLeftRadius:12,borderTopRightRadius:6,borderBottomRightRadius:6,overflow:"hidden"},
  mobilePoster:{width:"100%",aspectRatio:2,borderTopLeftRadius:18,borderTopRightRadius:18,borderBottomLeftRadius:3,borderBottomRightRadius:3,overflow:"hidden"},
  tabletPoster:{flex:1,aspectRatio:1.2,borderRadius:16,overflow:"hidden"},
  mobileCard:{gap:14,paddingBottom:20,flexGrow:1},
  tabletCard:{flexDirection:"row",alignItems:"flex-start",gap:24},
  tabletCopy:{flex:1,gap:16},
  actions:{flexDirection:"row",flexWrap:"wrap",alignItems:"center",gap:8},
  toolbar:{borderTopWidth:1,borderTopColor:slate,paddingTop:12,gap:10},
  mobileActions:{alignItems:"stretch"},
  button:{borderRadius:24,borderWidth:2,borderColor:secondary,minHeight:48,paddingVertical:7,paddingHorizontal:14,justifyContent:"center",alignItems:"center",maxWidth:"100%"},
  buttonText:{fontWeight:"600",fontSize:tv?16:16,color:ink,textAlign:"center"},
  primary:{backgroundColor:tv?ice:slate,borderColor:tv?ice:slate},
  primaryText:{color:tv?night:paper},
  focus:{borderColor:surface,outlineColor:secondary,outlineWidth:3,outlineOffset:1,backgroundColor:tv?ice:slate},
  focusText:{color:tv?night:paper},
  disabledText:{textDecorationLine:"line-through",color:secondary},
  pressed:{opacity:0.72},
  input:{color:ink,backgroundColor:tv?"#22374B":"#FFFFFF",borderColor:secondary,borderWidth:1,fontSize:17,minHeight:48,padding:12,borderRadius:10},
  settingsContent:{paddingHorizontal:tv?40:20,paddingVertical:tv?28:16,gap:14,width:"100%",maxWidth:800,alignSelf:"center"},
  section:{borderTopWidth:1,borderTopColor:secondary,paddingTop:8,gap:10,marginTop:4},
  videoPage:{flex:1,backgroundColor:night,padding:tv?22:12,gap:6},
  videoMeta:{color:ice,fontSize:15},
  video:{flex:1},
  footer:{flexDirection:"row",justifyContent:"space-between",alignItems:"center",gap:12,flexWrap:"wrap"},
});
