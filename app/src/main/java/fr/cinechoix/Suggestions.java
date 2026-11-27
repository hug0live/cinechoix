package fr.cinechoix;
import java.util.*;
import java.io.IOException;
final class Suggestions {
    interface Source {
        Page discover(int page,Movie.Filters filters)throws IOException;
        Page recommendations(int seed,int page)throws IOException;
        Movie details(int id,Movie.Filters filters)throws IOException;
    }
    static final class Page {
        final List<Movie> movies;final int totalPages;
        Page(List<Movie> movies,int totalPages){this.movies=movies;this.totalPages=totalPages;}
    }
    private static final class Stream {
        final int seed; final String title;int page=1,total=1;
        Stream(int seed,String title){this.seed=seed;this.title=title;}
        boolean done(){return page>total;}
    }
    private static final class Candidate {
        final Movie movie;final String reason;
        Candidate(Movie movie,String reason){this.movie=movie;this.reason=reason;}
    }
    private final Source source;
    private final List<Stream> related=new ArrayList<>();
    private final Stream discovery=new Stream(0,"");
    private final Set<Integer> seen=new HashSet<>(),likedIds=new HashSet<>(),historyExcluded=new HashSet<>();
    private final Map<Integer,Double> tastes=new HashMap<>();
    private final Map<Integer,String> shared;
    private final Deque<Candidate> pending=new ArrayDeque<>();
    // Keep a fetched batch until the screen accepts it; cancellation must not lose films.
    private final List<Movie> buffered=new ArrayList<>();
    void acknowledge(){buffered.clear();}
    private int cursor;private boolean preferRelated=true;
    Suggestions(Source source,History history){
        this(source,history,Collections.emptyMap());
    }
    Suggestions(Source source,History history,Map<Integer,String> shared){
        this.source=source;this.shared=shared;update(history);
        for(Map.Entry<Integer,String> entry:shared.entrySet()){
            Movie movie=new Movie(entry.getKey(),"");movie.sharedBy=entry.getValue();
            pending.add(new Candidate(movie,""));
        }
    }
    void update(History history){
        Map<Integer,String> liked=history.liked();likedIds.clear();likedIds.addAll(liked.keySet());
        historyExcluded.clear();historyExcluded.addAll(history.excluded());tastes.clear();
        // shortcut: legacy entries without genres stay neutral locally; enrich them if older feedback must be reweighted.
        for(History.Entry entry:history.entries.values()){
            double weight=entry.liked?3:entry.disliked?-3:entry.status.equals("rejected")?-1:0;
            for(int genre:entry.genres)tastes.merge(genre,weight/entry.genres.size(),Double::sum);
        }
        related.removeIf(s->!likedIds.contains(s.seed));
        Set<Integer> seeds=new HashSet<>();for(Stream s:related)seeds.add(s.seed);
        for(Map.Entry<Integer,String> entry:liked.entrySet())if(!seeds.contains(entry.getKey()))related.add(new Stream(entry.getKey(),entry.getValue()));
        sortPending();buffered.removeIf(m->likedIds.contains(m.id) || historyExcluded.contains(m.id));buffered.sort(ranking());
    }
    private double affinity(Movie movie){
        double score=0;for(int genre:movie.genres)score+=tastes.getOrDefault(genre,0.0);
        return movie.genres.isEmpty()?0:score/movie.genres.size();
    }
    Comparator<Movie> ranking(){
        return Comparator.comparing((Movie m)->m.sharedBy==null)
            .thenComparing(Comparator.comparingLong((Movie m)->Math.round(m.score()*2)).reversed())
            .thenComparing(Comparator.comparingDouble(this::affinity).reversed())
            .thenComparing(Comparator.comparingDouble(Movie::score).reversed())
            .thenComparing(m->m.release,Comparator.reverseOrder());
    }
    private void sortPending(){
        List<Candidate> sorted=new ArrayList<>(pending);Comparator<Movie> order=ranking();
        sorted.sort((a,b)->order.compare(a.movie,b.movie));pending.clear();pending.addAll(sorted);
    }
    private Stream relatedStream(){
        for(int i=0;i<related.size();i++){
            Stream s=related.get(cursor%related.size());cursor=(cursor+1)%related.size();if(!s.done())return s;
        }
        return null;
    }
    private Stream stream(){
        Stream s;
        if(preferRelated){s=relatedStream();if(s==null && !discovery.done())s=discovery;}
        else{s=discovery.done()?relatedStream():discovery;}
        preferRelated=!preferRelated;return s;
    }
    List<Movie> next(Movie.Filters filters,Set<Integer> excluded,String today,int count)throws IOException{
        if(!buffered.isEmpty())return new ArrayList<>(buffered);
        int requests=0,checked=0;
        while(buffered.size()<count && checked<16){
            try{
                if(Thread.currentThread().isInterrupted())throw new IOException("Recherche annulée.");
                if(pending.isEmpty()){
                    if(requests>=2)break;
                    while(requests<2){
                        if(Thread.currentThread().isInterrupted())throw new IOException("Recherche annulée.");
                        Stream s=stream();if(s==null)break;
                        Page page=s.seed==0?source.discover(s.page,filters):source.recommendations(s.seed,s.page);
                        requests++;
                        for(Movie m:page.movies)pending.add(new Candidate(m,s.seed==0?"Selon vos critères":"Parce que vous aimez "+s.title));
                        sortPending();s.total=Math.min(500,Math.max(0,page.totalPages));s.page++;
                    }
                    if(pending.isEmpty())break;
                    continue;
                }
                Candidate candidate=pending.peek();int id=candidate.movie.id;
                if(seen.contains(id) || excluded.contains(id) || historyExcluded.contains(id) || likedIds.contains(id)){pending.remove();continue;}
                checked++;
                Movie m;
                try{m=source.details(id,filters);}
                catch(IOException e){
                    if(!candidate.reason.isEmpty() || Thread.currentThread().isInterrupted())throw e;
                    pending.remove();continue;
                }
                pending.remove();seen.add(id);
                m.sharedBy=shared.get(id);
                if(m.matches(filters,today)){
                    if(!candidate.reason.isEmpty())m.reason=candidate.reason;
                    buffered.add(m);
                }
            }catch(IOException e){if(buffered.isEmpty())throw e;break;}
        }
        buffered.sort(ranking());return new ArrayList<>(buffered);
    }
    boolean exhausted(){
        if(!buffered.isEmpty() || !pending.isEmpty() || !discovery.done())return false;
        for(Stream s:related)if(!s.done())return false;
        return true;
    }
}
