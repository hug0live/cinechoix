package fr.cinechoix;

import java.util.*;
import org.junit.Test;
import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;
import org.schabi.newpipe.extractor.stream.VideoStream;
import static org.junit.Assert.*;

public class TrailerStreamsTest {
    private VideoStream stream(String url,String resolution,boolean videoOnly){
        return new VideoStream.Builder().setId("test").setContent(url,true).setMediaFormat(MediaFormat.MPEG_4).setResolution(resolution).setIsVideoOnly(videoOnly).build();
    }
    private StreamInfoItem result(String name,String key,String uploader,String uploaderUrl,boolean verified,long duration){
        StreamInfoItem item=new StreamInfoItem(0,"https://www.youtube.com/watch?v="+key,name,StreamType.VIDEO_STREAM);
        item.setUploaderName(uploader);item.setUploaderUrl(uploaderUrl);item.setUploaderVerified(verified);item.setDuration(duration);return item;
    }
    @Test public void choosesMuxedMp4AndRejectsUntrustedOrSilentStreams()throws Exception{
        String low="https://rr1.googlevideo.com/videoplayback?quality=360",high="https://rr1.googlevideo.com/videoplayback?quality=720";
        List<VideoStream> streams=Arrays.asList(stream(low,"360p",false),stream(high,"720p",false),stream("https://evil.invalid/video","1080p",false),stream("https://rr1.googlevideo.com/silent","1080p",true));
        assertEquals(high,TrailerStreams.choose(streams,""));
        assertEquals("",TrailerStreams.choose(Collections.singletonList(stream("http://rr1.googlevideo.com/video","360p",false)),""));
        assertEquals("",TrailerStreams.choose(Collections.emptyList(),"https://googlevideo.com.evil.invalid/hls"));
        assertEquals("https://manifest.googlevideo.com/hls",TrailerStreams.choose(Collections.emptyList(),"https://manifest.googlevideo.com/hls"));
        assertEquals("",TrailerStreams.choose(Collections.singletonList(stream(high,"720p",true)),""));
        assertFalse(TrailerStreams.mediaUrl(null));assertFalse(TrailerStreams.mediaUrl("https://user@rr1.googlevideo.com/video"));
        assertFalse(TrailerStreams.mediaUrl("https://rr1.googlevideo.com:444/video"));
    }
    @Test public void transportRejectsExternalHostsAndHonoursCancellation()throws Exception{
        TrailerStreams downloader=new TrailerStreams();
        for(String address:Arrays.asList("http://www.youtube.com/watch","https://youtube.com.evil.invalid/watch","https://127.0.0.1/private")){
            try{downloader.execute(new org.schabi.newpipe.extractor.downloader.Request("GET",address,Collections.emptyMap(),null,null,false));fail(address);}catch(java.io.IOException expected){}
        }
        Thread.currentThread().interrupt();
        try{downloader.execute(new org.schabi.newpipe.extractor.downloader.Request("GET","https://www.youtube.com/watch",Collections.emptyMap(),null,null,false));fail();}
        catch(java.io.InterruptedIOException expected){}finally{Thread.interrupted();}
    }
    @Test public void trustedYoutubeSourcesWinBeforeGlobalResults(){
        StreamInfoItem global=result("Dune 2021 Bande-annonce VF","GL123456789","Cinéma fan","https://youtube.com/@fan",false,155);
        StreamInfoItem editorial=result("Dune 2021 Bande-annonce VF","ED123456789","FilmsActu","https://youtube.com/channel/UC_i8X3p8oZNaik8X513Zn1Q",true,155);
        StreamInfoItem official=result("Dune 2021 Bande-annonce VF","OF123456789","Warner Bros. France","https://youtube.com/@WarnerBrosFrance",true,155);
        List<InfoItem> candidates=new ArrayList<>(Arrays.asList(global,editorial,official));
        assertEquals("OF123456789",TrailerStreams.chooseSearch(candidates,"Dune","2021"));
        candidates.remove(official);assertEquals("ED123456789",TrailerStreams.chooseSearch(candidates,"Dune","2021"));
        candidates.remove(editorial);assertEquals("GL123456789",TrailerStreams.chooseSearch(candidates,"Dune","2021"));
    }
    @Test public void youtubeFallbackPrefersFrenchAndRejectsWrongOrFanVideos(){
        List<InfoItem> candidates=Arrays.asList(
            result("Dune 2021 Official Trailer","VO123456789","Warner Bros. France","https://youtube.com/@WarnerBrosFrance",true,155),
            result("Dune 2021 Bande-annonce VOSTFR","ST123456789","Warner Bros. France","https://youtube.com/@WarnerBrosFrance",true,155),
            result("Dune 2021 Bande-annonce VF","VF123456789","Warner Bros. France","https://youtube.com/@WarnerBrosFrance",true,155),
            result("Dune 2021 Fan Concept Trailer VF","FA123456789","Warner Bros. France","https://youtube.com/@WarnerBrosFrance",true,155),
            result("Dune 1984 Bande-annonce VF","WR123456789","Warner Bros. France","https://youtube.com/@WarnerBrosFrance",true,155),
            result("Dune 2021 Bande-annonce VF","LN123456789","Warner Bros. France","https://youtube.com/@WarnerBrosFrance",true,900));
        assertEquals("VF123456789",TrailerStreams.chooseSearch(candidates,"Dune","2021"));
        assertEquals("",TrailerStreams.chooseSearch(Collections.singletonList(candidates.get(3)),"Dune","2021"));
        assertEquals("",TrailerStreams.chooseSearch(Collections.singletonList(candidates.get(4)),"Dune","2021"));
        assertEquals("",TrailerStreams.chooseSearch(Collections.singletonList(candidates.get(5)),"Dune","2021"));
    }
    @Test public void cineActuRanksBeforeGlobalYoutubeResults(){
        StreamInfoItem global=result("Dune 2021 Bande-annonce VF","GL123456789","Cinéma","https://youtube.com/@cinema",false,155);
        StreamInfoItem cineActu=result("Dune 2021 Bande-annonce VF","CA123456789","CineActu","https://youtube.com/channel/UCBuiE0UTINUFTZb7VX8pSzw",false,155);
        assertEquals("CA123456789",TrailerStreams.chooseSearch(Arrays.asList(global,cineActu),"Dune","2021"));
    }
    @Test public void frenchEditorialTrailerBeatsOfficialOriginalVersion(){
        StreamInfoItem officialVo=result("Allen 2026 Official Trailer","VO123456789","Netflix France","https://youtube.com/@NetflixFrance",true,145);
        StreamInfoItem cineActuVf=result("Allen 2026 Bande-annonce VF","VF123456789","CineActu","https://youtube.com/channel/UCBuiE0UTINUFTZb7VX8pSzw",false,145);
        List<InfoItem> candidates=Arrays.asList(officialVo,cineActuVf);
        assertEquals("VF123456789",TrailerStreams.chooseSearch(candidates,"Allen","2026",1));
        assertEquals("",TrailerStreams.chooseSearch(candidates,"Allen","2026",3));
    }
    @Test public void youtubeFallbackRejectsUploadsOutsideTheReleaseWindow(){
        StreamInfoItem old=result("La Guerre des mondes Bande-annonce VF","OF123456789","Prime Video France","",true,145);
        StreamInfoItem recent=result("La Guerre des mondes Bande-annonce VF","VF123456789","Cinéma","",false,145);
        old.setUploadDate(new org.schabi.newpipe.extractor.localization.DateWrapper(java.time.Instant.parse("2023-06-30T12:00:00Z")));
        recent.setUploadDate(new org.schabi.newpipe.extractor.localization.DateWrapper(java.time.Instant.parse("2025-06-01T12:00:00Z")));
        assertEquals("VF123456789",TrailerStreams.chooseSearch(Arrays.asList(old,recent),"La Guerre des mondes","2025-07-01",0));
        recent.setUploadDate(new org.schabi.newpipe.extractor.localization.DateWrapper(java.time.Instant.parse("2026-07-02T12:00:00Z")));
        assertEquals("",TrailerStreams.chooseSearch(Arrays.asList(old,recent),"La Guerre des mondes","2025-07-01",0));
    }
    @Test public void findsFrenchTrailerInChannelSearchPage()throws Exception{
        String html="""
            <script>var ytInitialData = {"contents":{"sectionListRenderer":{"contents":[{"videoRenderer":{
                "videoId":"xxU571CuZfM",
                "title":{"runs":[{"text":"Protection (très) rapprochée (2026) | BANDE ANNONCE VF | Netflix"}]},
                "lengthText":{"simpleText":"1:48"}
            }}]}}};</script>
            """;
        List<InfoItem> candidates=TrailerStreams.channelResults(html,"https://www.youtube.com/channel/UCBuiE0UTINUFTZb7VX8pSzw");
        assertEquals("xxU571CuZfM",TrailerStreams.chooseSearch(candidates,"Protection (très) rapprochée","2026-11-18",2));
    }
    @Test public void singleWordTitleDoesNotMatchAnActorsName(){
        StreamInfoItem wrong=result("Girl Taken Bande-annonce VF 2026 Alfie Allen","WR123456789","CinéSérie Trailers FR","https://youtube.com/channel/UCsb2tMsyW2najK5my0ja9mA",false,145);
        StreamInfoItem right=result("Allen 2026 Bande-annonce VF Netflix","OK123456789","CineActu","https://youtube.com/channel/UCBuiE0UTINUFTZb7VX8pSzw",false,145);
        assertEquals("OK123456789",TrailerStreams.chooseSearch(Arrays.asList(wrong,right),"Allen","2026",1));
    }
}
