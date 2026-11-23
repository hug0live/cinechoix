package fr.cinechoix;
import org.junit.Test;
import static org.junit.Assert.*;
public class PlatformTest {
    @Test public void identifiesFreeAccessWithoutMarkingPaidAdSupportedPlansAsFree(){
        for(int id:new int[]{147,234,2670,FranceTv.PROVIDER})assertTrue("Accès gratuit : "+id,Platform.isFree(id));
        for(int id:new int[]{8,1796,119,2100,381,337,1899,531,350,CineOcs.PROVIDER,Insomnia.PROVIDER})assertFalse("Accès payant : "+id,Platform.isFree(id));
    }
    @Test public void arteHasAnOfficialInstallTargetAndKeepsNativeAppDetection(){
        assertEquals("tv.arte.plus7",Platform.Service.ARTE.androidPackage);
        assertTrue(Platform.matches("Arte","tv.arte.plus7"));
        assertFalse(Platform.matches("Arte","com.ouestfrance.novoplus"));
    }
    @Test public void cineOcsUsesCanalRatherThanAmazon(){
        assertNull(Platform.service(685));assertNotNull(Platform.service(CineOcs.PROVIDER));
        assertTrue(Platform.matches("Ciné+OCS (Canal+)","com.canal.android.canal"));
        assertFalse(Platform.matches("Ciné+OCS (Canal+)","com.amazon.amazonvideo.livingroom"));
    }
    @Test public void insomniaUsesCanalRatherThanAmazon(){
        assertNull(Platform.service(1735));assertNotNull(Platform.service(Insomnia.PROVIDER));
        assertTrue(Platform.matches("Insomnia (Canal+)","com.canal.android.canal"));
        assertTrue(Platform.matches("Insomnia (Canal+)","com.mycanal"));
        assertFalse(Platform.matches("Insomnia (Canal+)","com.amazon.amazonvideo.livingroom"));
    }
    @Test public void recognizesNovo19AppWithoutConfusingOtherProviders(){
        assertTrue(Platform.matches("Novo 19","com.ouestfrance.novoplus"));
        assertTrue(Platform.matches("Novo19","com.ouestfrance.novoplus"));
        assertFalse(Platform.matches("Novo 19","com.amazon.amazonvideo.livingroom"));
        assertFalse(Platform.matches("Netflix","com.ouestfrance.novoplus"));
    }
    @Test public void recognizesM6WithoutConfusingItsMaxPlanWithHbo(){
        assertTrue(Platform.matches("M6+","fr.m6.m6replay"));
        assertTrue(Platform.matches("M6+ MAX","fr.m6.m6replay"));
        assertFalse(Platform.matches("M6+ MAX","com.wbd.stream"));
    }
    @Test public void recognizesCurrentCanalAppWithoutConfusingAmazonChannels(){
        assertTrue(Platform.matches("Canal+","com.canal.android.canal"));
        assertTrue(Platform.matches("Canal+","com.mycanal"));
        assertFalse(Platform.matches("Canal+ Amazon Channel","com.canal.android.canal"));
    }
    @Test public void netflixMobileCanBeUsedOnThePcTestPhone(){
        assertTrue(Platform.matches("Netflix","com.netflix.mediaclient"));
        assertTrue(Platform.matches("Netflix Standard with Ads","com.netflix.mediaclient"));
        assertFalse(Platform.matches("Netflix","com.amazon.amazonvideo.livingroom"));
    }
    @Test public void newServicesUseTheirActualHostApps(){
        assertTrue(Platform.matches("Apple TV","com.apple.atve.androidtv.appletv"));
        assertTrue(Platform.matches("Arte","tv.arte.plus7"));
        for(String name:new String[]{"Cine+ OCS Amazon Channel "}){
            assertTrue(Platform.matches(name,"com.amazon.amazonvideo.livingroom"));
            assertFalse(Platform.matches(name,"com.canal.android.canal"));
        }
    }
    @Test public void detectsParamountInstalledOnTheTv(){
        assertTrue(Platform.matches("Paramount Plus","com.cbs.ca"));
        assertTrue(Platform.matches("Paramount+","com.cbs.ott"));
        assertFalse(Platform.matches("Paramount+ Amazon Channel","com.cbs.ca"));
        assertFalse(Platform.matches("Paramount+","com.amazon.amazonvideo.livingroom"));
    }
    @Test public void channelSubscriptionsOpenTheirHostRatherThanAnUnrelatedApp(){
        assertTrue(Platform.matches("Paramount+ Amazon Channel","com.amazon.amazonvideo.livingroom"));
        assertFalse(Platform.matches("Paramount+ Amazon Channel","com.cbs.ott"));
        assertTrue(Platform.matches("Netflix Standard with Ads","com.netflix.ninja"));
        assertTrue(Platform.matches("Canal+","com.mycanal"));
        assertTrue(Platform.matches("Disney Plus","com.disney.disneyplus"));
        assertFalse(Platform.matches("Unknown Provider","com.netflix.ninja"));
    }
}
