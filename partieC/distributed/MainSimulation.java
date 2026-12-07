package distributed;

import distributed.ReplicaServer.UpdateEvent;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * TP3 Partie C : cohérence dans un système distribué.
 * Deux serveurs (A et B), chacun avec sa base MySQL (replica_A, replica_B).
 *
 * Sans argument, les 7 scénarios sont exécutés l'un après l'autre.
 * Avec un ou plusieurs numéros en argument (par exemple "3" ou "1 2"), seuls ceux-là sont exécutés.
 */
public class MainSimulation {

    private static ReplicaServer serveurA;
    private static ReplicaServer serveurB;
    private static final Object LOCK = new Object();   // verrou Java (section 10)

    public static void main(String[] args) {
        Set<Integer> choix = new HashSet<>();
        for (String a : args) {
            choix.add(Integer.parseInt(a.trim()));
        }

        try (Connection connA = DatabaseClient.connecter("replica_A");
             Connection connB = DatabaseClient.connecter("replica_B")) {

            serveurA = new ReplicaServer("A", 1, connA);
            serveurB = new ReplicaServer("B", 2, connB);

            if (choix.isEmpty() || choix.contains(1)) scenario1Incoherence();
            if (choix.isEmpty() || choix.contains(2)) scenario2Propagation();
            if (choix.isEmpty() || choix.contains(3)) scenario3Ordonnancement();
            if (choix.isEmpty() || choix.contains(4)) scenario4Latence();
            if (choix.isEmpty() || choix.contains(5)) scenario5Partition();
            if (choix.isEmpty() || choix.contains(6)) scenario6ConflitsEcriture();
            if (choix.isEmpty() || choix.contains(7)) scenario7CoherenceEventuelle();

            System.out.println("\nFin de la simulation.");
        } catch (SQLException e) {
            System.out.println("Erreur SQL : " + e.getMessage());
            System.out.println("Vérifie que MySQL est démarré, que les bases replica_A et replica_B existent");
            System.out.println("(script partieC/schema.sql) et que db.properties contient le bon utilisateur et le bon mot de passe.");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ------------------------------------------------------------------
    // Utilitaires
    // ------------------------------------------------------------------
    private static void titre(String texte) {
        System.out.println("\n==================================================");
        System.out.println(texte);
        System.out.println("==================================================");
    }

    private static void pause(long ms) throws InterruptedException {
        Thread.sleep(ms);
    }

    private static void reinitialiser() throws SQLException {
        DatabaseClient.reinitialiser(serveurA.getConnection());
        DatabaseClient.reinitialiser(serveurB.getConnection());
    }

    private static void afficherEtats() throws SQLException {
        DatabaseClient.Profil a = serveurA.lire();
        DatabaseClient.Profil b = serveurB.lire();
        System.out.println("   [A] " + a.email() + " (version " + a.version() + ")");
        System.out.println("   [B] " + b.email() + " (version " + b.version() + ")");
        if (a.email().equals(b.email()) && a.version() == b.version()) {
            System.out.println("   => COHERENT : les deux répliques sont identiques");
        } else {
            System.out.println("   => INCOHERENT : les deux répliques sont différentes");
        }
    }

    // ------------------------------------------------------------------
    // 5. Incohérence des répliques (3.1)
    // ------------------------------------------------------------------
    private static void scenario1Incoherence() throws Exception {
        titre("5. Incohérence des répliques : update sur A, lecture immédiate sur B");
        reinitialiser();
        System.out.println("Etat initial :");
        afficherEtats();

        serveurA.updateUser("alice_new@mail.com");
        System.out.println("Lecture immédiate (la mise à jour n'a pas été propagée) :");
        serveurA.readUser();
        serveurB.readUser();
        System.out.println("=> B lit toujours l'ancienne valeur : les répliques sont incohérentes.");
    }

    // ------------------------------------------------------------------
    // 6. Problème de propagation (3.2)
    // ------------------------------------------------------------------
    private static void scenario2Propagation() throws Exception {
        titre("6. Propagation asynchrone toutes les 5 secondes");
        reinitialiser();
        UpdatePropagator propagator = new UpdatePropagator(5000, 0);
        propagator.start();

        serveurA.updateUser("alice_v2@mail.com");
        System.out.println("Lecture sur B AVANT la propagation :");
        serveurB.readUser();

        System.out.println("(attente de la propagation...)");
        pause(6000);
        System.out.println("Lecture sur B APRES la propagation :");
        serveurB.readUser();
        System.out.println("=> Avant la propagation, B contenait une donnée obsolète.");
        propagator.arreter();
        pause(300);
    }

    // ------------------------------------------------------------------
    // 7. Ordonnancement des opérations (3.3)
    // ------------------------------------------------------------------
    private static void scenario3Ordonnancement() throws Exception {
        titre("7. Ordonnancement : deux mises à jour simultanées, reçues dans le désordre");

        // Deux mises à jour simultanées : une sur A, une sur B
        reinitialiser();
        UpdateEvent e1 = serveurA.creerEvenement("email_de_A@mail.com");
        UpdateEvent e2 = serveurB.creerEvenement("email_de_B@mail.com");
        System.out.println("Evenement 1 : " + e1);
        System.out.println("Evenement 2 : " + e2);

        System.out.println("\n--- Sans horloge logique : chaque serveur applique dans l'ordre d'arrivée ---");
        // A applique e1 (locale) puis reçoit e2 ; B applique e2 (locale) puis reçoit e1 : ordre inversé
        serveurA.appliquer(e1);
        serveurB.appliquer(e2);
        serveurA.appliquer(e2);
        serveurB.appliquer(e1);
        afficherEtats();
        System.out.println("=> Divergence : A finit avec le dernier événement reçu, B aussi, mais ce n'est pas le même.");

        System.out.println("\n--- Avec horloge de Lamport : on applique d'abord l'événement le plus ancien ---");
        reinitialiser();
        List<UpdateEvent> ordre = new ArrayList<>(List.of(e1, e2));
        ordre.sort(Comparator.comparingInt(UpdateEvent::lamport).thenComparingInt(UpdateEvent::serveurId));
        System.out.println("Ordre total commun (horloge, puis identifiant du serveur) : " + ordre);
        for (UpdateEvent e : ordre) {
            serveurA.appliquer(e);
            serveurB.appliquer(e);
        }
        afficherEtats();
        System.out.println("=> Les deux répliques appliquent les événements dans le même ordre : plus de divergence.");
    }

    // ------------------------------------------------------------------
    // 8. Latence réseau (3.4)
    // ------------------------------------------------------------------
    private static void scenario4Latence() throws Exception {
        titre("8. Latence réseau variable (0 à 3 s) : plusieurs updates rapides sur A");
        reinitialiser();
        UpdatePropagator propagator = new UpdatePropagator(1000, 3000);
        propagator.start();

        for (int i = 1; i <= 3; i++) {
            serveurA.updateUser("rapide_" + i + "@mail.com");
            pause(300);
        }

        System.out.println("\nLecture de A et B chaque seconde :");
        for (int t = 1; t <= 8; t++) {
            pause(1000);
            System.out.println("t = " + t + " s");
            afficherEtats();
        }
        System.out.println("=> Pendant la latence, les lectures sur B sont incohérentes avec A.");
        propagator.arreter();
        pause(300);
    }

    // ------------------------------------------------------------------
    // 9. Pannes et partitions (3.5)
    // ------------------------------------------------------------------
    private static void scenario5Partition() throws Exception {
        titre("9. Partition réseau : la propagation est arrêtée puis relancée");
        reinitialiser();
        UpdatePropagator propagator = new UpdatePropagator(2000, 0);
        propagator.start();

        System.out.println("Réseau normal :");
        pause(2500);
        afficherEtats();

        System.out.println("\n>>> PARTITION : la propagation est arrêtée");
        propagator.partitionner();
        serveurA.updateUser("a1@mail.com");
        serveurA.updateUser("a2@mail.com");
        serveurB.updateUser("b1@mail.com");
        pause(2500);
        System.out.println("Pendant la partition (A et B ont été modifiés chacun de leur côté) :");
        afficherEtats();

        System.out.println("\n>>> RECONNEXION : la propagation reprend");
        propagator.reconnecter();
        pause(3000);
        afficherEtats();
        System.out.println("=> La mise à jour b1@mail.com faite sur B a été écrasée par la copie de A (écriture perdue).");
        System.out.println("   Sans mécanisme de résolution de conflits, la divergence disparaît mais une donnée est perdue.");
        propagator.arreter();
        pause(300);
    }

    // ------------------------------------------------------------------
    // 10. Conflits d'écriture (3.6)
    // ------------------------------------------------------------------
    private static void scenario6ConflitsEcriture() throws Exception {
        titre("10. Conflits d'écriture : deux threads modifient la même donnée");

        try (Connection c1 = DatabaseClient.connecter("replica_A");
             Connection c2 = DatabaseClient.connecter("replica_A")) {

            // --- Partie 1 : deux threads simultanés, résultat final non déterministe
            System.out.println("--- Deux threads écrivent en même temps (5 essais) ---");
            int gagnant1 = 0;
            for (int essai = 1; essai <= 5; essai++) {
                reinitialiser();
                Thread t1 = new Thread(() -> ecrire(c1, "email1@mail.com"));
                Thread t2 = new Thread(() -> ecrire(c2, "email2@mail.com"));
                t1.start();
                t2.start();
                t1.join();
                t2.join();
                String final_ = serveurA.lire().email();
                System.out.println("Essai " + essai + " : valeur finale = " + final_);
                if (final_.equals("email1@mail.com")) gagnant1++;
            }
            System.out.println("=> email1 a gagné " + gagnant1 + " fois, email2 " + (5 - gagnant1) + " fois.");
            if (gagnant1 == 0 || gagnant1 == 5) {
                System.out.println("   Même gagnant sur ces 5 essais, mais rien ne le garantit : le dernier à écrire dépend");
                System.out.println("   de l'ordonnancement des threads (relancer plusieurs fois pour voir l'autre résultat).");
            } else {
                System.out.println("   Le résultat final n'est pas déterministe : il dépend de l'ordre d'exécution des threads.");
            }

            // --- Partie 2 : mise à jour perdue (lire, calculer, écrire) et verrous
            System.out.println("\n--- Lecture puis écriture de la version (deux transactions) ---");
            System.out.println("Version de départ = 1, deux mises à jour : on attend la version 3.");

            lancerLectureEcriture(c1, c2, "SANS verrou", false, false);
            lancerLectureEcriture(c1, c2, "verrou SQL (SELECT ... FOR UPDATE)", true, false);
            lancerLectureEcriture(c1, c2, "verrou Java (synchronized)", false, true);
        }
    }

    private static void ecrire(Connection c, String email) {
        try {
            ReplicaServer.majEmail(c, email);
        } catch (SQLException e) {
            System.out.println("Erreur SQL : " + e.getMessage());
        }
    }

    private static void lancerLectureEcriture(Connection c1, Connection c2, String libelle,
                                              boolean verrouSQL, boolean verrouJava) throws Exception {
        reinitialiser();
        Thread t1 = new Thread(() -> lectureEcriture(c1, "email1@mail.com", verrouSQL, verrouJava));
        Thread t2 = new Thread(() -> lectureEcriture(c2, "email2@mail.com", verrouSQL, verrouJava));
        t1.start();
        t2.start();
        t1.join();
        t2.join();
        DatabaseClient.Profil p = serveurA.lire();
        System.out.println(libelle + " : version finale = " + p.version() + ", email = " + p.email()
                + (p.version() == 3 ? "   => OK, aucune mise à jour perdue"
                                    : "   => MISE A JOUR PERDUE (conflit d'écriture)"));
    }

    private static void lectureEcriture(Connection c, String email, boolean verrouSQL, boolean verrouJava) {
        try {
            if (verrouJava) {
                synchronized (LOCK) {
                    ReplicaServer.majEmailLectureEcriture(c, email, false);
                }
            } else {
                ReplicaServer.majEmailLectureEcriture(c, email, verrouSQL);
            }
        } catch (SQLException | InterruptedException e) {
            System.out.println("Erreur : " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // 11. Cohérence éventuelle (3.7)
    // ------------------------------------------------------------------
    private static void scenario7CoherenceEventuelle() throws Exception {
        titre("11. Cohérence éventuelle : mesure du délai de convergence");
        reinitialiser();
        UpdatePropagator propagator = new UpdatePropagator(3000, 1000);
        propagator.start();
        Random random = new Random();

        long total = 0;
        int mesures = 3;
        for (int i = 1; i <= mesures; i++) {
            pause(random.nextInt(3000));                 // la mise à jour tombe à un moment quelconque du cycle
            String nouveau = "converge_" + i + "@mail.com";

            serveurA.updateUser(nouveau);
            long debut = System.currentTimeMillis();
            System.out.println("Lecture immédiate sur B :");
            serveurB.readUser();

            while (!serveurB.lire().email().equals(nouveau)) {
                pause(100);
            }
            long delai = System.currentTimeMillis() - debut;
            total += delai;
            System.out.println("Lecture sur B après propagation :");
            serveurB.readUser();
            System.out.println("=> Mesure " + i + " : délai de convergence = " + delai + " ms\n");
        }
        System.out.println("Délai moyen de convergence sur " + mesures + " mesures : " + (total / mesures) + " ms");
        System.out.println("=> Le système devient cohérent, mais pas immédiatement (cohérence éventuelle).");
        propagator.arreter();
        pause(300);
    }
}
