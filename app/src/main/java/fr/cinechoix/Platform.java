package fr.cinechoix;
import java.util.*;
final class Platform {
    enum Service {
        NETFLIX(8,"Netflix",R.drawable.netflix,1796),
        PRIME(119,"Amazon Prime Vidéo",R.drawable.prime,9,2100),
        CANAL(381,"Canal+",R.drawable.canal),
        DISNEY(337,"Disney+",R.drawable.disney),
        HBO(1899,"HBO Max",R.drawable.hbo_max),
        M6(147,"M6+",R.drawable.m6),
        PARAMOUNT(531,"Paramount+",R.drawable.paramount,2303),
        APPLE(350,"Apple TV",R.drawable.apple_tv),
        ARTE(234,"Arte",R.drawable.arte,"tv.arte.plus7"),
        CINE_OCS(CineOcs.PROVIDER,"Ciné+OCS (Canal+)",R.drawable.cine_ocs),
        INSOMNIA(Insomnia.PROVIDER,"Insomnia (Canal+)",R.drawable.insomnia),
        NOVO(2670,"Novo19",R.drawable.novo19,"com.ouestfrance.novoplus"),
        FRANCE_TV(FranceTv.PROVIDER,"France.tv",R.drawable.france_tv_direct,"fr.francetv.pluzz");
        final int id,logo;final String label,androidPackage;final int[] aliases;
        Service(int id,String label,int logo,int... aliases){this(id,label,logo,"",aliases);}
        Service(int id,String label,int logo,String androidPackage,int... aliases){this.id=id;this.label=label;this.logo=logo;this.androidPackage=androidPackage;this.aliases=aliases;}
    }
    static Service service(int id){
        for(Service s:Service.values()){
            if(s.id==id)return s;
            for(int alias:s.aliases)if(alias==id)return s;
        }
        return null;
    }
    static boolean hasFreeOffers(int id){return id==147 || id==234 || id==2670;}
    static boolean isFree(int id){return hasFreeOffers(id) || id==FranceTv.PROVIDER;}
    static Set<Integer> selection(Set<Integer> previous,List<Movie.Provider> choices,boolean[] selected){
        Set<Integer> result=new HashSet<>();
        for(int i=0;i<choices.size();i++)if(selected[i]){
            int id=choices.get(i).id;Service chosen=service(id);if(chosen==null)continue;
            boolean kept=false;
            for(int old:previous)if(service(old)==chosen){result.add(old);kept=true;}
            if(!kept)result.add(id);
        }
        return result;
    }
    static boolean matches(String provider,String packageName){
        String name=provider.toLowerCase(Locale.ROOT);
        if(name.contains("amazon") || name.contains("prime video"))return packageName.equals("com.amazon.amazonvideo.livingroom") || packageName.equals("com.amazon.avod.thirdpartyclient");
        if(name.equals("france.tv"))return packageName.equals(Service.FRANCE_TV.androidPackage);
        if(name.equals("novo19") || name.equals("novo 19"))return packageName.equals(Service.NOVO.androidPackage);
        if(name.contains("apple tv"))return packageName.equals("com.apple.atve.androidtv.appletv");
        if(name.contains("canal"))return packageName.equals("com.mycanal") || packageName.equals("com.canal.android.canal");
        if(name.contains("netflix"))return packageName.equals("com.netflix.ninja") || packageName.equals("com.netflix.mediaclient");
        if(name.contains("disney"))return packageName.equals("com.disney.disneyplus");
        if(name.contains("paramount"))return packageName.equals("com.cbs.ott") || packageName.equals("com.cbs.ca");
        if(name.contains("m6") || name.contains("6play"))return packageName.equals("fr.m6.m6replay");
        if(name.contains("max") || name.contains("hbo"))return packageName.equals("com.wbd.stream") || packageName.equals("com.hbo.hbonow");
        if(name.contains("arte"))return packageName.equals(Service.ARTE.androidPackage);
        return false;
    }
}
