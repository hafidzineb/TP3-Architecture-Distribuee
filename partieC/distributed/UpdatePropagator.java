package distributed;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Random;

/**
 * Réplication asynchrone : toutes les "intervalleMs" millisecondes, copie la ligne de A vers B.
 * Peut simuler une latence variable (section 8) et une partition réseau (section 9).
 */
public class UpdatePropagator extends Thread {
    private final long intervalleMs;
    private final int latenceMaxMs;                 // 0 = pas de latence supplémentaire
    private final Random random = new Random();
    private volatile boolean actif = true;
    private volatile boolean partition = false;     // true = réseau coupé, plus de propagation

    public UpdatePropagator(long intervalleMs, int latenceMaxMs) {
        this.intervalleMs = intervalleMs;
        this.latenceMaxMs = latenceMaxMs;
        setDaemon(true);
    }

    @Override
    public void run() {
        // connexions propres au thread de propagation (pas partagées avec le thread principal)
        try (Connection source = DatabaseClient.connecter("replica_A");
             Connection cible = DatabaseClient.connecter("replica_B")) {
            while (actif) {
                Thread.sleep(intervalleMs);           // propagation périodique (latence du cours)
                if (latenceMaxMs > 0) {
                    Thread.sleep(random.nextInt(latenceMaxMs));   // latence réseau variable
                }
                if (!actif) break;
                if (partition) {
                    System.out.println("[Propagation] partition réseau : mise à jour non propagée");
                    continue;
                }
                propagate(source, cible);
            }
        } catch (InterruptedException e) {
            // arrêt demandé
        } catch (SQLException e) {
            System.out.println("[Propagation] erreur SQL : " + e.getMessage());
        }
    }

    private void propagate(Connection source, Connection cible) throws SQLException {
        System.out.println("[Propagation] Propagation vers B...");
        // copier la ligne de A vers B
        try (Statement st = source.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM user_profile WHERE id=1")) {
            if (rs.next()) {
                try (PreparedStatement up = cible.prepareStatement(
                        "UPDATE user_profile SET name=?, email=?, version=? WHERE id=1")) {
                    up.setString(1, rs.getString("name"));
                    up.setString(2, rs.getString("email"));
                    up.setInt(3, rs.getInt("version"));
                    up.executeUpdate();
                }
            }
        }
    }

    /** Simule une partition réseau : la propagation est suspendue (section 9). */
    public void partitionner() {
        partition = true;
    }

    /** Fin de la partition : la propagation reprend. */
    public void reconnecter() {
        partition = false;
    }

    public void arreter() {
        actif = false;
        interrupt();
    }
}
