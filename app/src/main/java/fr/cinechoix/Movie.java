package fr.cinechoix;
import java.util.*;
final class Movie {
    final int id; final String title;
    String release="", overview="", poster="", backdrop="", trailer="", directors="", reason="Selon vos critères";
    String sharedBy;
    int trailerLanguage;boolean youtubeSearched;
    int runtime, votes; double rating; boolean adult;
    final Set<Integer> genres=new HashSet<>();
    final List<String> genreLabels=new ArrayList<>();
    final List<Provider> providers=new ArrayList<>();
    final List<Actor> cast=new ArrayList<>();
    Movie(int id,String title){this.id=id;this.title=title;}
    boolean trailerUnavailable(){return youtubeSearched && !trailer.matches("[A-Za-z0-9_-]{11}");}
    static final class Actor {
        final String name,photo;
        Actor(String name,String photo){this.name=name;this.photo=photo;}
    }
    static final class Provider {
        final int id; final String name;
        Provider(int id,String name){this.id=id;this.name=name;}
    }
    static final class Filters {
        String region="FR"; int maxRuntime,minYear,maxYear;
        final Set<Integer> providers=new HashSet<>(), genres=new HashSet<>();
    }
    boolean matches(Filters f,String today){
        if(id<=0 || adult || !release.matches("\\d{4}-\\d{2}-\\d{2}") || release.compareTo(today)>0)return false;
        if(sharedBy!=null)return true;
        if(votes>=100 && Double.isFinite(rating) && rating>=0 && rating<4)return false;
        int year=Integer.parseInt(release.substring(0,4));
        if(f.minYear>0 && year<f.minYear || f.maxYear>0 && year>f.maxYear)return false;
        if(f.maxRuntime>0 && (runtime<=0 || runtime>f.maxRuntime))return false;
        if(!f.genres.isEmpty() && Collections.disjoint(genres,f.genres))return false;
        for(Provider p:providers)if(f.providers.contains(p.id))return true;
        return false;
    }
    double score(){return votes<=0 || !Double.isFinite(rating) || rating<0 || rating>10?6.5:(rating*votes + 6.5*100)/(votes+100.0);}
}
