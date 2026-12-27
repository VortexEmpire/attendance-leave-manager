package Sources;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

/**
 * Connexion à la base embarquée H2 (remplace MySQL, rien à installer).
 * Le fichier de base est créé dans le dossier utilisateur au premier
 * lancement, avec les tables et les données d'exemple d'origine.
 *
 * @author VortexEmpire
 */
public class JavaConnection {

    private static boolean initChecked = false;
    private static Connection shared;
    private static java.nio.channels.FileChannel canalVerrou;
    private static java.nio.channels.FileLock verrouInstance;

    /**
     * Une seule instance a la fois : un deuxieme lancement est refuse
     * proprement (message base inaccessible) au lieu de copier une
     * sauvegarde pendant que la base est ouverte, ou de courir contre
     * la premiere instance sur les absences automatiques du jour.
     * Le verrou tombe tout seul a la fermeture du logiciel.
     */
    private static void verrouillerInstance(Path dir) throws Exception {
        if (verrouInstance != null) return; // deja nous, meme processus
        canalVerrou = java.nio.channels.FileChannel.open(
                dir.resolve("app.lock"),
                java.nio.file.StandardOpenOption.CREATE,
                java.nio.file.StandardOpenOption.WRITE);
        try {
            verrouInstance = canalVerrou.tryLock();
        } catch (java.nio.channels.OverlappingFileLockException e) {
            verrouInstance = null;
        }
        if (verrouInstance == null)
            throw new IllegalStateException("Logiciel deja ouvert");
    }

    public static synchronized Connection connectDb() {
        try {
            if (shared != null && !shared.isClosed()) {
                return shared;
            }
            Class.forName("org.h2.Driver");
            Path dir = Paths.get(System.getProperty("user.home"), ".pointage-conge");
            Files.createDirectories(dir);
            verrouillerInstance(dir);
            sauvegardeQuotidienne(dir);
            String file = dir.resolve("pointagedb").toString().replace('\\', '/');
            String url = "jdbc:h2:file:" + file
                    + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE";
            Connection conn = DriverManager.getConnection(url, "sa", "");
            if (!initChecked) {
                initIfNeeded(conn);
                initChecked = true;
            }
            shared = conn;
            return conn;
        } catch (Exception e) {
            throw new IllegalStateException("Base de données inaccessible : " + e.getMessage(), e);
        }
    }

    /** Copie de secours du fichier de base, une par jour (avant ouverture). */
    private static void sauvegardeQuotidienne(Path dir) {
        try {
            Path base = dir.resolve("pointagedb.mv.db");
            if (!Files.isRegularFile(base) || Files.size(base) == 0) return;
            String jour = java.time.LocalDate.now().toString();
            Path copie = dir.resolve("pointagedb-backup-" + jour + ".mv.db");
            if (!Files.exists(copie)) {
                // Copie atomique : une copie interrompue ne compte pas
                // comme sauvegarde du jour.
                Path temporaire = dir.resolve("pointagedb-backup-" + jour + ".tmp");
                Files.copy(base, temporaire,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                Files.move(temporaire, copie,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            }
            // Ne garder que les 7 plus récentes (date de modification,
            // pas le nom : horloge reculée sans effet).
            try (var flux = Files.list(dir)) {
                var copies = flux
                        .filter(f -> f.getFileName().toString()
                                .startsWith("pointagedb-backup-")
                                && f.getFileName().toString().endsWith(".mv.db"))
                        .sorted(java.util.Comparator.comparingLong(f -> {
                            try { return Files.getLastModifiedTime(f).toMillis(); }
                            catch (Exception e) { return 0L; }
                        })).toList();
                for (int i = 0; i + 7 < copies.size(); i++)
                    Files.deleteIfExists(copies.get(i));
            }
        } catch (Exception ignored) {
            // La sauvegarde ne doit jamais empêcher le lancement.
        }
    }

    private static void initIfNeeded(Connection conn) throws Exception {
        boolean exists;
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT COUNT(*) FROM information_schema.tables "
                     + "WHERE LOWER(table_name) = 'employe'")) {
            rs.next();
            exists = rs.getInt(1) > 0;
        }
        String sql;
        try (InputStream in = JavaConnection.class.getResourceAsStream("/db/init.sql")) {
            if (in == null) {
                throw new IllegalStateException("Ressource introuvable : /db/init.sql");
            }
            sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        try (Statement st = conn.createStatement()) {
            for (String stmt : sql.split(";")) {
                String s = stmt.trim();
                if (s.isEmpty()) continue;
                // Tables créées si absentes (répare une base partielle),
                // données d'exemple seulement au tout premier lancement.
                if (s.regionMatches(true, 0, "CREATE", 0, 6) || !exists) {
                    st.execute(s);
                }
            }
        } catch (Exception e) {
            // Jamais de DROP destructeur : si l'initialisation échoue, on
            // le signale et on garde les données telles quelles.
            throw e;
        }
    }
}
