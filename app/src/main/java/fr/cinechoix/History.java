package fr.cinechoix;
import java.util.*;
import org.json.*;
final class History {
    static final class Entry {
        final int id; final String title,status;final boolean liked,disliked;
        final Set<Integer> genres;
        Entry(int id,String title,String status,boolean liked,boolean disliked,Set<Integer> genres){
            this.id=id;this.title=title;this.status=status;this.liked=liked;this.disliked=disliked;this.genres=new HashSet<>(genres);
        }
        JSONObject json()throws JSONException{return new JSONObject().put("id",id).put("title",title).put("status",status).put("liked",liked).put("disliked",disliked).put("genres",new JSONArray(genres));}
        static Entry read(JSONObject o){
            Set<Integer> genres=new HashSet<>();JSONArray list=o.optJSONArray("genres");
            if(list!=null)for(int i=0;i<list.length();i++)if(list.optInt(i)>0)genres.add(list.optInt(i));
            boolean liked=o.optBoolean("liked");
            return new Entry(o.optInt("id"),o.optString("title"),o.optString("status"),liked,!liked && o.optBoolean("disliked"),genres);
        }
    }
    final LinkedHashMap<Integer,Entry> entries=new LinkedHashMap<>();
    private int undoId;private Entry undoEntry;
    History(){}
    History(String encoded)throws JSONException{
        JSONObject o=new JSONObject(encoded);JSONArray list=o.optJSONArray("entries");
        if(list!=null)for(int i=0;i<list.length();i++){
            JSONObject item=list.optJSONObject(i);if(item==null)continue;
            Entry e=Entry.read(item);if(e.id>0)entries.put(e.id,e);
        }
        undoId=o.optInt("undoId");JSONObject previous=o.optJSONObject("undoEntry");
        if(previous!=null)undoEntry=Entry.read(previous);
    }
    void like(int id,String title){like(new Movie(id,title));}
    void like(Movie movie){
        int id=movie.id;Entry old=entries.get(id);
        Set<Integer> genres=movie.genres.isEmpty() && old!=null?old.genres:movie.genres;
        entries.put(id,new Entry(id,movie.title,old==null?"":old.status,true,false,genres));
        if(undoId==id)undoEntry=new Entry(id,movie.title,undoEntry==null?"":undoEntry.status,true,false,genres);
    }
    void classify(int id,String title,String status){classify(new Movie(id,title),status,null);}
    void classify(int id,String title,String status,boolean liked){classify(new Movie(id,title),status,liked);}
    void classify(Movie movie,String status,Boolean opinion){
        if(!status.equals("seen") && !status.equals("rejected"))throw new IllegalArgumentException("Classement inconnu");
        int id=movie.id;Entry old=entries.get(id);
        boolean liked=opinion==null?old!=null && old.liked:opinion;
        boolean disliked=status.equals("seen") && (opinion==null?old!=null && old.disliked:!opinion);
        Set<Integer> genres=movie.genres.isEmpty() && old!=null?old.genres:movie.genres;
        undoId=id;undoEntry=old;
        entries.remove(id);entries.put(id,new Entry(id,movie.title,status,liked,disliked,genres));
    }
    String encode(){
        try{
            JSONArray list=new JSONArray();for(Entry e:entries.values())list.put(e.json());
            return new JSONObject().put("entries",list).put("undoId",undoId).put("undoEntry",undoEntry==null?JSONObject.NULL:undoEntry.json()).toString();
        }catch(JSONException e){throw new IllegalStateException(e);}
    }
    Set<Integer> excluded(){
        Set<Integer> ids=new HashSet<>();for(Entry e:entries.values())if(!e.status.isEmpty())ids.add(e.id);return ids;
    }
    Map<Integer,String> liked(){
        Map<Integer,String> ids=new LinkedHashMap<>();for(Entry e:entries.values())if(e.liked)ids.put(e.id,e.title);return ids;
    }
    boolean undo(){
        if(undoId<=0)return false;
        entries.remove(undoId);if(undoEntry!=null)entries.put(undoId,undoEntry);
        undoId=0;undoEntry=null;return true;
    }
    void remove(int id){entries.remove(id);if(undoId==id){undoId=0;undoEntry=null;}}
}
