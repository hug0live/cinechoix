package fr.cinechoix;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import com.grack.nanojson.JsonParser;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import javax.net.ssl.HttpsURLConnection;
import org.schabi.newpipe.extractor.*;
import org.schabi.newpipe.extractor.downloader.*;
import org.schabi.newpipe.extractor.localization.Localization;
import org.schabi.newpipe.extractor.search.SearchInfo;
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory;
import org.schabi.newpipe.extractor.services.youtube.extractors.YoutubeStreamInfoItemExtractor;
import org.schabi.newpipe.extractor.stream.*;

final class TrailerStreams extends Downloader {
    private static final Set<String> OFFICIAL=new HashSet<>(Arrays.asList("netflix france","prime video france","canal plus","disney plus fr","warner bros france","sony pictures france","paramount pictures france","universal pictures france","studiocanal","studiocanal france","pathe","gaumont","snd","metropolitan films","apple tv france","france tv"));
    private static final Set<String> EDITORIAL=new HashSet<>(Arrays.asList("UC_i8X3p8oZNaik8X513Zn1Q","UCsb2tMsyW2najK5my0ja9mA","UCKnaP78QPyFXmnqg5tcPlvQ","UCBuiE0UTINUFTZb7VX8pSzw"));
    private static final String YOUTUBE="https://www.youtube.com/";
    private static final List<String> OFFICIAL_PATHS=Arrays.asList("@NetflixFrance","@primevideofr","@canalplus",
        "@DisneyPlusFR","channel/UCZ0o1IeuSSceEixZbSATWtw","channel/UC2I1RkNIDzTCAWB8M7BbAQw",
        "@ParamountPicturesFrance","channel/UChbOoefuXz17nioY3sgvZxQ","@StudiocanalFrance","@Pathe","@Gaumont",
        "@SND","@MetropolitanFilms","@francetv");
    private static final Pattern CHANNEL_DATA=Pattern.compile("(?s)\\bytInitialData\\s*=\\s*(\\{.*?\\})\\s*;\\s*</script>");
    private static final Localization FRENCH=new Localization("fr","FR");
    static {NewPipe.init(new TrailerStreams());}
    static String search(String title,String release,int minimumLanguage)throws Exception{
        String year=releaseYear(release);
        String query=title+(year.isEmpty()?"":" "+year);
        List<InfoItem> trusted=minimumLanguage<3?searchTrustedChannels(title):Collections.emptyList();
        String[] suffixes={" official trailer"," bande annonce VOSTFR"," bande annonce VF"};
        for(int language=3;language>minimumLanguage;language--){
            String key=chooseSearch(trusted,title,release,language-1);
            if(key.isEmpty())key=searchPage(query+suffixes[language-1],title,release,language-1);
            if(!key.isEmpty())return key;
        }
        return "";
    }
    private static List<InfoItem> searchTrustedChannels(String title)throws Exception{
        // shortcut: use the first page of each channel's search and fall back if YouTube changes its markup.
        String query=title.replaceAll("\\s*\\([^()]+\\)","").trim();
        if(query.isEmpty())query=title;
        String encoded=URLEncoder.encode(query,StandardCharsets.UTF_8.name());
        List<String> channels=new ArrayList<>();
        for(String id:EDITORIAL)channels.add("channel/"+id);
        channels.addAll(OFFICIAL_PATHS);
        List<Callable<List<InfoItem>>> requests=new ArrayList<>();
        for(String channel:channels)requests.add(()->{
            String url=YOUTUBE+channel;
            return channelResults(channelPage(url+"/search?hl=fr&query="+encoded),url);
        });
        ExecutorService pool=Executors.newFixedThreadPool(8);
        try{
            List<InfoItem> found=new ArrayList<>();
            for(Future<List<InfoItem>> result:pool.invokeAll(requests,6,TimeUnit.SECONDS)){
                try{found.addAll(result.get());}catch(ExecutionException|CancellationException ignored){}
            }
            return found;
        }finally{pool.shutdownNow();}
    }
    static String channelPage(String url)throws Exception{
        URI next=URI.create(url);
        for(int attempt=0;attempt<4;attempt++){
            String host=next.getHost(),path=next.getPath();
            if(!"https".equals(next.getScheme()) || next.getUserInfo()!=null
                || next.getPort()!=-1 && next.getPort()!=443
                || !(("www.youtube.com".equals(host) && path.endsWith("/search"))
                    || ("consent.youtube.com".equals(host) && "/m".equals(path))))return "";
            Response response=NewPipe.getDownloader().get(next.toString(),FRENCH);
            if(response.responseCode()==200)return response.responseBody();
            if(response.responseCode()<300 || response.responseCode()>=400)return "";
            String location=response.getHeader("Location");
            if(location==null || location.isEmpty())return "";
            next=next.resolve(location);
        }
        return "";
    }
    static List<InfoItem> channelResults(String html,String channelUrl)throws Exception{
        var match=CHANNEL_DATA.matcher(html);
        if(!match.find())return Collections.emptyList();
        JsonObject contents=JsonParser.object().from(match.group(1)).getObject("contents");
        StreamInfoItemsCollector collector=new StreamInfoItemsCollector(ServiceList.YouTube.getServiceId());
        collectChannelVideos(contents,collector);
        List<InfoItem> results=new ArrayList<>();
        for(StreamInfoItem video:collector.getItems()){
            video.setUploaderUrl(channelUrl);
            results.add(video);
        }
        return results;
    }
    private static void collectChannelVideos(Object node,StreamInfoItemsCollector collector){
        if(node instanceof JsonObject){
            JsonObject object=(JsonObject)node;
            if(object.containsKey("videoRenderer")){
                collector.commit(new YoutubeStreamInfoItemExtractor(object.getObject("videoRenderer"),
                    ServiceList.YouTube.getTimeAgoParser(FRENCH)));
            }else for(Object child:object.values())collectChannelVideos(child,collector);
        }else if(node instanceof JsonArray){
            for(Object child:(JsonArray)node)collectChannelVideos(child,collector);
        }
    }
    private static String searchPage(String query,String title,String release,int minimumLanguage)throws Exception{
        SearchInfo result=SearchInfo.getInfo(ServiceList.YouTube,ServiceList.YouTube.getSearchQHFactory()
            .fromQuery(query,Collections.singletonList(YoutubeSearchQueryHandlerFactory.VIDEOS),""));
        // shortcut: rank the first general YouTube result page.
        return chooseSearch(result.getRelatedItems(),title,release,minimumLanguage);
    }
    static String chooseSearch(List<InfoItem> items,String movieTitle,String year){
        return chooseSearch(items,movieTitle,year,0);
    }
    static String chooseSearch(List<InfoItem> items,String movieTitle,String release,int minimumLanguage){
        String year=releaseYear(release);
        LocalDate start=null,end=null;
        if(!year.isEmpty()){
            LocalDate releaseDate=null;
            try{releaseDate=LocalDate.parse(release);}catch(DateTimeParseException ignored){}
            int releaseYear=Integer.parseInt(year);
            start=(releaseDate!=null?releaseDate:LocalDate.of(releaseYear,1,1)).minusYears(2);
            end=(releaseDate!=null?releaseDate:LocalDate.of(releaseYear,12,31)).plusYears(1);
        }
        String wanted=normalize(movieTitle),best="";int bestScore=-1;
        for(InfoItem raw:items){
            if(!(raw instanceof StreamInfoItem))continue;StreamInfoItem item=(StreamInfoItem)raw;
            if(item.getStreamType()!=StreamType.VIDEO_STREAM || item.getDuration()<20 || item.getDuration()>360)continue;
            String name=normalize(item.getName()),padded=" "+name+" ";
            boolean titleMatch=wanted.contains(" ")?padded.contains(" "+wanted+" "):name.equals(wanted) || name.startsWith(wanted+" ");
            if(!titleMatch || !year.isEmpty() && wrongYear(name,year)
                || !(name.contains("bande annonce") || padded.contains(" trailer ") || padded.contains(" teaser "))
                || containsAny(name,"fan","concept","reaction","review","critique","analyse","extrait","clip","making of","interview"))continue;
            if(start!=null){
                var upload=item.getUploadDate();
                if(upload==null){
                    if(!containsAny(name,year))continue;
                }else{
                    LocalDate published=upload.offsetDateTime().toLocalDate();
                    if(published.isBefore(start) || published.isAfter(end))continue;
                }
            }
            String key;
            try{key=ServiceList.YouTube.getStreamLHFactory().getId(item.getUrl());}catch(Exception e){continue;}
            if(!key.matches("[A-Za-z0-9_-]{11}"))continue;
            String uploader=normalize(item.getUploaderName()),url=item.getUploaderUrl()==null?"":item.getUploaderUrl();int tier=0;
            if(EDITORIAL.stream().anyMatch(url::contains))tier=1;
            else if(item.isUploaderVerified() && OFFICIAL.contains(uploader)
                || OFFICIAL_PATHS.stream().anyMatch(path->url.equals(YOUTUBE+path)))tier=2;
            boolean vost=name.contains("vostfr") || name.contains("vost fr") || name.contains("sous titre fr") || name.contains("sous titree fr") || name.contains("sous titres francais");
            boolean vf=padded.contains(" vf ") || name.contains("version francaise") || name.contains("bande annonce francaise");
            int language=vost?2:vf?3:1;if(language<=minimumLanguage)continue;
            int score=language*100+tier*10+(!year.isEmpty() && name.contains(year)?1:0);
            if(score>bestScore){bestScore=score;best=key;}
        }
        return best;
    }
    private static String releaseYear(String release){return release!=null && release.matches("\\d{4}.*")?release.substring(0,4):"";}
    private static String normalize(String value){return java.text.Normalizer.normalize(value==null?"":value,java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+"," ").trim();}
    private static boolean wrongYear(String name,String wanted){java.util.regex.Matcher years=java.util.regex.Pattern.compile("\\b(?:19|20)\\d{2}\\b").matcher(name);while(years.find())if(!years.group().equals(wanted))return true;return false;}
    private static boolean containsAny(String value,String... needles){String padded=" "+value+" ";for(String needle:needles)if(padded.contains(" "+needle+" "))return true;return false;}
    static String resolve(String key)throws Exception{
        if(!key.matches("[A-Za-z0-9_-]{11}"))throw new IOException("Bande-annonce invalide.");
        StreamInfo info=StreamInfo.getInfo(ServiceList.YouTube,"https://www.youtube.com/watch?v="+key);
        return choose(info.getVideoStreams(),info.getHlsUrl());
    }
    static boolean mediaUrl(String value){
        if(value==null)return false;
        try{
            URI uri=URI.create(value);String host=uri.getHost();
            return "https".equals(uri.getScheme()) && uri.getUserInfo()==null && (uri.getPort()==-1 || uri.getPort()==443)
                && host!=null && (host.equalsIgnoreCase("googlevideo.com") || host.toLowerCase(Locale.ROOT).endsWith(".googlevideo.com"));
        }catch(IllegalArgumentException e){return false;}
    }
    static String choose(List<VideoStream> streams,String hls){
        // shortcut: separate audio/video streams need an adaptive player if MP4/HLS stops being available.
        String best="";int height=0;
        for(VideoStream stream:streams){
            if(stream.isVideoOnly() || !stream.isUrl() || stream.getFormat()!=MediaFormat.MPEG_4
                || stream.getDeliveryMethod()!=DeliveryMethod.PROGRESSIVE_HTTP || !mediaUrl(stream.getContent()))continue;
            try{
                int h=Integer.parseInt(stream.getResolution().replaceFirst("p.*$",""));
                if(h>height && h<=720){height=h;best=stream.getContent();}
            }catch(NumberFormatException ignored){}
        }
        return !best.isEmpty()?best:mediaUrl(hls)?hls:"";
    }
    @Override public Response execute(Request request)throws IOException{
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
        URL url=new URL(request.url());String host=url.getHost().toLowerCase(Locale.ROOT);
        if(!url.getProtocol().equals("https") || url.getUserInfo()!=null || url.getPort()!=-1 && url.getPort()!=443
            || !(host.equals("youtube.com") || host.endsWith(".youtube.com") || host.equals("youtubei.googleapis.com") || mediaUrl(request.url())))
            throw new IOException("Adresse de bande-annonce refusée.");
        HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
        c.setConnectTimeout(8000);c.setReadTimeout(10000);c.setInstanceFollowRedirects(false);c.setRequestMethod(request.httpMethod());
        c.setRequestProperty("User-Agent","Mozilla/5.0");c.setRequestProperty("Accept-Encoding","identity");
        request.headers().forEach((name,values)->{boolean first=true;for(String value:values){if(first)c.setRequestProperty(name,value);else c.addRequestProperty(name,value);first=false;}});
        try{
            byte[] body=request.dataToSend();
            if(body!=null){c.setDoOutput(true);c.setFixedLengthStreamingMode(body.length);try(OutputStream out=c.getOutputStream()){out.write(body);}}
            int status=c.getResponseCode();int limit=16*1024*1024;
            if(c.getContentLengthLong()>limit)throw new IOException("Réponse vidéo trop volumineuse.");
            InputStream raw=status>=400?c.getErrorStream():c.getInputStream();String text="";
            if(raw!=null)try(InputStream in="gzip".equalsIgnoreCase(c.getContentEncoding())?new GZIPInputStream(raw):raw;ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buffer=new byte[8192];int n;
                while((n=in.read(buffer))!=-1){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                    if(out.size()+n>limit)throw new IOException("Réponse vidéo trop volumineuse.");out.write(buffer,0,n);
                }
                text=out.toString(StandardCharsets.UTF_8.name());
            }
            return new Response(status,c.getResponseMessage(),c.getHeaderFields(),text,c.getURL().toString());
        }finally{c.disconnect();}
    }
}
