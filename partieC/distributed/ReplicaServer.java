package distributed;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Un serveur du système distribué : il possède sa propre base (sa réplique)
 * et une horloge logique de Lamport.
 */
public class ReplicaServer {
    /** Une mise à jour estampillée par une horloge de Lamport (section 7 : ordonnancement). */
    public record UpdateEvent(int lamport, int serveurId, String serveur, String email) {
        @Override
        public String toString() {
            return "événement de " + serveur + " (horloge=" + lamport + ", email=" + email + ")";
        }
    }

    private final String nom;      // "A" ou "B"
    private final int id;          // 1 pour A, 2 pour B (départage deux horloges égales)
    private final Connection conn;
    private int lamportClock = 0;

    public ReplicaServer(String nom, int id, Connection conn) {
        this.nom = nom;
        this.id = id;
        this.conn = conn;
    }

    public String getNom() {
        return nom;
    }

    public int getId() {
        return id;
    }

    public Connection getConnection() {
        return conn;
    }

    // ---------- Horloge de Lamport (section 7) ----------
    public synchronized int incrementClock() {
        return ++lamportClock;
    }

    public synchronized void receiveEvent(int remoteClock) {
        lamportClock = Math.max(lamportClock, remoteClock) + 1;
    }

    public synchronized int getClock() {
        return lamportClock;
    }

    // ---------- Section 5 : mise à jour et lecture ----------
    /** Mise à jour du profil sur ce serveur (updateUserOnA du cours). */
    public void updateUser(String email) throws SQLException {
        majEmail(conn, email);
        System.out.println("[" + nom + "] Mise à jour : email = " + email);
    }

    public DatabaseClient.Profil lire() throws SQLException {
        return DatabaseClient.lireProfil(conn);
    }

    /** Lecture du profil sur ce serveur (readFromB du cours). */
    public void readUser() throws SQLException {
        DatabaseClient.Profil p = lire();
        System.out.println("[" + nom + "] Email lu : " + p.email() + " (version " + p.version() + ")");
    }

    /** UPDATE de base, sans affichage. */
    static void majEmail(Connection c, String email) throws SQLException {
        String sql = "UPDATE user_profile SET email=?, version=version+1 WHERE id=1";
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setString(1, email);
            st.executeUpdate();
        }
    }

    // ---------- Section 7 : événements ordonnés ----------
    public UpdateEvent creerEvenement(String email) {
        return new UpdateEvent(incrementClock(), id, nom, email);
    }

    /** Applique un événement ; s'il vient d'un autre serveur, l'horloge de Lamport est mise à jour. */
    public void appliquer(UpdateEvent e) throws SQLException {
        if (e.serveurId() != id) {
            receiveEvent(e.lamport());
        }
        updateUser(e.email());
    }

    // ---------- Section 10 : conflits d'écriture ----------
    /**
     * Lecture puis écriture de la version dans une transaction (modèle "lire, calculer, écrire").
     * Sans verrou, deux transactions lisent la même version et l'une des mises à jour est perdue.
     * Avec SELECT ... FOR UPDATE, la seconde transaction attend la fin de la première.
     */
    public static void majEmailLectureEcriture(Connection c, String email, boolean verrouSQL)
            throws SQLException, InterruptedException {
        c.setAutoCommit(false);
        try {
            int version;
            String lecture = "SELECT version FROM user_profile WHERE id=1" + (verrouSQL ? " FOR UPDATE" : "");
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(lecture)) {
                rs.next();
                version = rs.getInt(1);
            }
            Thread.sleep(300); // traitement entre la lecture et l'écriture
            try (PreparedStatement st = c.prepareStatement(
                    "UPDATE user_profile SET email=?, version=? WHERE id=1")) {
                st.setString(1, email);
                st.setInt(2, version + 1);
                st.executeUpdate();
            }
            c.commit();
        } catch (SQLException | InterruptedException e) {
            c.rollback();
            throw e;
        } finally {
            c.setAutoCommit(true);
        }
    }
}
