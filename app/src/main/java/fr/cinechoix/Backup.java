package fr.cinechoix;

import com.grack.nanojson.JsonParserException;
import com.grack.nanojson.JsonReader;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class Backup {
    private static final int LIMIT=2*1024*1024;
    private static final int MAX_DEPTH=32;
    final Movie.Filters filters;
    final History history;
    final String tmdbToken;
    private Backup(Movie.Filters filters,History history,String tmdbToken){this.filters=filters;this.history=history;this.tmdbToken=tmdbToken;}
    static String encode(Movie.Filters f,History history)throws IOException{
        return encodeDrive(f,history,"");
    }
    static String encodeDrive(Movie.Filters f,History history,String token)throws IOException{
        try{
            JSONObject filters=new JSONObject().put("region",f.region).put("runtime",f.maxRuntime)
                .put("minYear",f.minYear).put("maxYear",f.maxYear)
                .put("providers",new JSONArray(f.providers)).put("genres",new JSONArray(f.genres));
            JSONObject root=new JSONObject().put("app","fr.cinechoix").put("version",1)
                .put("filters",filters).put("history",new JSONObject(history.encode()));
            if(!token.isEmpty())root.put("tmdbToken",token);
            String json=root.toString();
            if(json.getBytes(StandardCharsets.UTF_8).length>LIMIT)throw new IOException("Sauvegarde trop volumineuse (2 Mio maximum).");
            return json;
        }catch(JSONException e){throw new IOException("Impossible de préparer la sauvegarde.",e);}
    }
    static Backup read(InputStream in)throws IOException{
        return read(in,false);
    }
    static Backup readDrive(InputStream in)throws IOException{
        return read(in,true);
    }
    private static Backup read(InputStream in,boolean drive)throws IOException{
        if(in==null)throw new IOException("Fichier de sauvegarde inaccessible.");
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int count;
        while((count=in.read(buffer))!=-1){
            if(bytes.size()+count>LIMIT)throw new IOException("Fichier trop volumineux (2 Mio maximum).");
            bytes.write(buffer,0,count);
        }
        try{
            String json=bytes.toString(StandardCharsets.UTF_8.name());
            checkDepth(JsonReader.from(json),1);
            JSONObject root=new JSONObject(json);
            if(!root.getString("app").equals("fr.cinechoix") || integer(root,"version",1,1)!=1)throw new JSONException("Format inconnu");
            JSONObject f=root.getJSONObject("filters");Movie.Filters filters=new Movie.Filters();
            filters.region=f.getString("region");if(!filters.region.matches("[A-Z]{2}"))throw new JSONException("Pays invalide");
            filters.maxRuntime=integer(f,"runtime",0,1440);filters.minYear=year(f,"minYear");filters.maxYear=year(f,"maxYear");
            if(filters.minYear>0 && filters.maxYear>0 && filters.minYear>filters.maxYear)throw new JSONException("Années invalides");
            ids(f.getJSONArray("providers"),filters.providers,true);ids(f.getJSONArray("genres"),filters.genres,false);
            JSONObject h=root.getJSONObject("history");JSONArray entries=h.getJSONArray("entries");Set<Integer> seen=new HashSet<>();
            for(int i=0;i<entries.length();i++)if(!seen.add(entry(entries.getJSONObject(i))))throw new JSONException("Film en double");
            int undo=integer(h,"undoId",0,Integer.MAX_VALUE);Object previous=h.get("undoEntry");
            if(undo>0 && !seen.contains(undo))throw new JSONException("Annulation invalide");
            if(previous!=JSONObject.NULL && (!(previous instanceof JSONObject) || entry((JSONObject)previous)!=undo))throw new JSONException("Annulation invalide");
            Object token=drive?root.opt("tmdbToken"):null;
            if(token!=null && (!(token instanceof String) || !((String)token).matches("[A-Za-z0-9._-]+")))throw new JSONException("Jeton TMDB invalide");
            return new Backup(filters,new History(h.toString()),(String)token);
        }catch(JSONException|JsonParserException e){throw new IOException("Sauvegarde CinéChoix invalide ou incompatible. Aucune donnée modifiée.",e);}
    }
    private static void checkDepth(JsonReader reader,int depth)throws JsonParserException,IOException{
        switch(reader.current()){
            case OBJECT:
                reader.object();break;
            case ARRAY:
                reader.array();break;
            default:
                return;
        }
        if(depth>MAX_DEPTH)throw new IOException("Sauvegarde trop imbriquée. Aucune donnée modifiée.");
        while(reader.next())checkDepth(reader,depth+1);
    }
    private static int integer(JSONObject object,String key,int min,int max)throws JSONException{
        Object value=object.get(key);
        if(!(value instanceof Integer || value instanceof Long) || ((Number)value).longValue()<min || ((Number)value).longValue()>max)throw new JSONException("Nombre invalide : "+key);
        return ((Number)value).intValue();
    }
    private static int year(JSONObject object,String key)throws JSONException{
        int n=integer(object,key,0,2100);if(n!=0 && n<1870)throw new JSONException("Année invalide");return n;
    }
    private static void ids(JSONArray array,Set<Integer> target,boolean providers)throws JSONException{
        for(int i=0;i<array.length();i++){
            JSONObject item=new JSONObject().put("id",array.get(i));int id=integer(item,"id",providers?-3:1,Integer.MAX_VALUE);
            if(providers && Platform.service(id)==null || !target.add(id))throw new JSONException("Identifiant invalide");
        }
    }
    private static int entry(JSONObject e)throws JSONException{
        int id=integer(e,"id",1,Integer.MAX_VALUE);
        if(!(e.get("title") instanceof String) || !(e.get("status") instanceof String))throw new JSONException("Film invalide");
        String status=e.getString("status");
        if(!status.isEmpty() && !status.equals("seen") && !status.equals("rejected") || !(e.get("liked") instanceof Boolean))throw new JSONException("Classement invalide");
        if(e.has("disliked") && (!(e.get("disliked") instanceof Boolean) || e.getBoolean("disliked") && (e.getBoolean("liked") || !status.equals("seen"))))throw new JSONException("Avis invalide");
        if(e.has("genres"))ids(e.getJSONArray("genres"),new HashSet<>(),false);
        return id;
    }
}
