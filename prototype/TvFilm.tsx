import {useEffect, useRef, useState, type ReactNode} from "react";
import {Image} from "expo-image";
import {ScrollView, StyleSheet, Text, useTVEventHandler, useWindowDimensions, View} from "react-native";
import {categories, libraryCopy} from "./libraryCopy";
import {image, type Film} from "./model";
import {colors, copy, type Language} from "./presentation";

const accent = "#F3CB80";
const muted = "#B9C6D6";
const gaugeSize = 54;
const overviewLineHeight = 23;

function Rating({film,lang}: {film:Film;lang:Language}) {
  const score = film.vote_average;
  const rated = Number.isFinite(score) && score>=0 && score<=10 &&
    (film.vote_count===undefined ? score>0 : film.vote_count>0);
  const degrees = rated ? score*36 : 0;
  const value = rated ? score.toFixed(1).replace(".",lang==="fr"?",":".") : "—";
  const source = lang==="fr" ? "Spectateurs TMDB" : "TMDB audience";
  const votes = film.vote_count ? ` · ${film.vote_count} ${lang==="fr" ? "votes" : "ratings"}` : "";
  return <View accessible accessibilityLabel={`${source} · ${value}${rated ? " / 10"+votes : ""}`} style={s.gauge}>
    <View style={s.rightHalf}>
      <View style={[s.arc,{right:0,transform:[{rotate:`${45+Math.min(180,degrees)-180}deg`}]}]}/>
    </View>
    {degrees>180 && <View style={s.leftHalf}>
      <View style={[s.arc,{left:0,transform:[{rotate:`${45+degrees-180}deg`}]}]}/>
    </View>}
    <Text style={s.score}>{value}</Text>
  </View>;
}

function Synopsis({text,active}: {text:string;active:boolean}) {
  const view=useRef<ScrollView>(null);
  const position=useRef(0);
  const [height,setHeight]=useState(0);
  const [contentHeight,setContentHeight]=useState(0);
  const {fontScale}=useWindowDimensions();
  const lineHeight=overviewLineHeight*fontScale;
  const visibleHeight=Math.floor(height/lineHeight)*lineHeight || height;
  useEffect(()=>{
    const limit=contentHeight-visibleHeight;
    if(!active || !visibleHeight || limit<=0)return;
    let ticker:ReturnType<typeof setInterval>|undefined;
    const timer=setTimeout(()=>{
      ticker=setInterval(()=>{
        position.current=Math.min(position.current+1,limit);
        view.current?.scrollTo({y:position.current,animated:false});
        if(position.current>=limit)clearInterval(ticker);
      },55);
    },15000);
    return ()=>{clearTimeout(timer);clearInterval(ticker);};
  },[active,visibleHeight,contentHeight]);
  return <View style={s.synopsis} onLayout={event=>setHeight(event.nativeEvent.layout.height)}>
    <ScrollView ref={view} style={{height:visibleHeight,flexGrow:0}} focusable={false} scrollEnabled={false}
      onContentSizeChange={(_,value)=>setContentHeight(value)}>
      <Text style={s.overview}>{text}</Text>
    </ScrollView>
  </View>;
}

export function TvSynopsis({text,lang}:{text:string;lang:Language}) {
  const scroll=useRef<ScrollView>(null);
  const offset=useRef(0);
  const [viewport,setViewport]=useState(0);
  const [content,setContent]=useState(0);
  useTVEventHandler(event=>{
    if(event.eventKeyAction===0 || (event.eventType!=="up" && event.eventType!=="down"))return;
    const delta=Math.max(1,viewport-overviewLineHeight)*(event.eventType==="down"?1:-1);
    offset.current=Math.min(Math.max(0,content-viewport),Math.max(0,offset.current+delta));
    scroll.current?.scrollTo({y:offset.current,animated:true});
  });
  return <>
    <ScrollView ref={scroll} style={s.synopsis} focusable={false} scrollEnabled={false}
      onLayout={event=>setViewport(event.nativeEvent.layout.height)}
      onContentSizeChange={(_,height)=>setContent(height)}>
      <Text style={s.overview}>{text}</Text>
    </ScrollView>
    {content>viewport && viewport>0 && <Text style={s.meta}>
      {lang==="fr"?"↑ ↓  Faire défiler":"↑ ↓  Scroll"}
    </Text>}
  </>;
}

