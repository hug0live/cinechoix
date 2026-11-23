package fr.cinechoix;
import java.util.List;
final class CineOcs extends CanalCatalogue {
    static final int PROVIDER=-3;
    CineOcs(Reader reader){super(PROVIDER,"Ciné+OCS (Canal+)","https://www.canalplus.com/chaines/cine-plus-ocs/",reader,"CINE+OCS");}
    static List<Card> parseCatalogue(String html){return CanalCatalogue.parseCatalogue(html,"cineocs");}
    static Entry parseDetails(String html,String url){return CanalCatalogue.parseDetails(html,url,"cineocs");}
}
