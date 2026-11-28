package fr.cinechoix;

import org.json.*;
import javax.net.ssl.HttpsURLConnection;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class GoogleDrive {
    static final String SCOPE="https://www.googleapis.com/auth/drive.file";
    private static final String OAUTH="https://oauth2.googleapis.com/",FILES="https://www.googleapis.com/drive/v3/files";
    private static final int LIMIT=2*1024*1024;
    interface Transport {Response request(String url,String method,String type,String body,String bearer)throws IOException;}
    static final class Response {
        final int status;final String body;
        Response(int status,String body){this.status=status;this.body=body;}
    }
    static final class Reconnect extends IOException {Reconnect(){super("Connexion Google expirée. Reconnectez-vous à Google Drive.");}}
    static final class Code {
        final String deviceCode,userCode,url;final long deadline;int interval;
        Code(String device,String user,String url,long deadline,int interval){deviceCode=device;userCode=user;this.url=url;this.deadline=deadline;this.interval=interval;}
        String qrUrl()throws IOException{return "https://accounts.google.com/o/oauth2/device/usercode?user_code="+encode(userCode);}
    }
    static final class Item {
        final String id,name,date;
        Item(String id,String name,String date){this.id=id;this.name=name;this.date=date;}
    }
    private final String clientId,clientSecret,profile;private final Transport transport;
    private volatile HttpsURLConnection active;
    GoogleDrive(String clientId,String clientSecret){this(clientId,clientSecret,"default",null);}
    GoogleDrive(String clientId,String clientSecret,Transport transport){this(clientId,clientSecret,"default",transport);}
    GoogleDrive(String clientId,String clientSecret,String profile){this(clientId,clientSecret,profile,null);}
    GoogleDrive(String clientId,String clientSecret,String profile,Transport transport){this.clientId=clientId;this.clientSecret=clientSecret;this.profile=profile;this.transport=transport==null?this::https:transport;}
    void cancel(){HttpsURLConnection c=active;if(c!=null)c.disconnect();}
    Code start(long now)throws IOException{
        if(clientId.isEmpty() || clientSecret.isEmpty())throw new IOException("La connexion Google de CinéChoix n’est pas encore configurée.");
        JSONObject json=object(transport.request(OAUTH+"device/code","POST","application/x-www-form-urlencoded",form("client_id",clientId,"scope",SCOPE),""));
        try{
            String url=json.getString("verification_url");URI uri=URI.create(url);
            if(!uri.getScheme().equals("https") || uri.getUserInfo()!=null || uri.getPort()!=-1 && uri.getPort()!=443 || !Arrays.asList("www.google.com","accounts.google.com").contains(uri.getHost()))throw new JSONException("URL non Google");
            int expiry=json.getInt("expires_in"),interval=json.optInt("interval",5);
            String user=required(json,"user_code"),device=required(json,"device_code");
            if(expiry<1 || expiry>86400 || interval<1 || interval>300 || !user.matches("[\\x21-\\x7e]{1,64}"))throw new JSONException("Code invalide");
            return new Code(device,user,url,now+expiry*1000L,Math.max(5,interval));
        }catch(JSONException|IllegalArgumentException e){throw invalid(e);}
    }
    String poll(Code code,long now)throws IOException{
        if(now>=code.deadline)throw new IOException("Code Google expiré. Relancez la connexion.");
        Response response=transport.request(OAUTH+"token","POST","application/x-www-form-urlencoded",form("client_id",clientId,"client_secret",clientSecret,"device_code",code.deviceCode,"grant_type","urn:ietf:params:oauth:grant-type:device_code"),"");
        JSONObject json=parse(response.body);String error=json.optString("error");
        if(error.equals("authorization_pending"))return null;
        if(error.equals("slow_down")){code.interval+=5;return null;}
        if(error.equals("access_denied"))throw new IOException("Connexion Google refusée.");
        if(error.equals("expired_token"))throw new IOException("Code Google expiré. Relancez la connexion.");
        checked(response);
        try{
            if(!Arrays.asList(json.getString("scope").split(" ")).contains(SCOPE))throw new IOException("L’accès aux sauvegardes Google Drive n’a pas été accordé.");
            accessToken(json);return required(json,"refresh_token");
        }catch(JSONException e){throw invalid(e);}
    }
    String access(String refreshToken)throws IOException{
        if(refreshToken.isEmpty())throw new Reconnect();
        Response response=transport.request(OAUTH+"token","POST","application/x-www-form-urlencoded",form("client_id",clientId,"client_secret",clientSecret,"refresh_token",refreshToken,"grant_type","refresh_token"),"");
        JSONObject json=parse(response.body);
        if(json.optString("error").equals("invalid_grant"))throw new Reconnect();
        checked(response);return accessToken(json);
    }
    List<Item> list(String access)throws IOException{
        List<Item> out=new ArrayList<>();String page="";Set<String> pages=new HashSet<>();
        do{
            String query="trashed=false and appProperties has { key='cinechoixBackup' and value='1' }";
            String url=FILES+"?spaces=drive&pageSize=100&orderBy=createdTime%20desc&fields=nextPageToken%2Cfiles(id%2Cname%2CcreatedTime%2CappProperties)&q="+encode(query)+(page.isEmpty()?"":"&pageToken="+encode(page));
            JSONObject json=object(transport.request(url,"GET","","",access));
            try{
                JSONArray files=json.getJSONArray("files");
                for(int i=0;i<files.length();i++){
                    JSONObject f=files.getJSONObject(i);JSONObject properties=f.optJSONObject("appProperties");
                    if(!profile.equals(properties==null?"default":properties.optString("cinechoixProfile","default")))continue;
                    String id=required(f,"id"),name=f.getString("name");validId(id);
                    if(name.startsWith("cinechoix-") && name.endsWith(".json"))out.add(new Item(id,name,f.optString("createdTime")));
                }
                page=json.optString("nextPageToken");if(!page.isEmpty() && !pages.add(page))throw new IOException("Liste Google Drive incomplète. Réessayez.");
            }catch(JSONException e){throw invalid(e);}
        }while(!page.isEmpty());
        return out;
    }
    String save(String access,String backup,String name)throws IOException{
        Backup validated=Backup.read(new ByteArrayInputStream(backup.getBytes(StandardCharsets.UTF_8)));
        backup=Backup.encode(validated.filters,validated.history);
        String boundary="cinechoix_"+UUID.randomUUID();String metadata;
        try{metadata=new JSONObject().put("name",name).put("mimeType","application/json").put("parents",new JSONArray().put(folder(access)))
            .put("appProperties",new JSONObject().put("cinechoixBackup","1").put("cinechoixProfile",profile)).toString();}catch(JSONException e){throw invalid(e);}
        String body="--"+boundary+"\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n"+metadata+"\r\n--"+boundary+"\r\nContent-Type: application/json\r\n\r\n"+backup+"\r\n--"+boundary+"--\r\n";
        JSONObject result=object(transport.request("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id","POST","multipart/related; boundary="+boundary,body,access));
        try{String id=required(result,"id");validId(id);return id;}catch(JSONException e){throw invalid(e);}
    }
    Backup load(String access,String id)throws IOException{
        validId(id);Response response=transport.request(FILES+"/"+id+"?alt=media","GET","","",access);checked(response);
        return Backup.read(new ByteArrayInputStream(response.body.getBytes(StandardCharsets.UTF_8)));
    }
    private String folder(String access)throws IOException{
        String query="trashed=false and mimeType='application/vnd.google-apps.folder' and appProperties has { key='cinechoixFolder' and value='1' }";
        JSONObject result=object(transport.request(FILES+"?spaces=drive&pageSize=1&fields=files(id)&q="+encode(query),"GET","","",access));
        try{
            JSONArray folders=result.getJSONArray("files");String id;
            if(folders.length()>0)id=required(folders.getJSONObject(0),"id");
            else{
                String metadata=new JSONObject().put("name","CinéChoix").put("mimeType","application/vnd.google-apps.folder")
                    .put("appProperties",new JSONObject().put("cinechoixFolder","1")).toString();
                id=required(object(transport.request(FILES+"?fields=id","POST","application/json",metadata,access)),"id");
            }
            validId(id);return id;
        }catch(JSONException e){throw invalid(e);}
    }
    private static void validId(String id)throws IOException{if(!id.matches("[A-Za-z0-9_-]{1,256}"))throw new IOException("Identifiant de sauvegarde invalide.");}
    private static String accessToken(JSONObject json)throws IOException{
        try{if(!json.getString("token_type").equalsIgnoreCase("Bearer"))throw new JSONException("Type de jeton invalide");return required(json,"access_token");}catch(JSONException e){throw invalid(e);}
    }
    private static String required(JSONObject json,String key)throws JSONException{
        String value=json.getString(key);if(value.isEmpty())throw new JSONException("Champ absent");return value;
    }
    private static JSONObject parse(String value)throws IOException{try{return new JSONObject(value);}catch(JSONException e){throw invalid(e);}}
    private static JSONObject object(Response response)throws IOException{checked(response);return parse(response.body);}
    private static void checked(Response response)throws IOException{
        if(response.status==401)throw new Reconnect();
        if(response.status<200 || response.status>=300)throw new IOException("Google Drive indisponible ("+response.status+"). Réessayez ou reconnectez-vous.");
    }
    private static IOException invalid(Exception e){return new IOException("Réponse Google Drive invalide. Réessayez.",e);}
    private static String form(String... values)throws IOException{
        StringJoiner out=new StringJoiner("&");for(int i=0;i<values.length;i+=2)out.add(encode(values[i])+"="+encode(values[i+1]));return out.toString();
    }
    private static String encode(String value)throws IOException{return URLEncoder.encode(value,"UTF-8");}
    private Response https(String url,String method,String type,String body,String token)throws IOException{
        HttpsURLConnection c=(HttpsURLConnection)new URL(url).openConnection();active=c;
        try{
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(15000);c.setRequestMethod(method);
            if(!token.isEmpty())c.setRequestProperty("Authorization","Bearer "+token);
            if(!body.isEmpty()){
                byte[] bytes=body.getBytes(StandardCharsets.UTF_8);c.setDoOutput(true);c.setRequestProperty("Content-Type",type);c.setFixedLengthStreamingMode(bytes.length);
                try(OutputStream out=c.getOutputStream()){out.write(bytes);}
            }
            int status=c.getResponseCode();InputStream stream=status>=400?c.getErrorStream():c.getInputStream();
            try(InputStream in=stream;ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
                if(in!=null){byte[] buffer=new byte[8192];int count;
                    while((count=in.read(buffer))!=-1){
                        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                        if(bytes.size()+count>LIMIT)throw new IOException("Réponse Google Drive trop volumineuse.");
                        bytes.write(buffer,0,count);
                    }
                }
                return new Response(status,bytes.toString("UTF-8"));
            }
        }catch(java.net.SocketTimeoutException e){throw new IOException("Google Drive ne répond pas. Réessayez.",e);}
        finally{if(active==c)active=null;c.disconnect();}
    }
}
