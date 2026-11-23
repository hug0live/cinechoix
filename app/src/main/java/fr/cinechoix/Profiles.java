package fr.cinechoix;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;

final class Profiles {
    static final class Profile {
        final String id,name;
        Profile(String id,String name){this.id=id;this.name=name;}
        String driveKey(){
            if(id.equals("default"))return "default";
            try{
                byte[] hash=java.security.MessageDigest.getInstance("SHA-256").digest(normalized(name).getBytes(StandardCharsets.UTF_8));
                StringBuilder out=new StringBuilder();for(byte b:hash)out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();
            }catch(java.security.NoSuchAlgorithmException e){throw new AssertionError(e);}
        }
    }
    private final SharedPreferences data;
    private final List<Profile> profiles=new ArrayList<>();
    Profiles(Context context)throws JSONException{
        data=context.getSharedPreferences("profiles",Context.MODE_PRIVATE);
        JSONArray stored=new JSONArray(data.getString("list","[{\"id\":\"default\",\"name\":\"Famille\"}]"));
        Set<String> ids=new HashSet<>(),names=new HashSet<>();
        for(int i=0;i<stored.length();i++){
            JSONObject item=stored.getJSONObject(i);String id=item.getString("id"),name=item.getString("name");
            if(!validId(id) || !validName(name) || !ids.add(id) || !names.add(normalized(name)))throw new JSONException("Profil invalide");
            profiles.add(new Profile(id,name));
        }
        if(!ids.contains("default"))throw new JSONException("Profil Principal manquant");
        Profile legacy=find("default");
        if(legacy.name.equals("Principal")){
            profiles.set(profiles.indexOf(legacy),new Profile("default","Famille"));
            persist();
        }
    }
    List<Profile> list(){return new ArrayList<>(profiles);}
    Profile find(String id){for(Profile p:profiles)if(p.id.equals(id))return p;return null;}
    Profile current(){Profile p=find(data.getString("active","default"));return p==null?find("default"):p;}
    private void persist()throws JSONException{
        JSONArray stored=new JSONArray();for(Profile p:profiles)stored.put(new JSONObject().put("id",p.id).put("name",p.name));
        data.edit().putString("list",stored.toString()).apply();
    }
    Profile create(String value)throws IOException{
        String name=Normalizer.normalize(value.trim(),Normalizer.Form.NFC);
        if(!validName(name))throw new IOException("Choisissez un nom de 1 à 40 caractères, sur une seule ligne.");
        for(Profile p:profiles)if(normalized(p.name).equals(normalized(name)))throw new IOException("Ce nom de profil existe déjà.");
        Profile created=new Profile(UUID.randomUUID().toString(),name);JSONArray stored=new JSONArray();
        try{
            for(Profile p:profiles)stored.put(new JSONObject().put("id",p.id).put("name",p.name));
            stored.put(new JSONObject().put("id",created.id).put("name",created.name));
        }catch(JSONException e){throw new IOException("Impossible de préparer le profil.",e);}
        String before=data.getString("list",null);
        if(!data.edit().putString("list",stored.toString()).commit()){
            data.edit().putString("list",before).commit();throw new IOException("Impossible d’enregistrer le profil.");
        }
        profiles.add(created);return created;
    }
    void select(String id)throws IOException{
        if(find(id)==null)throw new IOException("Profil inconnu.");
        String before=data.getString("active","default");
        if(!data.edit().putString("active",id).commit()){
            data.edit().putString("active",before).commit();throw new IOException("Impossible de choisir le profil.");
        }
    }
    static String storage(String base,String id){
        if(!validId(id))throw new IllegalArgumentException("Identifiant de profil invalide");
        return id.equals("default")?base:base+"_"+id;
    }
    private static boolean validId(String id){return id!=null && id.matches("[A-Za-z0-9_-]{1,64}");}
    private static boolean validName(String name){return !name.trim().isEmpty() && name.length()<=40 && name.chars().noneMatch(Character::isISOControl);}
    private static String normalized(String name){return Normalizer.normalize(name.trim(),Normalizer.Form.NFC).toLowerCase(Locale.ROOT);}
}
