package fr.cinechoix;

import org.junit.Test;
import org.json.*;
import java.io.*;
import java.util.*;
import static org.junit.Assert.*;

public class GoogleDriveTest {
    private final Deque<GoogleDrive.Response> replies=new ArrayDeque<>();
    private final List<String> requests=new ArrayList<>();
    private GoogleDrive drive(){return drive("default");}
    private GoogleDrive drive(String profile){return new GoogleDrive("client","secret",profile,(url,method,type,body,token)->{
        requests.add(method+" "+url+"\n"+type+"\n"+body+"\n"+token);
        assertFalse("Réponse de test manquante",replies.isEmpty());return replies.remove();
    });}
    private void reply(int status,String body){replies.add(new GoogleDrive.Response(status,body));}
    private void code(){reply(200,"{\"device_code\":\"device\",\"user_code\":\"WWWWWWWWWWWWWWW\",\"verification_url\":\"https://www.google.com/device\",\"expires_in\":600,\"interval\":5}");}
    @Test public void startsLimitedScopeLoginAndKeepsExactUserCode()throws Exception{
        code();GoogleDrive.Code c=drive().start(1000);assertEquals("WWWWWWWWWWWWWWW",c.userCode);
        assertEquals("https://www.google.com/device",c.url);assertEquals(601000,c.deadline);assertEquals(5,c.interval);
        assertTrue(requests.get(0).contains("scope=https%3A%2F%2Fwww.googleapis.com%2Fauth%2Fdrive.file"));
        assertFalse(requests.get(0).contains("drive.readonly"));
    }
    @Test public void qrLinkPrefillsOnlyThePublicCodeOnGoogle()throws Exception{
        GoogleDrive.Code c=new GoogleDrive.Code("PRIVATE-DEVICE-SECRET","AB+C/?&","https://www.google.com/device",600000,5);
        assertEquals("https://accounts.google.com/o/oauth2/device/usercode?user_code=AB%2BC%2F%3F%26",c.qrUrl());
        assertFalse(c.qrUrl().contains(c.deviceCode));
    }
    @Test public void handlesPendingSlowDownAndSuccessfulAuthorization()throws Exception{
        GoogleDrive d=drive();code();GoogleDrive.Code c=d.start(0);
        reply(428,"{\"error\":\"authorization_pending\"}");assertNull(d.poll(c,5000));assertEquals(5,c.interval);
        reply(429,"{\"error\":\"slow_down\"}");assertNull(d.poll(c,10000));assertEquals(10,c.interval);
        reply(200,"{\"access_token\":\"access\",\"refresh_token\":\"refresh\",\"token_type\":\"Bearer\",\"scope\":\"https://www.googleapis.com/auth/drive.file\"}");
        assertEquals("refresh",d.poll(c,20000));assertTrue(requests.get(3).contains("client_secret=secret"));
    }
    @Test public void refusesExpiredCodesAndDeniedAccess()throws Exception{
        GoogleDrive d=drive();code();GoogleDrive.Code c=d.start(0);
        try{d.poll(c,600001);fail();}catch(IOException expected){assertTrue(expected.getMessage().contains("expiré"));}
        assertEquals(1,requests.size());
        reply(403,"{\"error\":\"access_denied\"}");
        try{d.poll(c,5000);fail();}catch(IOException expected){assertTrue(expected.getMessage().contains("refusée"));}
    }
    @Test public void rejectsNonGoogleVerificationUrlsAndWrongScope()throws Exception{
        reply(200,"{\"device_code\":\"device\",\"user_code\":\"code\",\"verification_url\":\"https://example.org/device\",\"expires_in\":600,\"interval\":5}");
        try{drive().start(0);fail();}catch(IOException expected){}
        GoogleDrive d=drive();code();GoogleDrive.Code c=d.start(0);
        reply(200,"{\"access_token\":\"access\",\"refresh_token\":\"refresh\",\"token_type\":\"Bearer\",\"scope\":\"openid\"}");
        try{d.poll(c,5000);fail();}catch(IOException expected){}
    }
    @Test public void refreshesAccessAndRequiresReconnectWhenRevoked()throws Exception{
        reply(200,"{\"access_token\":\"new-access\",\"token_type\":\"Bearer\"}");assertEquals("new-access",drive().access("refresh"));
        assertTrue(requests.get(0).contains("grant_type=refresh_token"));
        reply(400,"{\"error\":\"invalid_grant\"}");
        try{drive().access("refresh");fail();}catch(GoogleDrive.Reconnect expected){}
    }
    private String backup()throws Exception{return Backup.encode(new Movie.Filters(),new History());}
    @Test public void uploadsNewBackupWithoutOverwritingExistingFiles()throws Exception{
        reply(200,"{\"files\":[{\"id\":\"folder\"}]}");reply(200,"{\"id\":\"new-file\"}");assertEquals("new-file",drive().save("access",backup(),"cinechoix-test.json"));
        String request=requests.get(1);assertTrue(request.startsWith("POST https://www.googleapis.com/upload/drive/v3/files?"));
        assertTrue(request.contains("multipart/related"));assertTrue(request.contains("\"parents\":[\"folder\"]"));assertTrue(request.contains("cinechoixBackup"));assertTrue(request.contains("cinechoix-test.json"));
        assertTrue("La sauvegarde doit identifier son profil",request.contains("\"cinechoixProfile\":\"default\""));
        assertFalse(request.contains("refresh"));
    }
    @Test public void uploadingLegacyJsonExcludesFieldsOutsideTheBackupSchema()throws Exception{
        org.json.JSONObject legacy=new org.json.JSONObject(backup()).put("tmdbToken","ancienne-cle").put("access_token","acces-fictif");
        legacy.getJSONObject("history").put("refresh_token","renouvellement-fictif");
        reply(200,"{\"files\":[{\"id\":\"folder\"}]}");reply(200,"{\"id\":\"new-file\"}");
        drive().save("access",legacy.toString(),"cinechoix-test.json");
        String request=requests.get(1);
        assertFalse(request.contains("tmdbToken"));
        assertFalse(request.contains("ancienne-cle"));
        assertFalse(request.contains("acces-fictif"));
        assertFalse(request.contains("renouvellement-fictif"));
        assertTrue(request.contains("\"app\":\"fr.cinechoix\""));
    }
    @Test public void createsDedicatedFolderWhenItDoesNotExist()throws Exception{
        reply(200,"{\"files\":[]}");reply(200,"{\"id\":\"new-folder\"}");reply(200,"{\"id\":\"new-file\"}");
        assertEquals("new-file",drive().save("access",backup(),"cinechoix-test.json"));
        assertTrue(requests.get(1).startsWith("POST https://www.googleapis.com/drive/v3/files"));
        assertTrue(requests.get(1).contains("application/vnd.google-apps.folder"));assertTrue(requests.get(1).contains("cinechoixFolder"));
        assertTrue(requests.get(2).contains("\"parents\":[\"new-folder\"]"));
    }
    @Test public void listsAllPagesAndReadsOnlyValidatedBackupFiles()throws Exception{
        reply(200,"{\"nextPageToken\":\"next\",\"files\":[{\"id\":\"one\",\"name\":\"cinechoix-one.json\",\"createdTime\":\"2026-11-08T12:00:00Z\"}]}");
        reply(200,"{\"files\":[{\"id\":\"two\",\"name\":\"cinechoix-two.json\",\"createdTime\":\"2026-11-07T12:00:00Z\"}]}");
        GoogleDrive d=drive();List<GoogleDrive.Item> files=d.list("access");assertEquals(2,files.size());assertEquals("one",files.get(0).id);
        assertTrue(requests.get(0).contains("spaces=drive"));assertTrue(requests.get(0).contains("cinechoixBackup"));assertTrue(requests.get(1).contains("pageToken=next"));
        reply(200,backup());assertEquals("FR",d.load("access",files.get(0).id).filters.region);
        try{d.load("access","../other");fail();}catch(IOException expected){}
        assertEquals(3,requests.size());
    }
    @Test public void badFilesAndHttpFailuresCannotBecomeSuccessfulRestores()throws Exception{
        reply(200,"{}");try{drive().load("access","file");fail();}catch(IOException expected){}
        reply(503,"<html>unavailable</html>");try{drive().save("access",backup(),"cinechoix.json");fail();}catch(IOException expected){}
        reply(403,"{\"error\":{\"code\":403}}");try{drive().list("access");fail();}catch(IOException expected){}
    }
    @Test public void sameGoogleAccountListsOnlyTheCurrentProfileAndKeepsLegacyBackups()throws Exception{
        String files="{\"files\":[{\"id\":\"legacy\",\"name\":\"cinechoix-old.json\"},{\"id\":\"main\",\"name\":\"cinechoix-main.json\",\"appProperties\":{\"cinechoixProfile\":\"default\"}},{\"id\":\"alice\",\"name\":\"cinechoix-Alice.json\",\"appProperties\":{\"cinechoixProfile\":\"alice\"}},{\"id\":\"bob\",\"name\":\"cinechoix-Bob.json\",\"appProperties\":{\"cinechoixProfile\":\"bob\"}}]}";
        reply(200,files);List<GoogleDrive.Item> a=drive("alice").list("same-account");assertEquals(1,a.size());assertEquals("alice",a.get(0).id);
        reply(200,files);List<GoogleDrive.Item> main=drive().list("same-account");assertEquals(2,main.size());assertEquals("legacy",main.get(0).id);assertEquals("main",main.get(1).id);
        reply(200,"{\"files\":[{\"id\":\"folder\"}]}");reply(200,"{\"id\":\"saved\"}");
        drive("bob").save("same-account",backup(),"cinechoix-Bob.json");assertTrue(requests.get(3).contains("\"cinechoixProfile\":\"bob\""));
    }
}
