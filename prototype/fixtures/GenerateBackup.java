package fr.cinechoix;

public final class GenerateBackup {
    public static void main(String[] args) throws Exception {
        Movie.Filters filters = new Movie.Filters();
        filters.providers.add(8);
        filters.maxRuntime = 120;
        History history = new History();
        history.classify(550, "Film de test", "seen");
        System.out.println(Backup.encode(filters, history));
    }
}
