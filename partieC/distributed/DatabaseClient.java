package distributed;

import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

/** Accès JDBC aux deux bases MySQL (replica_A et replica_B). */
public class DatabaseClient {

    // ===== PARAMETRES MySQL =====
    // Lus dans le fichier "db.properties" placé à la racine du projet (non envoyé sur GitHub) :
    //     db.user=root
    //     db.password=ton_mot_de_passe
    // Si le fichier est absent, les valeurs par défaut ci-dessous sont utilisées.
    private static final Properties CONFIG = chargerConfig();

    public static final String HOTE = lire("db.host", "localhost");
    public static final int PORT = Integer.parseInt(lire("db.port", "3306"));
    public static final String UTILISATEUR = lire("db.user", "root");
    public static final String MOT_DE_PASSE = lire("db.password", "");
    // ============================

    private static Properties chargerConfig() {
        Properties p = new Properties();
        try (FileInputStream in = new FileInputStream("db.properties")) {
            p.load(in);
        } catch (IOException e) {
            // fichier absent : valeurs par défaut
        }
        return p;
    }

    private static String lire(String cle, String defaut) {
        return CONFIG.getProperty(cle, defaut).trim();
    }

    /** Contenu de la ligne id=1 de user_profile. */
    public record Profil(String name, String email, int version) {
    }

    public static Connection connecter(String base) throws SQLException {
        String url = "jdbc:mysql://" + HOTE + ":" + PORT + "/" + base
                + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
        return DriverManager.getConnection(url, UTILISATEUR, MOT_DE_PASSE);
    }

    public static Profil lireProfil(Connection c) throws SQLException {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM user_profile WHERE id=1")) {
            if (rs.next()) {
                return new Profil(rs.getString("name"), rs.getString("email"), rs.getInt("version"));
            }
            return new Profil("(absent)", "(absent)", 0);
        }
    }

    /** Remet la ligne id=1 dans son état initial (Alice, version 1). */
    public static void reinitialiser(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.executeUpdate("INSERT INTO user_profile(id, name, email, version) "
                    + "VALUES (1, 'Alice', 'alice@mail.com', 1) "
                    + "ON DUPLICATE KEY UPDATE name='Alice', email='alice@mail.com', version=1");
        }
    }
}
