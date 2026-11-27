package fr.cinechoix;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;
import java.io.IOException;

final class Prefs {
    private final SharedPreferences data;
    History history;
    Prefs(Context context)throws JSONException{this(context,"default");}
    Prefs(Context context,String profile)throws JSONException{
        data=context.getSharedPreferences(Profiles.storage("cinechoix",profile),Context.MODE_PRIVATE);
        history=new History(data.getString("history","{}"));
    }
    String token(){return data.getString("token","");}
    void token(String value)throws IOException{saved(data.edit().putString("token",value.trim()));}
    Movie.Filters filters(){
        Movie.Filters f=new Movie.Filters();f.region=data.getString("region","FR");
        f.maxRuntime=data.getInt("runtime",0);f.minYear=data.getInt("minYear",0);f.maxYear=data.getInt("maxYear",0);
        readIds(data.getStringSet("providers",Collections.emptySet()),f.providers);
        if(f.providers.remove(1735))f.providers.add(Insomnia.PROVIDER);
        if(f.providers.remove(685))f.providers.add(CineOcs.PROVIDER);
        f.providers.removeIf(id->Platform.service(id)==null);
        readIds(data.getStringSet("genres",Collections.emptySet()),f.genres);return f;
    }
    private static void readIds(Set<String> values,Set<Integer> target){for(String value:values)try{target.add(Integer.parseInt(value));}catch(NumberFormatException ignored){}}
    private static Set<String> strings(Set<Integer> ids){Set<String> out=new HashSet<>();for(int id:ids)out.add(String.valueOf(id));return out;}
    void filters(Movie.Filters f)throws IOException{
        saved(filterEditor(f));
    }
    private SharedPreferences.Editor filterEditor(Movie.Filters f){return data.edit().putString("region",f.region).putInt("runtime",f.maxRuntime).putInt("minYear",f.minYear).putInt("maxYear",f.maxYear).putStringSet("providers",strings(f.providers)).putStringSet("genres",strings(f.genres));}
    void restore(Backup backup)throws IOException{
        Movie.Filters before=filters();String previous=data.getString("history","{}");
        String previousToken=data.getString("token",null);
        SharedPreferences.Editor editor=filterEditor(backup.filters);
        if(backup.tmdbToken!=null)editor.putString("token",backup.tmdbToken);
        try{saved(editor.putString("history",backup.history.encode()));}
        catch(IOException e){
            // SharedPreferences updates its memory even when the disk commit fails.
            filterEditor(before).putString("history",previous).putString("token",previousToken).commit();throw e;
        }
        history=backup.history;
    }
    void history()throws IOException{saved(data.edit().putString("history",history.encode()));}
    private static void saved(SharedPreferences.Editor editor)throws IOException{if(!editor.commit())throw new IOException("Enregistrement impossible. Vérifiez l’espace libre de la TV.");}
}
