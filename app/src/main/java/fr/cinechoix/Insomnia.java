package fr.cinechoix;
import java.util.List;
final class Insomnia extends CanalCatalogue {
    static final int PROVIDER=-2;
    Insomnia(Reader reader){super(PROVIDER,"Insomnia (Canal+)","https://www.canalplus.com/chaines/insomnia/",reader,"Insomnia");}
    static List<Card> parseCatalogue(String html){return CanalCatalogue.parseCatalogue(html,"insomnia");}
    static Entry parseDetails(String html,String url){return CanalCatalogue.parseDetails(html,url,"insomnia");}
}
