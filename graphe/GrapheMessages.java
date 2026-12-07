import java.io.PrintWriter;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Mesure du nombre de messages en fonction du nombre de processus.
 * Même algorithme que LamportDistributedMutex (sans panne ni perte),
 * exécuté pour plusieurs valeurs de N pendant une durée fixe.
 */
public class GrapheMessages {

    private static final int[] VALEURS_N = {2, 3, 4, 5, 6, 8};
    private static final int DUREE_MS = 15000; // durée de simulation pour chaque N

    static class CanalReseau {
        private final Random random = new Random();
        final AtomicInteger compteurMessages = new AtomicInteger(0);
        final AtomicInteger nbEntreesSC = new AtomicInteger(0);

        public void envoyerMessage(Processus dest, Message msg) {
            compteurMessages.incrementAndGet();
            int delai = 300 + random.nextInt(500);
            new Thread(() -> {
                try {
                    Thread.sleep(delai);
                    dest.recevoirMessage(msg);
                } catch (InterruptedException ignored) {
                }
            }).start();
        }
    }

    enum TypeMessage { REQUEST, REPLY, RELEASE }

    static class Message {
        TypeMessage type;
        int horloge;
        int idSource;

        Message(TypeMessage type, int horloge, int idSource) {
            this.type = type;
            this.horloge = horloge;
            this.idSource = idSource;
        }
    }

    static class Processus implements Runnable {
        int id;
        int horlogeLamport = 0;
        CanalReseau canal;
        List<Processus> autres;
        volatile boolean enPanne = false;

        Queue<Message> fileRequetes = new ConcurrentLinkedQueue<>();
        Set<Integer> reponsesRecues = ConcurrentHashMap.newKeySet();

        Processus(int id, CanalReseau canal) {
            this.id = id;
            this.canal = canal;
        }

        private void incrementerHorloge() { horlogeLamport++; }

        private void majHorloge(int autreHorloge) {
            horlogeLamport = Math.max(horlogeLamport, autreHorloge) + 1;
        }

        void diffuserMessage(TypeMessage type) {
            incrementerHorloge();
            Message msg = new Message(type, horlogeLamport, id);
            for (Processus p : autres) {
                if (!p.enPanne) canal.envoyerMessage(p, msg);
            }
        }

        synchronized void recevoirMessage(Message msg) {
            if (enPanne) return;
            majHorloge(msg.horloge);
            switch (msg.type) {
                case REQUEST:
                    fileRequetes.add(msg);
                    canal.envoyerMessage(trouverProcessus(msg.idSource), new Message(TypeMessage.REPLY, horlogeLamport, id));
                    break;
                case REPLY:
                    reponsesRecues.add(msg.idSource);
                    break;
                case RELEASE:
                    fileRequetes.removeIf(m -> m.idSource == msg.idSource);
                    break;
            }
        }

        private Processus trouverProcessus(int id) {
            return autres.stream().filter(p -> p.id == id).findFirst().orElse(null);
        }

        void demanderSectionCritique() throws InterruptedException {
            if (enPanne) return;
            incrementerHorloge();
            fileRequetes.add(new Message(TypeMessage.REQUEST, horlogeLamport, id));
            reponsesRecues.clear();
            diffuserMessage(TypeMessage.REQUEST);

            while (reponsesRecues.size() < autres.size()) {
                if (enPanne) return;
                Thread.sleep(200);
            }
            while (true) {
                if (enPanne) return;
                Message premier = fileRequetes.peek();
                if (premier != null && premier.idSource == id) break;
                Thread.sleep(100);
            }

            canal.nbEntreesSC.incrementAndGet();
            Thread.sleep(1000 + new Random().nextInt(1000)); // section critique
            fileRequetes.removeIf(m -> m.idSource == id);
            diffuserMessage(TypeMessage.RELEASE);
        }

        @Override
        public void run() {
            try {
                while (!enPanne) {
                    demanderSectionCritique();
                    Thread.sleep(2000);
                }
            } catch (InterruptedException ignored) {
            }
        }
    }

    public static void main(String[] args) throws Exception {
        List<String> lignes = new ArrayList<>();
        lignes.add("N,messages,entrees_SC,messages_par_entree");

        for (int n : VALEURS_N) {
            CanalReseau canal = new CanalReseau();
            List<Processus> tous = new ArrayList<>();
            for (int i = 1; i <= n; i++) tous.add(new Processus(i, canal));
            for (Processus p : tous) p.autres = new ArrayList<>(tous);
            for (Processus p : tous) new Thread(p).start();

            Thread.sleep(DUREE_MS);

            int messages = canal.compteurMessages.get();
            int entrees = canal.nbEntreesSC.get();
            for (Processus p : tous) p.enPanne = true; // arrêt de la simulation

            double parEntree = entrees > 0 ? (double) messages / entrees : 0;
            String ligne = n + "," + messages + "," + entrees + "," + String.format(Locale.US, "%.1f", parEntree);
            lignes.add(ligne);
            System.out.println("N=" + n + " -> " + messages + " messages, " + entrees + " entrées en SC");
            Thread.sleep(3000); // laisser les anciens threads se terminer
        }

        System.out.println("\n===== RÉSULTATS (CSV) =====");
        for (String l : lignes) System.out.println(l);
        try (PrintWriter pw = new PrintWriter("resultats.csv")) {
            for (String l : lignes) pw.println(l);
        }
        System.out.println("Fichier resultats.csv écrit dans : " + new java.io.File("resultats.csv").getAbsolutePath());
        System.exit(0);
    }
}