export function TvFilm({film, lang, profile, local, reading, logos, noOffer, signature, commands, feedback, hint}: {
  film:Film;lang:Language;profile:string;local:boolean;reading:boolean;
  logos?:{name:string;url?:string}[];noOffer?:string;signature:ReactNode;commands:ReactNode;feedback:ReactNode;hint:string;
}) {
  const t=copy[lang], m=libraryCopy[lang];
  const poster=image(film.poster_path,"w500");
  const backdrop=image(film.backdrop_path,"w1280") || poster;
  const sample=local ? require("./assets/big-buck-bunny.jpg") : undefined;
  const meta=[film.release_date?.slice(0,4),film.runtime ? film.runtime+" min" : "",
    categories.filter(([id])=>film.genre_ids?.includes(id)).map(genre=>genre[lang==="fr"?1:2]).join(", ")].filter(Boolean).join("  ·  ");
  return <View style={s.screen}>
    {(backdrop || sample) && <Image source={backdrop ? {uri:backdrop} : sample} recyclingKey={film.id.toString()}
      accessible={false} cachePolicy="memory" contentFit="cover" style={StyleSheet.absoluteFill}/>}
    <View pointerEvents="none" style={[StyleSheet.absoluteFill,s.scrim]}/>
    <View style={s.header}>{signature}<View style={s.headerRight}>
      <Text style={s.hint} numberOfLines={1}>{hint}</Text>
      <View style={s.profile} accessible accessibilityLabel={profile}>
        <Text style={s.profileName} numberOfLines={1}>{profile}</Text>
        <Text style={s.avatar} accessible={false}>{Array.from(profile)[0]?.toLocaleUpperCase(lang)}</Text>
      </View>
    </View></View>
    <View style={s.card}>
      <View style={s.info}>
        <Text accessibilityRole="header" numberOfLines={2} adjustsFontSizeToFit minimumFontScale={0.75} style={s.title}>{film.title}</Text>
        {film.director && <Text style={s.meta} numberOfLines={1}>{t.director} · {film.director}</Text>}
        {meta && <Text style={s.meta} numberOfLines={2}>{meta}</Text>}
        <View style={s.summaryRow}>
          <Rating film={film} lang={lang}/>
          {noOffer && <Text style={s.meta} numberOfLines={2}>{noOffer}</Text>}
          {!!logos?.length && <View style={s.logos}>
            {logos.slice(0,6).map(({name,url})=>url
              ? <Image key={name} source={{uri:url}} style={s.logo} contentFit="contain" cachePolicy="memory"
                  accessible accessibilityLabel={name}/>
              : <Text key={name} style={[s.meta,s.service]} numberOfLines={1}>{name}</Text>)}
            {logos.length>6 && <Text style={[s.meta,s.service]}>+{logos.length-6}</Text>}
          </View>}
        </View>
        <Synopsis key={film.id} active={reading} text={film.overview || t.noSynopsis}/>
        {local && <Text style={s.credit}>© Blender Foundation · CC BY 3.0</Text>}
        {!!logos?.length && <Text style={s.credit} numberOfLines={1}>{m.source}</Text>}
      </View>
      <View style={s.art}>
        {(poster || sample) && <Image source={poster ? {uri:poster} : sample} cachePolicy="memory"
          accessible={false} contentFit="contain" recyclingKey={film.id.toString()} style={s.poster}/>}
        {!!film.cast?.length && <View style={s.cast}>{film.cast.map(person=>{
          const photo=image(person.profile_path,"w185");
          return <View style={s.actor} key={person.id}>
            <View style={s.portrait}>{photo && <Image source={{uri:photo}} cachePolicy="memory"
              accessible={false} style={StyleSheet.absoluteFill} contentFit="cover"/>}</View>
            <Text style={s.actorName} numberOfLines={2}>{person.name.replace(/ (?=\S+$)/,"\n")}</Text>
          </View>;
        })}</View>}
      </View>
    </View>
    {feedback}
    {commands}
  </View>;
}

export const tvColors={accent, surface:"#172234", ink:colors.paper};
const s=StyleSheet.create({
  screen:{flex:1,backgroundColor:"#101725",paddingHorizontal:40,paddingTop:18,paddingBottom:14,gap:10},
  scrim:{backgroundColor:"#101725CC"},
  header:{flexDirection:"row",alignItems:"center",justifyContent:"space-between"},
  headerRight:{flexDirection:"row",alignItems:"center",gap:14,flexShrink:1},
  hint:{color:muted,fontSize:13,flexShrink:1},
  profile:{flexDirection:"row",alignItems:"center",backgroundColor:"#1B2A3E",borderRadius:21,padding:4,paddingLeft:12,gap:8,maxWidth:200,flexShrink:1},
  profileName:{fontSize:16,color:muted,flexShrink:1},
  avatar:{width:30,height:30,borderRadius:15,textAlign:"center",textAlignVertical:"center",fontWeight:"700",fontSize:15,color:colors.paper,backgroundColor:colors.slate},
  card:{flex:1,flexDirection:"row",gap:24,minHeight:0},
  info:{flex:1,minWidth:0,gap:7,paddingTop:6},
  title:{color:colors.paper,fontSize:35,fontWeight:"800"},
  meta:{color:muted,fontSize:16,flexShrink:1},
  overview:{color:colors.paper,fontSize:17.5,lineHeight:overviewLineHeight,includeFontPadding:false},
  synopsis:{flex:1,minHeight:0},
  credit:{color:muted,fontSize:12},
  summaryRow:{flexDirection:"row",alignItems:"center",gap:8,minHeight:54},
  logos:{flexDirection:"row",alignItems:"center",gap:7,flexShrink:1,flexWrap:"wrap"},
  logo:{width:34,height:34,borderRadius:6},
  service:{maxWidth:110},
  art:{width:"31%",alignItems:"center",gap:7,minHeight:0},
  poster:{flex:1,width:"100%",minHeight:0},
  cast:{flexDirection:"row",alignSelf:"stretch",justifyContent:"center",gap:8},
  actor:{flex:1,minWidth:0,alignItems:"center",gap:3},
  portrait:{height:55,width:"90%",maxWidth:49,borderRadius:7,overflow:"hidden",backgroundColor:"#263349"},
  actorName:{color:muted,textAlign:"center",fontSize:12,minHeight:32},
  gauge:{width:gaugeSize,height:gaugeSize,borderRadius:gaugeSize/2,alignItems:"center",justifyContent:"center",flexShrink:0,
    backgroundColor:"#172234",borderColor:"#33445B",borderWidth:4},
  score:{color:colors.paper,fontSize:17,fontWeight:"700"},
  rightHalf:{position:"absolute",right:-4,top:-4,width:gaugeSize/2,height:gaugeSize,overflow:"hidden"},
  leftHalf:{position:"absolute",left:-4,top:-4,width:gaugeSize/2,height:gaugeSize,overflow:"hidden"},
  arc:{position:"absolute",top:0,width:gaugeSize,height:gaugeSize,borderRadius:gaugeSize/2,borderWidth:4,
    borderLeftColor:"transparent",borderBottomColor:"transparent",borderTopColor:accent,borderRightColor:accent},
});
