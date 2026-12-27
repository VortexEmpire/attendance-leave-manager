package Sources;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Accès aux données H2, mêmes tables que l'original. */
public final class Dao {
    private final Connection conn = JavaConnection.connectDb();
    // Cache feries/exceptions : estJourOuvre est appele jour par jour
    // (quota, paie, synchronisation), sans cache c'etait 2 requetes/jour.
    private java.util.Set<java.time.LocalDate> feriesCache;
    private java.util.Map<java.time.LocalDate, Boolean> exceptionsCache;
    // Restauration de sauvegarde detectee via le journal hors base :
    // absences automatiques suspendues jusqu'a validation.
    private boolean restaurationEnAttente;
    private int dernierNumeroJournal;
    private final java.util.List<String> fichesManquantes = new ArrayList<>();
    private String periodePerdue;

    public Dao() {
        try {
            migrer();
            synchroniserAbsencesConges();
            // Anti-doublon en base : un seul pointage par employé et par jour
            // (les dates sont normalisées à minuit par la synchronisation).
            maj("CREATE UNIQUE INDEX IF NOT EXISTS idx_pointage_emp_jour "
                    + "ON pointage(numemp, datepointage)");
            maj("CREATE INDEX IF NOT EXISTS idx_conge_emp ON conge(numemp)");
            maj("CREATE INDEX IF NOT EXISTS idx_pointage_date "
                    + "ON pointage(datepointage)");
            detecterRestauration();
        } catch (SQLException ex) {
            // Ne pas ouvrir le logiciel sur un schéma cassé en silence :
            // l'écran de démarrage affiche le message base inaccessible.
            throw new IllegalStateException("Migration base impossible", ex);
        }
    }

    private interface Travail<T> { T run() throws SQLException; }

    /** Transaction atomique : tout ou rien (coupure, erreur en plein milieu). */
    private synchronized <T> T enTransaction(Travail<T> travail) throws SQLException {
        if (!conn.getAutoCommit()) return travail.run(); // déjà en transaction
        conn.setAutoCommit(false);
        try {
            T resultat = travail.run();
            conn.commit();
            return resultat;
        } catch (SQLException | RuntimeException ex) {
            conn.rollback();
            throw ex;
        } finally {
            conn.setAutoCommit(true);
        }
    }

    /** Migration douce : nouvelles colonnes/tables sans perte de données. */
    private void migrer() throws SQLException {
        maj("ALTER TABLE employe ADD COLUMN IF NOT EXISTS date_embauche DATE");
        maj("ALTER TABLE employe ADD COLUMN IF NOT EXISTS date_sortie DATE");
        maj("ALTER TABLE conge ADD COLUMN IF NOT EXISTS type VARCHAR(20) DEFAULT 'ANNUEL'");
        maj("UPDATE conge SET type = 'UNKNOWN' WHERE LOWER(motif) IN "
                + "('unknown','inconnu','unbekannt')");
        maj("UPDATE conge SET type = 'ANNUEL' WHERE type IS NULL");
        maj("CREATE TABLE IF NOT EXISTS holiday (date DATE PRIMARY KEY, "
                + "libelle VARCHAR(64) NOT NULL)");
        // Exception par date : ouvre=true force jour ouvré, false force non ouvré.
        maj("CREATE TABLE IF NOT EXISTS day_exception (date DATE PRIMARY KEY, "
                + "ouvre BOOLEAN NOT NULL)");
        maj("CREATE TABLE IF NOT EXISTS fiche_paie (numemp VARCHAR(32) NOT NULL, "
                + "annee INT NOT NULL, mois INT NOT NULL, salaire_mois INT NOT NULL, "
                + "jours_deduits INT NOT NULL, net INT NOT NULL, "
                + "PRIMARY KEY (numemp, annee, mois))");
        // Situation 1 (Claude) : jours decomptes figes a la saisie.
        maj("ALTER TABLE conge ADD COLUMN IF NOT EXISTS decompte VARCHAR(4000)");
        // Situation 4 : conge annule par archivage, jamais efface.
        maj("ALTER TABLE conge ADD COLUMN IF NOT EXISTS statut VARCHAR(20) DEFAULT 'ACTIF'");
        maj("UPDATE conge SET statut = 'ACTIF' WHERE statut IS NULL");
        // Situation 2 : regularisation apres fiche figee.
        maj("ALTER TABLE fiche_paie ADD COLUMN IF NOT EXISTS regularisation INT DEFAULT 0");
        maj("ALTER TABLE fiche_paie ADD COLUMN IF NOT EXISTS regul_detail VARCHAR(500)");
        // Maquette Claude 27 dec. : detail des retenues par type, fige aussi.
        maj("ALTER TABLE fiche_paie ADD COLUMN IF NOT EXISTS jours_unknown INT");
        maj("ALTER TABLE fiche_paie ADD COLUMN IF NOT EXISTS jours_sans_solde INT");
        maj("CREATE TABLE IF NOT EXISTS regularisation (id INT AUTO_INCREMENT PRIMARY KEY, "
                + "numemp VARCHAR(32) NOT NULL, annee_origine INT NOT NULL, "
                + "mois_origine INT NOT NULL, montant INT NOT NULL, "
                + "appliquee_annee INT, appliquee_mois INT)");
        // Situation 3 : Cancel apres Present restaure le conge annule.
        maj("CREATE TABLE IF NOT EXISTS restauration_conge (numemp VARCHAR(32) NOT NULL, "
                + "jour DATE NOT NULL, snapshot VARCHAR(8000) NOT NULL, "
                + "PRIMARY KEY (numemp, jour))");
        // Situation 4 : archivage reversible.
        maj("CREATE TABLE IF NOT EXISTS archivage_journal (numemp VARCHAR(32) PRIMARY KEY, "
                + "date_sortie DATE NOT NULL, snapshot VARCHAR(16000), "
                + "pointages VARCHAR(8000))");
        // Backfill decompte des conges existants : fige a partir de maintenant.
        for (Conge c : conges())
            if (c.decompte() == null)
                maj("UPDATE conge SET decompte = ? WHERE numconge = ?",
                        calculerDecompte(c), c.num());
        // Un congé maladie/maternité peut dépasser 30 jours calendaires :
        // retirer l'ancienne contrainte nbrjr BETWEEN 1 AND 30.
        java.util.List<String> aRetirer = new ArrayList<>();
        try (PreparedStatement ps = ps("SELECT tc.constraint_name, cc.check_clause "
                + "FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS tc "
                + "JOIN INFORMATION_SCHEMA.CHECK_CONSTRAINTS cc "
                + "ON cc.constraint_name = tc.constraint_name "
                + "WHERE LOWER(tc.table_name) = 'conge' AND tc.constraint_type = 'CHECK'");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String clause = rs.getString(2);
                if (clause != null && clause.toLowerCase().contains("nbrjr"))
                    aRetirer.add(rs.getString(1));
            }
        } catch (SQLException ignored) { }
        for (String nom : aRetirer) {
            try { maj("ALTER TABLE conge DROP CONSTRAINT \"" + nom + "\""); }
            catch (SQLException ignored) { }
        }
    }

    public static boolean estWeekEnd(java.time.LocalDate jour) {
        return jour.getDayOfWeek() == java.time.DayOfWeek.SATURDAY
                || jour.getDayOfWeek() == java.time.DayOfWeek.SUNDAY;
    }

    /** Recherche insensible à la casse, aux accents et aux apostrophes. */
    static String normaliser(String texte) {
        if (texte == null) return "";
        return java.text.Normalizer.normalize(texte, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace("\u2019", "").replace("\u02BC", "").replace("'", "")
                .replace("ß", "ss").replace("ẞ", "ss")
                .replace("œ", "oe").replace("Œ", "oe")
                .replace("æ", "ae").replace("Æ", "ae")
                .toLowerCase();
    }

    public record Employe(String num, String nom, String prenom, String poste, int salaire,
                          String embauche, String sortie) {
        public Employe(String num, String nom, String prenom, String poste, int salaire) {
            this(num, nom, prenom, poste, salaire, null, null);
        }
        public boolean archive() {
            return sortie != null && java.time.LocalDate.parse(sortie)
                    .isBefore(java.time.LocalDate.now());
        }
    }
    public record Conge(String num, String emp, String empNom, String motif, int jours,
                        String demande, String retour, String type, String decompte) {
        public Conge(String num, String emp, String empNom, String motif, int jours,
                     String demande, String retour, String type) {
            this(num, emp, empNom, motif, jours, demande, retour, type, null);
        }
        public Conge(String num, String emp, String empNom, String motif, int jours,
                     String demande, String retour) {
            this(num, emp, empNom, motif, jours, demande, retour,
                    motif != null && motif.equalsIgnoreCase("unknown") ? "UNKNOWN" : "ANNUEL",
                    null);
        }
        public Conge avecDecompte(String d) {
            return new Conge(num, emp, empNom, motif, jours, demande, retour, type, d);
        }
    }
    public record ResultatArchivage(boolean ok, int unknownRetires,
                                    int congesAnnules, int joursExces, int quota) {}
    public record InfosRestauration(boolean enAttente, int dernierNumeroJournal,
                                    java.util.List<String> fichesManquantes,
                                    String periodePerdue) {}
    public record Holiday(String date, String libelle) {}
    public record FichePaie(String emp, int annee, int mois, int salaireMois,
                            int joursDeduits, int net, boolean provisoire, boolean figee,
                            int regularisation, String regulDetail,
                            int joursUnknown, int joursSansSolde) {
        public FichePaie(String emp, int annee, int mois, int salaireMois,
                         int joursDeduits, int net, boolean provisoire, boolean figee,
                         int regularisation, String regulDetail) {
            // Ancienne fiche figee sans detail par type : -1 = inconnu.
            this(emp, annee, mois, salaireMois, joursDeduits, net, provisoire, figee,
                    regularisation, regulDetail, -1, -1);
        }
        public FichePaie(String emp, int annee, int mois, int salaireMois,
                         int joursDeduits, int net, boolean provisoire, boolean figee) {
            this(emp, annee, mois, salaireMois, joursDeduits, net, provisoire, figee,
                    0, null, -1, -1);
        }
    }
    public record Pointage(int num, String date, String emp, String empNom, String valeur) {
        public Pointage(int num, String date, String emp, String valeur) {
            this(num, date, emp, null, valeur);
        }
    }

    private PreparedStatement ps(String sql, Object... args) throws SQLException {
        PreparedStatement p = conn.prepareStatement(sql);
        for (int i = 0; i < args.length; i++) p.setObject(i + 1, args[i]);
        return p;
    }

    private int maj(String sql, Object... args) throws SQLException {
        try (PreparedStatement p = ps(sql, args)) {
            return p.executeUpdate();
        }
    }

    private boolean existe(String sql, Object... args) throws SQLException {
        try (PreparedStatement p = ps(sql, args); ResultSet rs = p.executeQuery()) {
            return rs.next();
        }
    }

    // ---- Journal hors base (situation 5) ----
    private java.nio.file.Path journalExterne() {
        return java.nio.file.Paths.get(System.getProperty("user.home"),
                ".pointage-conge", "journal-externe.txt");
    }

    private void ecrireJournal(String ligne) {
        try {
            java.nio.file.Path f = journalExterne();
            java.nio.file.Files.createDirectories(f.getParent());
            java.nio.file.Files.writeString(f,
                    ligne + "|" + java.time.LocalDateTime.now() + "\n",
                    java.nio.file.StandardOpenOption.CREATE,
                    java.nio.file.StandardOpenOption.APPEND);
        } catch (Exception ignored) { }
    }

    private java.util.List<String> lireJournal() {
        try {
            java.nio.file.Path f = journalExterne();
            if (!java.nio.file.Files.isRegularFile(f)) return java.util.List.of();
            return java.nio.file.Files.readAllLines(f);
        } catch (Exception e) { return java.util.List.of(); }
    }

    private int dernierNumeroJournalLu() {
        int max = 0;
        for (String ligne : lireJournal()) {
            String[] f = ligne.split("\\|");
            if (f.length >= 2 && f[0].equals("EMP"))
                max = Math.max(max, suffixeNumerique(f[1]));
        }
        return max;
    }

    /** Base restauree plus ancienne que le journal : numeros deja
     *  attribues ou fiches deja emises absents de la base. */
    private void detecterRestauration() throws SQLException {
        java.util.Set<String> ack = new java.util.HashSet<>();
        java.util.Map<String, String> fichesJournal = new java.util.LinkedHashMap<>();
        String premierePerdue = null;
        for (String ligne : lireJournal()) {
            String[] f = ligne.split("\\|");
            if (f.length >= 2 && f[0].equals("ACK")) ack.add(f[1]);
            if (f.length >= 5 && f[0].equals("FICHE")) {
                String cle = f[1] + "|" + f[2] + "|" + f[3];
                fichesJournal.put(cle, ligne);
            }
        }
        dernierNumeroJournal = dernierNumeroJournalLu();
        int maxBase = 0;
        for (Employe e : employes())
            maxBase = Math.max(maxBase, suffixeNumerique(e.num()));
        try (PreparedStatement ps = ps("SELECT prochain FROM compteur_employe WHERE id = 1");
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) maxBase = Math.max(maxBase, rs.getInt(1) - 1);
        } catch (SQLException ignored) { }
        boolean numeroPerdu = dernierNumeroJournal > maxBase
                && !ack.contains("EMP" + dernierNumeroJournal);
        fichesManquantes.clear();
        for (var e : fichesJournal.entrySet()) {
            String[] f = e.getKey().split("\\|");
            boolean enBase = existe("SELECT 1 FROM fiche_paie WHERE numemp = ? "
                    + "AND annee = ? AND mois = ?", f[0],
                    Integer.parseInt(f[1]), Integer.parseInt(f[2]));
            if (!enBase && !ack.contains("FICHE" + e.getKey())) {
                fichesManquantes.add(e.getKey().replace("|", " "));
                String[] lf = e.getValue().split("\\|");
                if (lf.length >= 6 && premierePerdue == null)
                    premierePerdue = lf[5].substring(0, Math.min(10, lf[5].length()));
            }
        }
        if (numeroPerdu && premierePerdue == null) {
            for (String ligne : lireJournal()) {
                String[] f = ligne.split("\\|");
                if (f.length >= 3 && f[0].equals("EMP")
                        && suffixeNumerique(f[1]) > maxBase) {
                    premierePerdue = f[2].substring(0, Math.min(10, f[2].length()));
                    break;
                }
            }
        }
        periodePerdue = premierePerdue;
        restaurationEnAttente = numeroPerdu || !fichesManquantes.isEmpty();
    }

    public InfosRestauration infosRestauration() {
        return new InfosRestauration(restaurationEnAttente, dernierNumeroJournal,
                java.util.List.copyOf(fichesManquantes), periodePerdue);
    }

    /** Validation apres restauration : numerotation relancee apres le
     *  journal, fiches manquantes signalees une fois, absences reprises. */
    public void validerRestauration() throws SQLException {
        enTransaction(() -> {
            if (dernierNumeroJournal > 0) {
                maj("CREATE TABLE IF NOT EXISTS compteur_employe "
                        + "(id INT PRIMARY KEY, prochain INT NOT NULL)");
                Integer prochain = null;
                try (PreparedStatement ps = ps(
                        "SELECT prochain FROM compteur_employe WHERE id = 1");
                     ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) prochain = rs.getInt(1);
                }
                int cible = dernierNumeroJournal + 1;
                if (prochain == null)
                    maj("INSERT INTO compteur_employe (id, prochain) VALUES (1, ?)",
                            cible);
                else if (prochain < cible)
                    maj("UPDATE compteur_employe SET prochain = ? WHERE id = 1",
                            cible);
                ecrireJournal("ACK|EMP" + dernierNumeroJournal);
            }
            for (String f : fichesManquantes)
                ecrireJournal("ACK|FICHE" + f.replace(" ", "|"));
            restaurationEnAttente = false;
            fichesManquantes.clear();
            return null;
        });
        initialiserUnknownAujourdhui();
    }

    // ---- Employés ----
    public List<Employe> employes() throws SQLException {
        List<Employe> out = new ArrayList<>();
        try (PreparedStatement p = ps("SELECT * FROM employe ORDER BY numemp");
             ResultSet rs = p.executeQuery()) {
            while (rs.next()) out.add(lireEmploye(rs));
        }
        out.sort(java.util.Comparator.comparingInt(
                (Employe e) -> suffixeNumerique(e.num())).thenComparing(Employe::num));
        return out;
    }

    private static int suffixeNumerique(String num) {
        if (num == null) return Integer.MAX_VALUE;
        String chiffres = num.replaceAll("^\\D+", "");
        try { return chiffres.isEmpty() ? Integer.MAX_VALUE
                : Integer.parseInt(chiffres); }
        catch (NumberFormatException e) { return Integer.MAX_VALUE; }
    }

    public List<Employe> chercherEmployes(String q) throws SQLException {
        String recherche = normaliser(q.trim());
        List<Employe> out = new ArrayList<>();
        for (Employe e : employes()) {
            String texte = normaliser(e.prenom() + " " + e.nom() + " " + e.num()
                    + " " + e.poste() + " "
                    + (e.embauche() == null ? "" : e.embauche() + " "
                            + MainFrame.affichageDate(e.embauche())) + " "
                    + (e.sortie() == null ? "" : e.sortie() + " "
                            + MainFrame.affichageDate(e.sortie())));
            boolean ok = true;
            for (String mot : recherche.split("\\s+")) {
                if (mot.isEmpty()) continue;
                // Chaque mot doit correspondre : texte, ou salaire pour un
                // mot en chiffres ("jane 800", "800 doe", "800 000").
                String chiffres = mot.replaceAll("[\\u00A0\\u202F\\u2009_]", "");
                boolean motOk = texte.contains(mot)
                        || (chiffres.matches("\\d+")
                            && String.valueOf(e.salaire()).contains(chiffres));
                if (!motOk) { ok = false; break; }
            }
            // "800 000" tape en deux mots : les chiffres colles trouvent aussi.
            if (!ok) {
                String colles = recherche.replaceAll("[\\s\\u00A0\\u202F\\u2009_]", "");
                ok = colles.matches("\\d+")
                        && String.valueOf(e.salaire()).contains(colles);
            }
            if (ok) out.add(e);
        }
        return out;
    }

    public Employe employe(String num) throws SQLException {
        try (PreparedStatement p = ps("SELECT * FROM employe WHERE numemp = ?", num);
             ResultSet rs = p.executeQuery()) {
            return rs.next() ? lireEmploye(rs) : null;
        }
    }

    private Employe lireEmploye(ResultSet rs) throws SQLException {
        java.sql.Date emb = null, sor = null;
        try { emb = rs.getDate("date_embauche"); } catch (SQLException ignored) { }
        try { sor = rs.getDate("date_sortie"); } catch (SQLException ignored) { }
        return new Employe(rs.getString("numemp"), rs.getString("nom"),
                rs.getString("prenom"), rs.getString("poste"), rs.getInt("salaire"),
                emb == null ? null : emb.toString(), sor == null ? null : sor.toString());
    }

    /**
     * Génère le prochain numéro d'employé (E04, E05...), jamais réutilisé :
     * compteur persistant en base, initialisé après le plus grand numéro existant.
     */
    public synchronized String genererNumeroEmploye() throws SQLException {
        maj("CREATE TABLE IF NOT EXISTS compteur_employe (id INT PRIMARY KEY, prochain INT NOT NULL)");
        Integer prochain = null;
        try (PreparedStatement p = ps("SELECT prochain FROM compteur_employe WHERE id = 1");
             ResultSet rs = p.executeQuery()) {
            if (rs.next()) prochain = rs.getInt(1);
        }
        int max = 0;
        for (Employe e : employes()) {
            String n = e.num() == null ? "" : e.num().trim();
            if (n.length() > 1 && (n.charAt(0) == 'E' || n.charAt(0) == 'e')) {
                try { max = Math.max(max, Integer.parseInt(n.substring(1))); }
                catch (NumberFormatException ignored) { }
            }
        }
        int suivant = Math.max(prochain == null ? 1 : prochain, max + 1);
        suivant = Math.max(suivant, dernierNumeroJournalLu() + 1);
        String numero;
        do {
            numero = String.format("E%02d", suivant++);
        } while (employe(numero) != null);
        if (prochain == null) {
            maj("INSERT INTO compteur_employe (id, prochain) VALUES (1, ?)", suivant);
        } else {
            maj("UPDATE compteur_employe SET prochain = ? WHERE id = 1", suivant);
        }
        ecrireJournal("EMP|" + numero);
        return numero;
    }

    /** @return false si le numéro existe déjà */
    public boolean ajouterEmploye(Employe e) throws SQLException {
        if (employe(e.num()) != null) return false;
        maj("INSERT INTO employe (numemp, nom, prenom, poste, salaire, date_embauche, date_sortie)"
                + " VALUES (?,?,?,?,?,?,?)",
                e.num(), e.nom(), e.prenom(), e.poste(), e.salaire(),
                e.embauche() == null ? null : java.sql.Date.valueOf(e.embauche()),
                e.sortie() == null ? null : java.sql.Date.valueOf(e.sortie()));
        // Ajouté en cours de journée ouvrée : même règle qu'au lancement,
        // absent sans motif aujourd'hui tant qu'il n'est pas pointé présent.
        try { initialiserUnknownAujourdhui(); } catch (SQLException ignored) { }
        return true;
    }

    /**
     * Modifie l'employé {@code ancienNum} (peut renommer le numéro, les congés
     * et pointages suivent). @return false si introuvable ou nouveau numéro pris
     */
    public boolean modifierEmploye(String ancienNum, Employe e) throws SQLException {
        if (employe(ancienNum) == null) return false;
        if (!ancienNum.equals(e.num()) && employe(e.num()) != null) return false;
        boolean auto = conn.getAutoCommit();
        conn.setAutoCommit(false);
        try {
            maj("UPDATE employe SET numemp=?, nom=?, prenom=?, poste=?, salaire=?,"
                    + " date_embauche=?, date_sortie=? WHERE numemp=?",
                    e.num(), e.nom(), e.prenom(), e.poste(), e.salaire(),
                    e.embauche() == null ? null : java.sql.Date.valueOf(e.embauche()),
                    e.sortie() == null ? null : java.sql.Date.valueOf(e.sortie()), ancienNum);
            if (!ancienNum.equals(e.num())) {
                maj("UPDATE conge SET numemp=? WHERE numemp=?", e.num(), ancienNum);
                maj("UPDATE pointage SET numemp=? WHERE numemp=?", e.num(), ancienNum);
                maj("UPDATE fiche_paie SET numemp=? WHERE numemp=?", e.num(), ancienNum);
                maj("UPDATE regularisation SET numemp=? WHERE numemp=?", e.num(), ancienNum);
                maj("UPDATE restauration_conge SET numemp=? WHERE numemp=?", e.num(), ancienNum);
                maj("UPDATE archivage_journal SET numemp=? WHERE numemp=?", e.num(), ancienNum);
            }
            // Modifier embauche/sortie ne doit pas laisser conges et
            // pointages hors contrat (meme regle que l'archivage).
            nettoyerHorsContrat(e);
            synchroniserAbsencesConges();
            reconcilerRegularisations(e.num());
            conn.commit();
        } catch (SQLException ex) {
            conn.rollback();
            throw ex;
        } finally {
            conn.setAutoCommit(auto);
        }
        try { initialiserUnknownAujourdhui(); } catch (SQLException ignored) { }
        return true;
    }

    /** Nombre de congés/pointages qu'un nouvel embauche/sortie retirerait. */
    public int compterHorsContrat(Employe e) throws SQLException {
        int n = 0;
        for (Pointage pt : pointages()) {
            if (!pt.emp().equals(e.num()) || pt.date() == null
                    || pt.date().length() < 10) continue;
            java.time.LocalDate j = java.time.LocalDate.parse(pt.date().substring(0, 10));
            if (!actifLe(e, j)) n++;
        }
        for (Conge c : conges()) {
            if (!c.emp().equals(e.num())) continue;
            java.time.LocalDate debut;
            try { debut = java.time.LocalDate.parse(c.demande()); }
            catch (RuntimeException ex) { continue; }
            java.time.LocalDate retour = debut.plusDays(c.jours());
            boolean tronque = (e.embauche() != null
                    && debut.isBefore(java.time.LocalDate.parse(e.embauche())))
                    || (e.sortie() != null && retour.isAfter(
                            java.time.LocalDate.parse(e.sortie()).plusDays(1)));
            if (tronque) n++;
        }
        return n;
    }

    /** Retire/tronque conges et pointages hors periode de contrat. */
    private void nettoyerHorsContrat(Employe e) throws SQLException {
        if (e.embauche() != null) {
            java.time.LocalDate emb = java.time.LocalDate.parse(e.embauche());
            maj("DELETE FROM pointage WHERE numemp = ? AND CAST(datepointage AS DATE) < ?",
                    e.num(), java.sql.Date.valueOf(emb));
        }
        if (e.sortie() != null) {
            java.time.LocalDate sor = java.time.LocalDate.parse(e.sortie());
            maj("DELETE FROM pointage WHERE numemp = ? AND CAST(datepointage AS DATE) > ?",
                    e.num(), java.sql.Date.valueOf(sor));
        }
        for (Conge c : conges()) {
            if (!c.emp().equals(e.num())) continue;
            java.time.LocalDate debut = java.time.LocalDate.parse(c.demande());
            java.time.LocalDate retour = debut.plusDays(c.jours());
            java.time.LocalDate nd = debut, nr = retour;
            if (e.embauche() != null) {
                java.time.LocalDate emb = java.time.LocalDate.parse(e.embauche());
                if (nd.isBefore(emb)) nd = emb;
            }
            if (e.sortie() != null) {
                java.time.LocalDate limite = java.time.LocalDate.parse(e.sortie()).plusDays(1);
                if (nr.isAfter(limite)) nr = limite;
            }
            if (!nd.isBefore(nr) || joursOuvres(nd, nr) == 0) {
                if (!nd.equals(debut) || !nr.equals(retour))
                    maj("DELETE FROM conge WHERE numconge = ?", c.num());
            } else if (!nd.equals(debut) || !nr.equals(retour)) {
                maj("UPDATE conge SET nbrjr = ?, datedemande = ?, dateretour = ?,"
                        + " decompte = ? WHERE numconge = ?",
                        (int) java.time.temporal.ChronoUnit.DAYS.between(nd, nr),
                        nd.toString(), nr.toString(),
                        decompteIntersection(c, nd, nr), c.num());
            }
        }
    }

    public boolean supprimerEmploye(String num) throws SQLException {
        if (employe(num) == null) return false;
        boolean auto = conn.getAutoCommit();
        conn.setAutoCommit(false);
        try {
            maj("DELETE FROM conge WHERE numemp = ?", num);
            maj("DELETE FROM pointage WHERE numemp = ?", num);
            maj("DELETE FROM fiche_paie WHERE numemp = ?", num);
            maj("DELETE FROM regularisation WHERE numemp = ?", num);
            maj("DELETE FROM restauration_conge WHERE numemp = ?", num);
            maj("DELETE FROM archivage_journal WHERE numemp = ?", num);
            maj("DELETE FROM employe WHERE numemp = ?", num);
            conn.commit();
            return true;
        } catch (SQLException ex) {
            conn.rollback();
            throw ex;
        } finally {
            conn.setAutoCommit(auto);
        }
    }

    // ---- Congés ----
    private String typeConge(ResultSet rs) {
        try {
            String t = rs.getString("type");
            if (t != null && !t.isBlank()) return t.trim().toUpperCase();
        } catch (SQLException ignored) { }
        try { return motifInconnu(rs.getString("motif")) ? "UNKNOWN" : "ANNUEL"; }
        catch (SQLException ex) { return "ANNUEL"; }
    }

    public boolean estUnknown(Conge c) {
        return "UNKNOWN".equalsIgnoreCase(c.type()) || motifInconnu(c.motif());
    }

    public List<Conge> conges() throws SQLException {
        List<Conge> out = new ArrayList<>();
        try (PreparedStatement p = ps("SELECT c.*, e.prenom, e.nom FROM conge c"
                + " LEFT JOIN employe e ON e.numemp = c.numemp "
                + "WHERE COALESCE(c.statut,'ACTIF') = 'ACTIF' ORDER BY c.numconge");
             ResultSet rs = p.executeQuery()) {
            while (rs.next()) {
                String demande = rs.getDate("datedemande") == null ? ""
                        : rs.getDate("datedemande").toString();
                String retour = rs.getDate("dateretour") == null ? ""
                        : rs.getDate("dateretour").toString();
                int jours = rs.getInt("nbrjr");
                // Ancienne base : si nbrjr contredit les dates, les dates
                // gagnent partout (affichage, quota, pointage, paie).
                try {
                    long entre = java.time.temporal.ChronoUnit.DAYS.between(
                            java.time.LocalDate.parse(demande),
                            java.time.LocalDate.parse(retour));
                    if (entre >= 1) jours = (int) entre;
                } catch (RuntimeException ignored) { }
                String decompte = null;
                try { decompte = rs.getString("decompte"); }
                catch (SQLException ignored) { }
                out.add(new Conge(rs.getString("numconge"), rs.getString("numemp"),
                        ((rs.getString("prenom") == null ? "" : rs.getString("prenom")) + " "
                                + (rs.getString("nom") == null ? "" : rs.getString("nom"))).trim(),
                        rs.getString("motif"), jours, demande, retour, typeConge(rs),
                        decompte));
            }
        }
        out.sort(java.util.Comparator.comparingInt(
                (Conge c) -> suffixeNumerique(c.num())).thenComparing(Conge::num));
        return out;
    }

    /** Jours decomptes a la saisie (quota annuel / retenue sans solde /
     *  absence sans motif) : liste de dates ISO. Un changement de
     *  calendrier ulterieur ne peut que diminuer ce decompte, jamais
     *  l'augmenter (samedi devenu travaille, quota plein). */
    public String calculerDecompte(Conge c) throws SQLException {
        String type = c.type() == null ? "ANNUEL" : c.type().toUpperCase();
        if (!type.equals("ANNUEL") && !type.equals("SANS_SOLDE")
                && !type.equals("UNKNOWN")) return "";
        java.time.LocalDate debut;
        try { debut = java.time.LocalDate.parse(c.demande()); }
        catch (RuntimeException e) { return ""; }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < c.jours(); i++) {
            java.time.LocalDate j = debut.plusDays(i);
            if (estJourOuvre(j)) {
                if (sb.length() > 0) sb.append(',');
                sb.append(j);
            }
        }
        return sb.toString();
    }

    /** Dates decomptes encore ouvrees aujourd'hui (peut diminuer). */
    public java.util.List<java.time.LocalDate> datesDecomptees(Conge c)
            throws SQLException {
        java.util.List<java.time.LocalDate> out = new ArrayList<>();
        String d = c.decompte() == null ? calculerDecompte(c) : c.decompte();
        if (d == null || d.isBlank()) return out;
        for (String part : d.split(",")) {
            try {
                java.time.LocalDate j = java.time.LocalDate.parse(part.trim());
                if (estJourOuvre(j)) out.add(j);
            } catch (RuntimeException ignored) { }
        }
        return out;
    }

    /** Nombre de jours affiches/decomptes d'un conge. */
    public int joursDecomptes(Conge c) throws SQLException {
        String type = c.type() == null ? "ANNUEL" : c.type().toUpperCase();
        if (type.equals("MALADIE") || type.equals("MATERNITE"))
            return joursOuvres(java.time.LocalDate.parse(c.demande()),
                    java.time.LocalDate.parse(c.retour()));
        return datesDecomptees(c).size();
    }

    private String decompteIntersection(Conge c, java.time.LocalDate debut,
                                        java.time.LocalDate retour)
            throws SQLException {
        StringBuilder sb = new StringBuilder();
        String d = c.decompte() == null ? calculerDecompte(c) : c.decompte();
        if (d != null && !d.isBlank())
            for (String part : d.split(",")) {
                java.time.LocalDate j = java.time.LocalDate.parse(part.trim());
                if (!j.isBefore(debut) && j.isBefore(retour)) {
                    if (sb.length() > 0) sb.append(',');
                    sb.append(j);
                }
            }
        return sb.toString();
    }

    /** Conges annules par archivage (statut ANNULE, conserves en base). */
    public List<Conge> congesAnnules(String emp) throws SQLException {
        List<Conge> out = new ArrayList<>();
        try (PreparedStatement p = ps("SELECT c.*, e.prenom, e.nom FROM conge c"
                + " LEFT JOIN employe e ON e.numemp = c.numemp "
                + "WHERE COALESCE(c.statut,'ACTIF') = 'ANNULE' AND c.numemp = ? "
                + "ORDER BY c.datedemande", emp);
             ResultSet rs = p.executeQuery()) {
            while (rs.next()) {
                String demande = rs.getDate("datedemande") == null ? ""
                        : rs.getDate("datedemande").toString();
                String retour = rs.getDate("dateretour") == null ? ""
                        : rs.getDate("dateretour").toString();
                int jours = (int) java.time.temporal.ChronoUnit.DAYS.between(
                        java.time.LocalDate.parse(demande),
                        java.time.LocalDate.parse(retour));
                out.add(new Conge(rs.getString("numconge"), rs.getString("numemp"),
                        ((rs.getString("prenom") == null ? "" : rs.getString("prenom")) + " "
                                + (rs.getString("nom") == null ? "" : rs.getString("nom"))).trim(),
                        rs.getString("motif"), jours, demande, retour, typeConge(rs),
                        rs.getString("decompte")));
            }
        }
        return out;
    }

    public boolean congeExiste(String num) throws SQLException {
        return existe("SELECT 1 FROM conge WHERE numconge = ?", num);
    }

    /** Numéro de congé interne, jamais affiché, jamais réutilisé. */
    public synchronized String genererNumeroConge() throws SQLException {
        maj("CREATE TABLE IF NOT EXISTS compteur_conge (id INT PRIMARY KEY, prochain INT NOT NULL)");
        Integer prochain = null;
        try (PreparedStatement p = ps("SELECT prochain FROM compteur_conge WHERE id = 1");
             ResultSet rs = p.executeQuery()) {
            if (rs.next()) prochain = rs.getInt(1);
        }
        int max = 0;
        for (Conge c : conges()) {
            String n = c.num() == null ? "" : c.num().trim();
            if (n.length() > 1 && (n.charAt(0) == 'C' || n.charAt(0) == 'c')) {
                try { max = Math.max(max, Integer.parseInt(n.substring(1))); }
                catch (NumberFormatException ignored) { }
            }
        }
        int suivant = Math.max(prochain == null ? 1 : prochain, max + 1);
        String numero;
        do { numero = String.format("C%02d", suivant++); } while (congeExiste(numero));
        if (prochain == null) maj("INSERT INTO compteur_conge (id, prochain) VALUES (1, ?)", suivant);
        else maj("UPDATE compteur_conge SET prochain = ? WHERE id = 1", suivant);
        return numero;
    }

    /** Le numéro entrant ne doit pas être regénéré pendant la découpe
     *  d'un unknown chevauchant (collision de clé primaire). */
    private void reserverNumeroConge(String num) throws SQLException {
        if (num == null || num.length() < 2
                || (num.charAt(0) != 'C' && num.charAt(0) != 'c')) return;
        int suffixe;
        try { suffixe = Integer.parseInt(num.substring(1).trim()); }
        catch (NumberFormatException e) { return; }
        maj("CREATE TABLE IF NOT EXISTS compteur_conge (id INT PRIMARY KEY, prochain INT NOT NULL)");
        Integer prochain = null;
        try (PreparedStatement p = ps("SELECT prochain FROM compteur_conge WHERE id = 1");
             ResultSet rs = p.executeQuery()) {
            if (rs.next()) prochain = rs.getInt(1);
        }
        if (prochain == null)
            maj("INSERT INTO compteur_conge (id, prochain) VALUES (1, ?)", suffixe + 1);
        else if (prochain <= suffixe)
            maj("UPDATE compteur_conge SET prochain = ? WHERE id = 1", suffixe + 1);
    }

    /** Un vrai congé remplace les unknown de sa période (absence justifiée
     *  après coup, ou congé saisi le matin même) au lieu d'être refusé. */
    private void retirerUnknownChevauchant(Conge c, String exclureNum)
            throws SQLException {
        if (estUnknown(c)) return;
        java.time.LocalDate debut = java.time.LocalDate.parse(c.demande());
        // Seuls les jours justifies sont retires : un unknown de 5 jours
        // justifie 1 jour garde les 4 autres jours.
        for (int i = 0; i < c.jours(); i++) {
            java.time.LocalDate j = debut.plusDays(i);
            Conge couvrant = congeCouvrant(c.emp(), j.toString());
            if (couvrant != null && estUnknown(couvrant)
                    && (exclureNum == null || !exclureNum.equals(couvrant.num())))
                annulerCongeJourInterne(c.emp(), j.toString());
        }
    }

    /** Certificat maladie/maternite pendant un conge annuel ou sans
     *  solde : le certificat remplace la partie chevauchante, le reste
     *  est decoupe en segments exacts (avant/apres). */
    private void decouperChevauchementsCertificat(Conge c, String exclureNum)
            throws SQLException {
        String type = c.type() == null ? "" : c.type().toUpperCase();
        if (!type.equals("MALADIE") && !type.equals("MATERNITE")) return;
        java.time.LocalDate debut = java.time.LocalDate.parse(c.demande());
        java.time.LocalDate retour = debut.plusDays(c.jours());
        for (Conge x : conges()) {
            if (!x.emp().equals(c.emp())) continue;
            if (exclureNum != null && exclureNum.equals(x.num())) continue;
            if (estUnknown(x)) continue;
            String xt = x.type() == null ? "ANNUEL" : x.type().toUpperCase();
            if (!xt.equals("ANNUEL") && !xt.equals("SANS_SOLDE")) continue;
            java.time.LocalDate xd = java.time.LocalDate.parse(x.demande());
            java.time.LocalDate xr = xd.plusDays(x.jours());
            if (!xd.isBefore(retour) || !debut.isBefore(xr)) continue;
            maj("DELETE FROM conge WHERE numconge = ?", x.num());
            boolean avant = xd.isBefore(debut) && joursOuvres(xd, debut) > 0;
            boolean apres = retour.isBefore(xr) && joursOuvres(retour, xr) > 0;
            if (avant)
                insererConge(new Conge(x.num(), x.emp(), null, x.motif(),
                        (int) java.time.temporal.ChronoUnit.DAYS.between(xd, debut),
                        xd.toString(), debut.toString(), x.type(),
                        decompteIntersection(x, xd, debut)));
            if (apres)
                insererConge(new Conge(avant ? genererNumeroConge() : x.num(),
                        x.emp(), null, x.motif(),
                        (int) java.time.temporal.ChronoUnit.DAYS.between(retour, xr),
                        retour.toString(), xr.toString(), x.type(),
                        decompteIntersection(x, retour, xr)));
        }
    }

    /** Vrai si le chevauchement est un certificat remplacant un annuel. */
    public boolean chevauchementRemplacable(String emp, String debutIso, int jours,
                                           String exclureNum, String type)
            throws SQLException {
        String t = type == null ? "" : type.toUpperCase();
        if (!t.equals("MALADIE") && !t.equals("MATERNITE")) return false;
        java.time.LocalDate debut = java.time.LocalDate.parse(debutIso);
        java.time.LocalDate retour = debut.plusDays(jours);
        boolean trouve = false;
        for (Conge x : conges()) {
            if (!x.emp().equals(emp) || estUnknown(x)) continue;
            if (exclureNum != null && exclureNum.equals(x.num())) continue;
            java.time.LocalDate xd = java.time.LocalDate.parse(x.demande());
            java.time.LocalDate xr = xd.plusDays(x.jours());
            if (!xd.isBefore(retour) || !debut.isBefore(xr)) continue;
            String xt = x.type() == null ? "ANNUEL" : x.type().toUpperCase();
            if (!xt.equals("ANNUEL") && !xt.equals("SANS_SOLDE")) return false;
            trouve = true;
        }
        return trouve;
    }

    private void insererConge(Conge c) throws SQLException {
        String decompte = c.decompte() != null ? c.decompte() : calculerDecompte(c);
        maj("INSERT INTO conge (numconge, numemp, motif, nbrjr, datedemande, dateretour, type, decompte, statut)"
                + " VALUES (?,?,?,?,?,?,?,?, 'ACTIF')",
                c.num(), c.emp(), c.motif(), c.jours(), c.demande(), c.retour(),
                c.type() == null ? "ANNUEL" : c.type(), decompte);
    }

    /** @return false si numéro déjà pris ou employé introuvable */
    public boolean ajouterConge(Conge c) throws SQLException {
        return enTransaction(() -> {
            if (congeExiste(c.num()) || employe(c.emp()) == null) return false;
            reserverNumeroConge(c.num());
            retirerUnknownChevauchant(c, null);
            decouperChevauchementsCertificat(c, null);
            insererConge(c);
            synchroniserAbsencesConges();
            reconcilerRegularisations(c.emp());
            return true;
        });
    }

    public boolean modifierConge(String ancienNum, Conge c) throws SQLException {
        Conge avant = null;
        for (Conge x : conges()) if (x.num().equals(ancienNum)) avant = x;
        boolean ok = enTransaction(() -> {
            if (!congeExiste(ancienNum) || employe(c.emp()) == null) return false;
            if (!ancienNum.equals(c.num()) && congeExiste(c.num())) return false;
            retirerUnknownChevauchant(c, ancienNum);
            decouperChevauchementsCertificat(c, ancienNum);
            Conge avantC = null;
            for (Conge x : conges()) if (x.num().equals(ancienNum)) avantC = x;
            // Decompte fige conserve si dates/type inchanges ; sinon
            // nouvelle saisie, decompte recalcule au calendrier du jour.
            String decompte = c.decompte();
            if (decompte == null && avantC != null
                    && avantC.demande().equals(c.demande())
                    && avantC.retour().equals(c.retour())
                    && String.valueOf(avantC.type()).equalsIgnoreCase(
                            String.valueOf(c.type())))
                decompte = avantC.decompte();
            if (decompte == null) decompte = calculerDecompte(c);
            boolean fait = maj("UPDATE conge SET numconge=?, numemp=?, motif=?, nbrjr=?, datedemande=?,"
                    + " dateretour=?, type=?, decompte=? WHERE numconge=?",
                    c.num(), c.emp(), c.motif(), c.jours(), c.demande(), c.retour(),
                    c.type() == null ? "ANNUEL" : c.type(), decompte, ancienNum) > 0;
            if (fait) {
                synchroniserAbsencesConges();
                reconcilerRegularisations(c.emp());
                if (avantC != null && !avantC.emp().equals(c.emp()))
                    reconcilerRegularisations(avantC.emp());
            }
            return fait;
        });
        // Déplacé hors d'aujourd'hui : l'employé redevient absent sans
        // motif aujourd'hui, comme au lancement, sans attendre demain.
        if (ok && avant != null && !estUnknown(avant)
                && congeCouvrant(avant.emp(), java.time.LocalDate.now().toString()) == null) {
            try { initialiserUnknownAujourdhui(); } catch (SQLException ignored) { }
        }
        return ok;
    }

    public boolean supprimerConge(String num) throws SQLException {
        Conge avant = null;
        for (Conge x : conges()) if (x.num().equals(num)) avant = x;
        Conge supprime = avant;
        boolean ok = enTransaction(() -> {
            boolean fait = maj("DELETE FROM conge WHERE numconge = ?", num) > 0;
            if (fait) {
                synchroniserAbsencesConges();
                if (supprime != null) reconcilerRegularisations(supprime.emp());
            }
            return fait;
        });
        if (ok && supprime != null && !estUnknown(supprime)) {
            try { initialiserUnknownAujourdhui(); } catch (SQLException ignored) { }
        }
        return ok;
    }

    /** Jours de congé d'un employé pour une année, découpés par année civile. */
    private int joursCongesAnnee(String emp, int annee, String exclureNum)
            throws SQLException {
        int total = 0;
        for (Conge c : conges()) {
            if (!c.emp().equals(emp)) continue;
            // Seul le congé ANNUEL consomme le quota, en jours ouvrés.
            if (!"ANNUEL".equalsIgnoreCase(c.type())) continue;
            if (exclureNum != null && exclureNum.equals(c.num())) continue;
            for (java.time.LocalDate j : datesDecomptees(c))
                if (j.getYear() == annee) total++;
        }
        return total;
    }

    /**
     * Limite annuelle : 30 jours de congé au total par employé et par an.
     * @return {année, jours restants max} si dépassement, sinon null
     */
    /** Un même jour de congé ne peut pas exister deux fois pour un employé. */
    public boolean congeChevauche(String emp, String debutIso, int jours,
                                  String exclureNum) throws SQLException {
        java.time.LocalDate debut = java.time.LocalDate.parse(debutIso);
        java.util.Set<java.time.LocalDate> nouveaux = new java.util.HashSet<>();
        for (int i = 0; i < jours; i++) nouveaux.add(debut.plusDays(i));
        for (Conge c : conges()) {
            if (!c.emp().equals(emp)) continue;
            if (estUnknown(c)) continue; // remplacés par le vrai congé
            if (exclureNum != null && exclureNum.equals(c.num())) continue;
            java.time.LocalDate d = java.time.LocalDate.parse(c.demande());
            for (int i = 0; i < c.jours(); i++)
                if (nouveaux.contains(d.plusDays(i))) return true;
        }
        return false;
    }

    public int[] depassementLimiteConges(String emp, String debutIso, int jours,
                                         String exclureNum) throws SQLException {
        java.time.LocalDate debut = java.time.LocalDate.parse(debutIso);
        java.util.Map<Integer, Integer> parAnnee = new java.util.TreeMap<>();
        for (int i = 0; i < jours; i++) {
            java.time.LocalDate j = debut.plusDays(i);
            if (estJourOuvre(j)) parAnnee.merge(j.getYear(), 1, Integer::sum);
        }
        for (var e : parAnnee.entrySet()) {
            int quota = quotaAnnuel(emp, e.getKey());
            int deja = joursCongesAnnee(emp, e.getKey(), exclureNum);
            if (deja + e.getValue() > quota)
                return new int[]{e.getKey(), Math.max(0, quota - deja)};
        }
        return null;
    }

    public boolean estEnConge(String emp, String dateIso) throws SQLException {
        for (Conge c : conges()) {
            if (!c.emp().equals(emp)) continue;
            java.time.LocalDate d = java.time.LocalDate.parse(dateIso);
            java.time.LocalDate debut = java.time.LocalDate.parse(c.demande());
            if (!d.isBefore(debut) && d.isBefore(debut.plusDays(c.jours()))) return true;
        }
        return false;
    }

    public boolean pointageExiste(String emp, String dateIso) throws SQLException {
        return existe("SELECT 1 FROM pointage WHERE numemp = ? "
                + "AND CAST(datepointage AS DATE) = ?", emp, dateIso);
    }

    /**
     * Pointages automatiques des congés : chaque jour de congé (début inclus,
     * retour exclu, = nombre de jours) a un pointage marqué absent.
     * Supprime aussi les heures : seule la date compte dans cette version.
     */
    public synchronized void synchroniserAbsencesConges() throws SQLException {
        java.util.Set<String> absencesVoulues = new java.util.HashSet<>();
        for (Conge c : conges()) {
            java.time.LocalDate debut;
            try { debut = java.time.LocalDate.parse(c.demande()); }
            catch (RuntimeException ex) { continue; }
            Employe emp = employe(c.emp());
            for (int i = 0; i < c.jours(); i++) {
                java.time.LocalDate j = debut.plusDays(i);
                // Jour non ouvré ou hors contrat : aucune absence.
                if (!estJourOuvre(j)) continue;
                if (emp != null && !actifLe(emp, j)) continue;
                absencesVoulues.add(c.emp() + "|" + j);
            }
        }
        // Doublons legacy même employé/même jour : le présent gagne sur
        // l'absent, quelle que soit l'heure enregistrée.
        java.util.Map<String, Pointage> gardes = new java.util.HashMap<>();
        for (Pointage pt : pointages()) {
            if (pt.date() == null || pt.date().length() < 10) continue;
            String cle = pt.emp() + "|" + pt.date().substring(0, 10);
            Pointage garde = gardes.get(cle);
            boolean present = estPresent(pt.valeur());
            if (garde == null) gardes.put(cle, pt);
            else if (present && !estPresent(garde.valeur())) {
                supprimerPointage(garde.num());
                gardes.put(cle, pt);
            } else supprimerPointage(pt.num());
        }
        java.util.Set<String> vus = new java.util.HashSet<>();
        for (Pointage pt : gardes.values()) {
            String jour = pt.date().substring(0, 10);
            String cle = pt.emp() + "|" + jour;
            boolean absent = !estPresent(pt.valeur());
            vus.add(cle);
            if (absencesVoulues.contains(cle)) {
                if (!absent) maj("UPDATE pointage SET pointage='non', "
                        + "datepointage=? WHERE numpointage=?", jour + " 00:00:00", pt.num());
                else if (!pt.date().endsWith("00:00:00"))
                    maj("UPDATE pointage SET datepointage=? WHERE numpointage=?",
                            jour + " 00:00:00", pt.num());
            } else if (absent) {
                // Absent hors congé : les absences viennent uniquement des congés.
                supprimerPointage(pt.num());
                vus.remove(cle);
            } else if (!pt.date().endsWith("00:00:00")) {
                maj("UPDATE pointage SET datepointage=? WHERE numpointage=?",
                        jour + " 00:00:00", pt.num());
            }
        }
        for (String cle : absencesVoulues) {
            if (vus.contains(cle)) continue;
            String[] parties = cle.split("\\|", 2);
            maj("INSERT INTO pointage (datepointage, numemp, pointage) VALUES (?,?,?)",
                    parties[1] + " 00:00:00", parties[0], "non");
        }
    }

    // ---- Pointages ----
    public List<Pointage> pointages() throws SQLException {
        List<Pointage> out = new ArrayList<>();
        try (PreparedStatement p = ps("SELECT pt.numpointage, pt.datepointage, pt.numemp, "
                + "pt.pointage, e.prenom AS emp_prenom, e.nom AS emp_nom "
                + "FROM pointage pt LEFT JOIN employe e ON e.numemp = pt.numemp "
                + "ORDER BY pt.datepointage, pt.numemp");
             ResultSet rs = p.executeQuery()) {
            while (rs.next()) {
                java.sql.Timestamp ts = rs.getTimestamp("datepointage");
                String date = ts == null ? ""
                        : ts.toLocalDateTime().format(
                                java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
                String empNom = rs.getString("emp_prenom") == null ? rs.getString("numemp")
                        : rs.getString("emp_prenom") + " " + rs.getString("emp_nom");
                out.add(new Pointage(rs.getInt("numpointage"), date,
                        rs.getString("numemp"), empNom, rs.getString("pointage")));
            }
        }
        return out;
    }

    /** @return numéro généré, ou -1 si employé introuvable */
    public int ajouterPointage(Pointage p) throws SQLException {
        if (employe(p.emp()) == null) return -1;
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO pointage (datepointage, numemp, pointage) VALUES (?,?,?)",
                java.sql.Statement.RETURN_GENERATED_KEYS)) {
            ps.setObject(1, p.date()); ps.setObject(2, p.emp()); ps.setObject(3, p.valeur());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                return rs.next() ? rs.getInt(1) : -1;
            }
        }
    }

    public boolean modifierPointage(Pointage p) throws SQLException {
        if (employe(p.emp()) == null) return false;
        return maj("UPDATE pointage SET datepointage=?, numemp=?, pointage=? WHERE numpointage=?",
                p.date(), p.emp(), p.valeur(), p.num()) > 0;
    }

    public boolean supprimerPointage(int num) throws SQLException {
        return maj("DELETE FROM pointage WHERE numpointage = ?", num) > 0;
    }

    /** Valeur pointage legacy : casse, espaces et langues tolérés. */
    static boolean estPresent(String valeur) {
        if (valeur == null) return false;
        String v = valeur.trim().toLowerCase();
        return v.equals("oui") || v.equals("yes") || v.equals("ja");
    }

    public Conge congeCouvrant(String emp, String dateIso) throws SQLException {
        // Chevauchement legacy réel + unknown : le réel gagne pour décider
        // (présent refusé, motif affiché), l'unknown ne masque rien.
        Conge unknown = null;
        java.time.LocalDate d = java.time.LocalDate.parse(dateIso);
        for (Conge c : conges()) {
            if (!c.emp().equals(emp)) continue;
            java.time.LocalDate debut;
            try { debut = java.time.LocalDate.parse(c.demande()); }
            catch (RuntimeException ex) { continue; }
            if (!d.isBefore(debut) && d.isBefore(debut.plusDays(c.jours()))) {
                if (!estUnknown(c)) return c;
                if (unknown == null) unknown = c;
            }
        }
        return unknown;
    }

    /** Unknown couvrant ce jour, même si un congé réel le chevauche. */
    private Conge unknownCouvrant(String emp, String dateIso) throws SQLException {
        java.time.LocalDate d = java.time.LocalDate.parse(dateIso);
        for (Conge c : conges()) {
            if (!c.emp().equals(emp) || !estUnknown(c)) continue;
            java.time.LocalDate debut;
            try { debut = java.time.LocalDate.parse(c.demande()); }
            catch (RuntimeException ex) { continue; }
            if (!d.isBefore(debut) && d.isBefore(debut.plusDays(c.jours()))) return c;
        }
        return null;
    }

    public boolean motifInconnu(String motif) {
        if (motif == null) return false;
        String m = motif.trim();
        return m.equalsIgnoreCase("inconnu") || m.equalsIgnoreCase("unknown")
                || m.equalsIgnoreCase("unbekannt");
    }

    private Pointage pointageDuJour(String emp, String dateIso) throws SQLException {
        for (Pointage pt : pointages())
            if (pt.emp().equals(emp) && pt.date().startsWith(dateIso)) return pt;
        return null;
    }

    private void creerCongeInconnu(String emp, String dateIso, String motif)
            throws SQLException {
        java.time.LocalDate d = java.time.LocalDate.parse(dateIso);
        ajouterConge(new Conge(genererNumeroConge(), emp, null, motif, 1,
                dateIso, d.plusDays(1).toString()));
    }

    /** Annule le congé couvrant ce jour, uniquement pour ce jour (découpe). */
    public boolean annulerCongeJour(String emp, String dateIso) throws SQLException {
        return enTransaction(() -> annulerCongeJourInterne(emp, dateIso));
    }

    private String ligneSnapshot(Conge c) {
        return String.join("|", c.num(), c.emp(),
                c.motif() == null ? "" : c.motif().replace("|", "/"),
                String.valueOf(c.jours()), c.demande(), c.retour(),
                c.type() == null ? "ANNUEL" : c.type(),
                c.decompte() == null ? "" : c.decompte());
    }

    private Conge congeSnapshot(String ligne) {
        String[] f = ligne.split("\\|", -1);
        return new Conge(f[0], f[1], null, f[2], Integer.parseInt(f[3]),
                f[4], f[5], f[6], f.length > 7 && !f[7].isEmpty() ? f[7] : "");
    }

    private boolean annulerCongeJourInterne(String emp, String dateIso) throws SQLException {
        Conge c = unknownCouvrant(emp, dateIso);
        if (c == null) c = congeCouvrant(emp, dateIso);
        if (c == null) return false;
        java.time.LocalDate jour = java.time.LocalDate.parse(dateIso);
        java.time.LocalDate debut = java.time.LocalDate.parse(c.demande());
        java.time.LocalDate fin = debut.plusDays(c.jours());
        java.util.List<Conge> segments = new ArrayList<>();
        if (debut.isBefore(jour) && joursOuvres(debut, jour) > 0)
            segments.add(new Conge(c.num(), emp, null, c.motif(),
                    (int) java.time.temporal.ChronoUnit.DAYS.between(debut, jour),
                    debut.toString(), jour.toString(), c.type(),
                    decompteIntersection(c, debut, jour)));
        if (jour.plusDays(1).isBefore(fin)
                && joursOuvres(jour.plusDays(1), fin) > 0)
            segments.add(new Conge(segments.isEmpty() ? c.num() : genererNumeroConge(),
                    emp, null, c.motif(),
                    (int) java.time.temporal.ChronoUnit.DAYS.between(jour.plusDays(1), fin),
                    jour.plusDays(1).toString(), fin.toString(), c.type(),
                    decompteIntersection(c, jour.plusDays(1), fin)));
        if (!estUnknown(c)) {
            // Snapshot pour Cancel : restauration exacte des segments.
            StringBuilder snap = new StringBuilder("ORIG|").append(ligneSnapshot(c));
            for (Conge seg : segments)
                snap.append("\nSEG|").append(ligneSnapshot(seg));
            maj("MERGE INTO restauration_conge (numemp, jour, snapshot) "
                    + "KEY(numemp, jour) VALUES (?,?,?)",
                    emp, java.sql.Date.valueOf(jour), snap.toString());
        }
        maj("DELETE FROM conge WHERE numconge = ?", c.num());
        for (Conge seg : segments) insererConge(seg);
        synchroniserAbsencesConges();
        reconcilerRegularisations(emp);
        return true;
    }

    /** Vrai si Cancel peut restaurer un conge annule par Present ce jour. */
    public boolean aRestaurationConge(String emp, String dateIso) throws SQLException {
        return existe("SELECT 1 FROM restauration_conge WHERE numemp = ? AND jour = ?",
                emp, java.sql.Date.valueOf(dateIso));
    }

    /** Restaure le conge d'origine si les segments sont intacts. */
    private boolean restaurerCongeAnnule(String emp, String dateIso)
            throws SQLException {
        String snapshot = null;
        try (PreparedStatement p = ps("SELECT snapshot FROM restauration_conge "
                + "WHERE numemp = ? AND jour = ?", emp,
                java.sql.Date.valueOf(dateIso));
             ResultSet rs = p.executeQuery()) {
            if (rs.next()) snapshot = rs.getString(1);
        }
        if (snapshot == null) return false;
        Conge orig = null;
        java.util.List<Conge> segments = new ArrayList<>();
        for (String ligne : snapshot.split("\n")) {
            if (ligne.startsWith("ORIG|")) orig = congeSnapshot(ligne.substring(5));
            else if (ligne.startsWith("SEG|"))
                segments.add(congeSnapshot(ligne.substring(4)));
        }
        if (orig == null) return false;
        // Segments modifies entre-temps : ne pas ecraser le travail.
        for (Conge seg : segments) {
            Conge actuel = null;
            for (Conge x : conges()) if (x.num().equals(seg.num())) actuel = x;
            if (actuel == null || !actuel.demande().equals(seg.demande())
                    || !actuel.retour().equals(seg.retour())
                    || !actuel.emp().equals(seg.emp())) {
                maj("DELETE FROM restauration_conge WHERE numemp = ? AND jour = ?",
                        emp, java.sql.Date.valueOf(dateIso));
                return false;
            }
        }
        for (Conge seg : segments)
            maj("DELETE FROM conge WHERE numconge = ?", seg.num());
        insererConge(orig);
        maj("DELETE FROM restauration_conge WHERE numemp = ? AND jour = ?",
                emp, java.sql.Date.valueOf(dateIso));
        synchroniserAbsencesConges();
        reconcilerRegularisations(emp);
        return true;
    }

    /** Annule la durée complète du congé couvrant ce jour. */
    public boolean annulerCongeComplet(String emp, String dateIso) throws SQLException {
        return enTransaction(() -> {
            Conge c = congeCouvrant(emp, dateIso);
            if (c == null) return false;
            if (!estUnknown(c))
                maj("MERGE INTO restauration_conge (numemp, jour, snapshot) "
                        + "KEY(numemp, jour) VALUES (?,?,?)",
                        emp, java.sql.Date.valueOf(dateIso),
                        "ORIG|" + ligneSnapshot(c));
            boolean ok = maj("DELETE FROM conge WHERE numconge = ?", c.num()) > 0;
            synchroniserAbsencesConges();
            reconcilerRegularisations(emp);
            return ok;
        });
    }

    /** Present en annulant un conge : une seule transaction. */
    public int marquerPresentEnAnnulantConge(String emp, String dateIso,
                                             boolean complet) throws SQLException {
        try {
            return enTransaction(() -> {
                if (complet) annulerCongeComplet(emp, dateIso);
                else annulerCongeJourInterne(emp, dateIso);
                int num = marquerPresentInterne(emp, dateIso, "unknown");
                if (num < 0) throw new IllegalStateException("present:" + num);
                return num;
            });
        } catch (IllegalStateException e) {
            String m = e.getMessage();
            if (m != null && m.startsWith("present:"))
                return Integer.parseInt(m.substring(8));
            throw e;
        }
    }

    /**
     * Marque un employé présent ce jour-là. Tous les autres employés qui ne
     * sont ni présents ni déjà en congé ce jour-là sont marqués absents, avec
     * un congé automatique d'un jour, motif inconnu. Un employé déjà présent
     * n'est jamais remis absent par l'arrivée d'un autre. Un absent peut se
     * pointer après : son congé inconnu du jour est retiré.
     * @return numéro du pointage présent, ou -2 si congé réel ce jour-là
     */
    public int marquerPresent(String emp, String dateIso, String motifInconnu)
            throws SQLException {
        return enTransaction(() -> marquerPresentInterne(emp, dateIso, motifInconnu));
    }

    private int marquerPresentInterne(String emp, String dateIso, String motifInconnu)
            throws SQLException {
        Employe moi = employe(emp);
        if (moi == null) return -1;
        if (!actifLe(moi, java.time.LocalDate.parse(dateIso))) return -3;
        Conge couvrant = congeCouvrant(emp, dateIso);
        if (couvrant != null) {
            if (estUnknown(couvrant))
                annulerCongeJour(emp, dateIso); // découpe même un unknown multi-jours
            else return -2;
        }
        Pointage existant = pointageDuJour(emp, dateIso);
        int num;
        if (existant != null && "oui".equalsIgnoreCase(existant.valeur())) {
            num = existant.num();
        } else if (existant != null) {
            maj("UPDATE pointage SET pointage='oui', datepointage=? WHERE numpointage=?",
                    dateIso + " 00:00:00", existant.num());
            num = existant.num();
        } else {
            num = ajouterPointage(new Pointage(0, dateIso + " 00:00:00", emp, "oui"));
        }
        // Jour non ouvré, ou restauration en attente de validation :
        // personne ne passe absent d'office.
        if (!restaurationEnAttente
                && estJourOuvre(java.time.LocalDate.parse(dateIso)))
        for (Employe autre : employes()) {
            if (autre.num().equals(emp)) continue;
            if (!actifLe(autre, java.time.LocalDate.parse(dateIso))) continue;
            Pointage pt = pointageDuJour(autre.num(), dateIso);
            if (pt != null && "oui".equalsIgnoreCase(pt.valeur())) continue;
            if (congeCouvrant(autre.num(), dateIso) != null) continue;
            creerCongeInconnu(autre.num(), dateIso, motifInconnu);
        }
        synchroniserAbsencesConges();
        return num;
    }

    /**
     * Seul moyen de remettre un présent absent depuis les pointages :
     * supprimer son pointage crée un congé d'un jour, motif inconnu.
     */
    public boolean marquerAbsentParSuppression(int numPointage, String motifInconnu)
            throws SQLException {
        return enTransaction(() -> {
            Pointage pt = null;
            for (Pointage x : pointages()) if (x.num() == numPointage) pt = x;
            if (pt == null) return false;
            String jour = pt.date().substring(0, 10);
            if (!supprimerPointage(numPointage)) return false;
            // Cancel apres Present sur conge : segments restaures a
            // l'identique, aucune absence sans motif, certificat intact.
            if (restaurerCongeAnnule(pt.emp(), jour)) {
                synchroniserAbsencesConges();
                return true;
            }
            if (estJourOuvre(java.time.LocalDate.parse(jour))
                    && congeCouvrant(pt.emp(), jour) == null)
                creerCongeInconnu(pt.emp(), jour, motifInconnu);
            synchroniserAbsencesConges();
            return true;
        });
    }

    /** Au lancement : tout employé non pointé présent aujourd'hui et pas
     *  déjà en congé passe en congé unknown du jour, automatiquement. */
    public void initialiserUnknownAujourdhui() throws SQLException {
        // Restauration non validee : pas d'absence automatique en masse.
        if (restaurationEnAttente) return;
        enTransaction(() -> {
            // Nettoyage : les unknown créés un samedi/dimanche par les
            // versions précédentes sont des erreurs, on les retire.
            for (Conge c : conges()) {
                if (!estUnknown(c)) continue;
                java.time.LocalDate debut = java.time.LocalDate.parse(c.demande());
                for (int i = 0; i < c.jours(); i++) {
                    java.time.LocalDate j = debut.plusDays(i);
                    if (!estJourOuvre(j)
                            && congeCouvrant(c.emp(), j.toString()) != null)
                        annulerCongeJourInterne(c.emp(), j.toString());
                }
            }
            java.time.LocalDate aujourdhui = java.time.LocalDate.now();
            if (estJourOuvre(aujourdhui)) {
                String jour = aujourdhui.toString();
                for (Employe e : employes()) {
                    if (!actifLe(e, aujourdhui)) continue;
                    Pointage pt = pointageDuJour(e.num(), jour);
                    if (pt != null && "oui".equalsIgnoreCase(pt.valeur())) continue;
                    if (congeCouvrant(e.num(), jour) != null) continue;
                    creerCongeInconnu(e.num(), jour, "unknown");
                }
            }
            synchroniserAbsencesConges();
            return null;
        });
    }

    /** En conge aujourd'hui : employes distincts en conge reel couvrant
     *  aujourd'hui (pas tout l'historique des conges). */
    public long nombreCongesReels() throws SQLException {
        java.time.LocalDate auj = java.time.LocalDate.now();
        java.util.Set<String> emps = new java.util.HashSet<>();
        for (Conge c : conges()) {
            if (estUnknown(c)) continue;
            java.time.LocalDate debut = java.time.LocalDate.parse(c.demande());
            if (!auj.isBefore(debut) && auj.isBefore(debut.plusDays(c.jours())))
                emps.add(c.emp());
        }
        return emps.size();
    }

    /** Absents du jour : unknown couvrant aujourd'hui, jour ouvre seulement. */
    public long nombreAbsentsAujourdhui() throws SQLException {
        java.time.LocalDate auj = java.time.LocalDate.now();
        if (!estJourOuvre(auj)) return 0;
        java.util.Set<String> emps = new java.util.HashSet<>();
        for (Conge c : conges()) {
            if (!estUnknown(c)) continue;
            java.time.LocalDate debut = java.time.LocalDate.parse(c.demande());
            if (!auj.isBefore(debut) && auj.isBefore(debut.plusDays(c.jours())))
                emps.add(c.emp());
        }
        return emps.size();
    }

    /** Date de la plus recente absence sans motif passee (jour ouvre). */
    public java.time.LocalDate derniereAbsenceUnknownPassee() throws SQLException {
        java.time.LocalDate auj = java.time.LocalDate.now();
        java.time.LocalDate derniere = null;
        java.util.Map<String, Employe> parNum = new java.util.HashMap<>();
        for (Employe e : employes()) parNum.put(e.num(), e);
        for (Conge c : conges()) {
            if (!estUnknown(c)) continue;
            java.time.LocalDate debut;
            try { debut = java.time.LocalDate.parse(c.demande()); }
            catch (RuntimeException ex) { continue; }
            for (int i = 0; i < c.jours(); i++) {
                java.time.LocalDate j = debut.plusDays(i);
                Employe e = parNum.get(c.emp());
                if (e != null && !actifLe(e, j)) continue;
                if (j.isBefore(auj) && estJourOuvre(j)
                        && (derniere == null || j.isAfter(derniere)))
                    derniere = j;
            }
        }
        return derniere;
    }

    /** Absence unknown passée d'un employé : jours ouvrés avant aujourd'hui. */
    public record AbsenceUnknown(Employe employe, int jours) {}

    /**
     * Classement des absences unknown passées (hier et avant, aujourd'hui
     * exclu car déjà compté dans « Absents du jour »), par employé,
     * décroissant. Seuls les jours ouvrés effectifs comptent : un unknown
     * tombé un week-end, un férié ou un jour rendu non ouvré par exception
     * (nettoyé ou non) ne gonfle pas le compteur.
     */
    public List<AbsenceUnknown> absencesUnknownPassees() throws SQLException {
        java.time.LocalDate aujourdhui = java.time.LocalDate.now();
        java.util.Map<String, Employe> parNum = new java.util.HashMap<>();
        for (Employe e : employes()) parNum.put(e.num(), e);
        java.util.Map<java.time.LocalDate, Boolean> ouvres = new java.util.HashMap<>();
        java.util.Map<String, Integer> compte = new java.util.HashMap<>();
        java.util.Set<String> joursComptes = new java.util.HashSet<>();
        for (Conge c : conges()) {
            if (!estUnknown(c) || c.demande() == null || c.demande().isBlank()) continue;
            java.time.LocalDate debut;
            try { debut = java.time.LocalDate.parse(c.demande()); }
            catch (RuntimeException ex) { continue; }
            java.time.LocalDate retour = null;
            try {
                if (c.retour() != null && !c.retour().isBlank())
                    retour = java.time.LocalDate.parse(c.retour());
            } catch (RuntimeException ignored) { }
            if (retour == null || !retour.isAfter(debut))
                retour = debut.plusDays(Math.max(1, c.jours()));
            for (java.time.LocalDate j = debut; j.isBefore(retour); j = j.plusDays(1)) {
                if (!j.isBefore(aujourdhui)) break;
                Employe empJour = parNum.get(c.emp());
                if (empJour != null && !actifLe(empJour, j)) continue;
                Boolean ouvre = ouvres.get(j);
                if (ouvre == null) { ouvre = estJourOuvre(j); ouvres.put(j, ouvre); }
                if (ouvre && joursComptes.add(c.emp() + "|" + j))
                    compte.merge(c.emp(), 1, Integer::sum);
            }
        }
        List<AbsenceUnknown> out = new ArrayList<>();
        compte.forEach((num, n) -> {
            Employe e = parNum.get(num);
            if (e == null) e = new Employe(num, "", num, "", 0, null, null);
            out.add(new AbsenceUnknown(e, n));
        });
        out.sort(java.util.Comparator.comparingInt(AbsenceUnknown::jours).reversed()
                .thenComparing(a -> (a.employe().prenom() + " " + a.employe().nom())
                        .toLowerCase(java.util.Locale.ROOT)));
        return out;
    }

    /** Total des absences unknown passées, tous employés. */
    public long nombreUnknownPasses() throws SQLException {
        return absencesUnknownPassees().stream()
                .mapToLong(AbsenceUnknown::jours).sum();
    }

    // ---- Absences, jours restants, paie ----
    public List<Employe> absents(String date) throws SQLException {
        List<Employe> out = new ArrayList<>();
        String sql = "SELECT DISTINCT e.* FROM employe e JOIN pointage p ON e.numemp = p.numemp "
                + "WHERE CAST(p.datepointage AS DATE) = ? AND LOWER(p.pointage) IN ('non','no','nein')";
        try (PreparedStatement p = ps(sql, java.sql.Date.valueOf(date));
             ResultSet rs = p.executeQuery()) {
            while (rs.next()) out.add(lireEmploye(rs));
        }
        return out;
    }

    /** Tous les employés, jours restants (30 - somme des congés, minimum 0). */
    /** Jours restants pour l'année en cours : 30 - congés de cette année. */
    public List<Object[]> joursRestants() throws SQLException {
        List<Object[]> out = new ArrayList<>();
        int annee = java.time.LocalDate.now().getYear();
        for (Employe e : employes()) {
            if (e.archive()) continue; // archivés : plus de jours restants à suivre
            // Embauche future : pas encore concerne, pas de quota a 0 trompeur.
            if (e.embauche() != null && java.time.LocalDate.parse(e.embauche())
                    .isAfter(java.time.LocalDate.now())) continue;
            // Quota et pris affiches a cote du restant : un restant a 0
            // sans conge (embauche apres le 15 du dernier mois de l'annee,
            // quota prorata 0) doit s'expliquer, pas ressembler a un bug.
            int quota = quotaAnnuel(e.num(), annee);
            int pris = joursCongesAnnee(e.num(), annee, null);
            int restants = Math.max(0, quota - pris);
            out.add(new Object[]{e.num(), e.prenom(), e.nom(), quota, pris, restants});
        }
        return out;
    }

    public int absencesMoisDernier(String emp) throws SQLException {
        String sql = "SELECT COUNT(*) FROM pointage WHERE LOWER(pointage) IN ('non','no','nein') "
                + "AND datepointage > DATEADD('MONTH', -1, CURRENT_TIMESTAMP) "
                // Aujourd'hui exclu : la journée n'est pas finie, un unknown
                // du matin ne doit pas déjà coûter une déduction.
                + "AND datepointage < CURRENT_DATE AND numemp = ?";
        try (PreparedStatement p = ps(sql, emp); ResultSet rs = p.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    // ---- Jours ouvrés, fériés, contrat, quota ----
    private void chargerCalendrier() throws SQLException {
        if (feriesCache != null) return;
        feriesCache = new java.util.HashSet<>();
        exceptionsCache = new java.util.HashMap<>();
        for (Holiday h : holidays())
            feriesCache.add(java.time.LocalDate.parse(h.date()));
        try (PreparedStatement p = ps("SELECT date, ouvre FROM day_exception");
             ResultSet rs = p.executeQuery()) {
            while (rs.next()) exceptionsCache.put(
                    rs.getDate(1).toLocalDate(), rs.getBoolean(2));
        }
    }

    private void invaliderCalendrier() {
        feriesCache = null;
        exceptionsCache = null;
    }

    public boolean estFerie(java.time.LocalDate jour) throws SQLException {
        chargerCalendrier();
        return feriesCache.contains(jour);
    }

    /** Exception forcée pour cette date, ou null si règle naturelle. */
    public Boolean exceptionJour(java.time.LocalDate jour) throws SQLException {
        chargerCalendrier();
        return exceptionsCache.get(jour);
    }

    /** Employes actifs ce jour sans present ni conge : ils passeraient
     *  absents sans motif si ce jour devenait ouvre. */
    public int nombreSansStatut(java.time.LocalDate jour) throws SQLException {
        int n = 0;
        for (Employe e : employes()) {
            if (!actifLe(e, jour)) continue;
            Pointage pt = pointageDuJour(e.num(), jour.toString());
            if (pt != null && estPresent(pt.valeur())) continue;
            if (congeCouvrant(e.num(), jour.toString()) != null) continue;
            n++;
        }
        return n;
    }

    /** Employes en absence sans motif couvrant ce jour. */
    public int nombreUnknownJour(java.time.LocalDate jour) throws SQLException {
        java.util.Set<String> emps = new java.util.HashSet<>();
        for (Conge c : conges()) {
            if (!estUnknown(c)) continue;
            java.time.LocalDate debut;
            try { debut = java.time.LocalDate.parse(c.demande()); }
            catch (RuntimeException ex) { continue; }
            if (!jour.isBefore(debut) && jour.isBefore(debut.plusDays(c.jours())))
                emps.add(c.emp());
        }
        return emps.size();
    }

    /** Impact reel d'un ajout de ferie passe : unknown retires (0 si une
     *  exception force ce jour ouvre, le ferie ne change alors rien). */
    public int impactAjoutFerie(java.time.LocalDate jour) throws SQLException {
        if (Boolean.TRUE.equals(exceptionJour(jour))) return 0;
        return nombreUnknownJour(jour);
    }

    /** Impact reel d'une suppression de ferie passe : nouveaux absents
     *  sans motif (0 si week-end ou exception force non ouvre). */
    public int impactSuppressionFerie(java.time.LocalDate jour) throws SQLException {
        // Jour passe redevenu ouvre : aucune absence retroactive.
        if (!jour.equals(java.time.LocalDate.now())) return 0;
        Boolean exception = exceptionJour(jour);
        boolean deviendraOuvre = exception != null ? exception : !estWeekEnd(jour);
        if (!deviendraOuvre) return 0;
        return nombreSansStatut(jour);
    }

    /** Impact reel d'une inversion de jour : unknown retires si le jour
     *  devient non ouvre, nouveaux absents sans motif s'il devient ouvre. */
    public int impactInversionJour(java.time.LocalDate jour) throws SQLException {
        if (estJourOuvre(jour)) return nombreUnknownJour(jour);
        // Devenir ouvre un jour passe/futur ne cree aucune absence.
        return jour.equals(java.time.LocalDate.now()) ? nombreSansStatut(jour) : 0;
    }

    public boolean estJourOuvreNaturel(java.time.LocalDate jour) throws SQLException {
        return !estWeekEnd(jour) && !estFerie(jour);
    }

    /** État effectif : l'exception par date prime sur week-end/férié. */
    public boolean estJourOuvre(java.time.LocalDate jour) throws SQLException {
        Boolean exception = exceptionJour(jour);
        return exception != null ? exception : estJourOuvreNaturel(jour);
    }

    /**
     * Inverse la situation du jour, persistée par date et annulable en
     * recliquant (retour à la règle naturelle = exception supprimée).
     * Passage en non-ouvré : unknown du jour nettoyés. Passage en ouvré
     * (aujourd'hui ou passé) : unknown créés pour ni présents ni en congé.
     * @return nouvel état effectif (true = ouvré)
     */
    public boolean inverserJour(java.time.LocalDate jour) throws SQLException {
        return enTransaction(() -> {
            boolean naturel = estJourOuvreNaturel(jour);
            boolean cible = !estJourOuvre(jour);
            if (cible == naturel) {
                maj("DELETE FROM day_exception WHERE date = ?",
                        java.sql.Date.valueOf(jour));
            } else {
                maj("MERGE INTO day_exception (date, ouvre) KEY(date) VALUES (?,?)",
                        java.sql.Date.valueOf(jour), cible);
            }
            invaliderCalendrier();
            if (!cible) {
                // Nettoyer les unknown couvrant ce jour (découpe si multi-jours).
                for (Conge c : conges()) {
                    if (!estUnknown(c)) continue;
                    java.time.LocalDate debut = java.time.LocalDate.parse(c.demande());
                    if (!jour.isBefore(debut) && jour.isBefore(debut.plusDays(c.jours())))
                        annulerCongeJourInterne(c.emp(), jour.toString());
                }
            } else if (jour.equals(java.time.LocalDate.now())
                    && !restaurationEnAttente) {
                // Aujourd'hui seulement : un jour passe devenu ouvre ne
                // cree jamais d'absence retroactive pour l'equipe.
                String iso = jour.toString();
                for (Employe e : employes()) {
                    if (!actifLe(e, jour)) continue;
                    Pointage pt = pointageDuJour(e.num(), iso);
                    if (pt != null && "oui".equalsIgnoreCase(pt.valeur())) continue;
                    if (congeCouvrant(e.num(), iso) != null) continue;
                    creerCongeInconnu(e.num(), iso, "unknown");
                }
            }
            synchroniserAbsencesConges();
            reconcilerTous();
            return cible;
        });
    }

    /** Jours ouvrés dans [debut, retour[ . */
    public int joursOuvres(java.time.LocalDate debut, java.time.LocalDate retour)
            throws SQLException {
        int n = 0;
        for (java.time.LocalDate j = debut; j.isBefore(retour); j = j.plusDays(1))
            if (estJourOuvre(j)) n++;
        return n;
    }

    public List<Holiday> holidays() throws SQLException {
        List<Holiday> out = new ArrayList<>();
        try (PreparedStatement p = ps("SELECT * FROM holiday ORDER BY date");
             ResultSet rs = p.executeQuery()) {
            while (rs.next()) out.add(new Holiday(rs.getDate("date").toString(),
                    rs.getString("libelle")));
        }
        return out;
    }

    /** Ajoute un férié ; supprime les unknown de cette date (ajout après coup). */
    public boolean ajouterHoliday(String dateIso, String libelle) throws SQLException {
        return enTransaction(() -> {
            if (existe("SELECT 1 FROM holiday WHERE date = ?",
                    java.sql.Date.valueOf(dateIso))) return false;
            maj("INSERT INTO holiday (date, libelle) VALUES (?,?)",
                    java.sql.Date.valueOf(dateIso), libelle);
            invaliderCalendrier();
            if (!estJourOuvre(java.time.LocalDate.parse(dateIso)))
                for (Conge c : conges()) {
                    if (!estUnknown(c)) continue;
                    java.time.LocalDate debut = java.time.LocalDate.parse(c.demande());
                    java.time.LocalDate jour = java.time.LocalDate.parse(dateIso);
                    if (!jour.isBefore(debut) && jour.isBefore(debut.plusDays(c.jours())))
                        annulerCongeJourInterne(c.emp(), dateIso);
                }
            synchroniserAbsencesConges();
            reconcilerTous();
            return true;
        });
    }

    public boolean supprimerHoliday(String dateIso) throws SQLException {
        return enTransaction(() -> {
            boolean ok = maj("DELETE FROM holiday WHERE date = ?",
                    java.sql.Date.valueOf(dateIso)) > 0;
            invaliderCalendrier();
            if (ok) {
                // Le jour redevient ouvre (aujourd'hui ou passe) : meme regle
                // que l'inversion de jour, unknown pour ni presents ni en conge.
                java.time.LocalDate jour = java.time.LocalDate.parse(dateIso);
                if (jour.equals(java.time.LocalDate.now()) && estJourOuvre(jour)
                        && !restaurationEnAttente) {
                    for (Employe e : employes()) {
                        if (!actifLe(e, jour)) continue;
                        Pointage pt = pointageDuJour(e.num(), dateIso);
                        if (pt != null && "oui".equalsIgnoreCase(pt.valeur())) continue;
                        if (congeCouvrant(e.num(), dateIso) != null) continue;
                        creerCongeInconnu(e.num(), dateIso, "unknown");
                    }
                }
                synchroniserAbsencesConges();
                reconcilerTous();
            }
            return ok;
        });
    }

    /** Sous contrat ce jour-là (embauche <= jour <= sortie, bornes incluses). */
    public boolean actifLe(Employe e, java.time.LocalDate jour) {
        if (e.embauche() != null && jour.isBefore(java.time.LocalDate.parse(e.embauche())))
            return false;
        return e.sortie() == null || !jour.isAfter(java.time.LocalDate.parse(e.sortie()));
    }

    /** Employés sous contrat aujourd'hui (pointage) : ni archivés, ni embauche future. */
    public List<Employe> employesActifs() throws SQLException {
        java.time.LocalDate aujourdhui = java.time.LocalDate.now();
        return employes().stream().filter(e -> actifLe(e, aujourdhui)).toList();
    }

    /** Quota annuel prorata : mois compte si sous contrat le 15, arrondi HALF_UP. */
    public int quotaAnnuel(String emp, int annee) throws SQLException {
        Employe e = employe(emp);
        if (e == null) return 30;
        int mois = 0;
        for (int m = 1; m <= 12; m++)
            if (actifLe(e, java.time.LocalDate.of(annee, m, 15))) mois++;
        return java.math.BigDecimal.valueOf(30L * mois)
                .divide(java.math.BigDecimal.valueOf(12), 0,
                        java.math.RoundingMode.HALF_UP).intValue();
    }

    // ---- Archivage / suppression réelle ----
    public long congesPostSortie(String emp, String dateSortieIso) throws SQLException {
        java.time.LocalDate sortie = java.time.LocalDate.parse(dateSortieIso);
        return conges().stream().filter(c -> c.emp().equals(emp) && !estUnknown(c)
                && java.time.LocalDate.parse(c.demande()).isBefore(sortie.plusDays(1))
                && java.time.LocalDate.parse(c.demande()).plusDays(c.jours())
                        .isAfter(sortie.plusDays(1))).count()
                + conges().stream().filter(c -> c.emp().equals(emp) && !estUnknown(c)
                && java.time.LocalDate.parse(c.demande()).isAfter(sortie)).count();
    }

    /** Unknown postérieurs à une sortie (retirés par l'archivage). */
    public int unknownPostSortie(String emp, String dateSortieIso)
            throws SQLException {
        java.time.LocalDate sortie = java.time.LocalDate.parse(dateSortieIso);
        int n = 0;
        for (Conge c : conges()) {
            if (!c.emp().equals(emp) || !estUnknown(c)) continue;
            java.time.LocalDate debut = java.time.LocalDate.parse(c.demande());
            for (int i = 0; i < c.jours(); i++)
                if (debut.plusDays(i).isAfter(sortie)) n++;
        }
        return n;
    }

    /** Quota si la sortie était cette date (aperçu avant archivage). */
    public int quotaAvecSortie(String emp, String dateSortieIso)
            throws SQLException {
        Employe e = employe(emp);
        if (e == null) return 30;
        Employe simule = new Employe(e.num(), e.nom(), e.prenom(), e.poste(),
                e.salaire(), e.embauche(), dateSortieIso);
        int annee = java.time.LocalDate.parse(dateSortieIso).getYear();
        int mois = 0;
        for (int m = 1; m <= 12; m++)
            if (actifLe(simule, java.time.LocalDate.of(annee, m, 15))) mois++;
        return java.math.BigDecimal.valueOf(30L * mois)
                .divide(java.math.BigDecimal.valueOf(12), 0,
                        java.math.RoundingMode.HALF_UP).intValue();
    }

    /** Jours annuels pris au-delà du quota prorata de sortie. */
    public int joursExcesSortie(String emp, String dateSortieIso)
            throws SQLException {
        int annee = java.time.LocalDate.parse(dateSortieIso).getYear();
        return Math.max(0, joursCongesAnnee(emp, annee, null)
                - quotaAvecSortie(emp, dateSortieIso));
    }

    /** Archive : date réelle de sortie, unknown postérieurs retirés,
     *  congés futurs statut ANNULE (conservés), excès signalé sans
     *  retenue automatique, journal pour désarchivage exact. */
    public ResultatArchivage archiverEmployeDetaille(String num, String dateSortieIso)
            throws SQLException {
        return enTransaction(() -> {
            Employe e = employe(num);
            if (e == null || e.archive())
                return new ResultatArchivage(false, 0, 0, 0, 0);
            java.time.LocalDate sortie = java.time.LocalDate.parse(dateSortieIso);
            if (e.embauche() != null
                    && sortie.isBefore(java.time.LocalDate.parse(e.embauche())))
                return new ResultatArchivage(false, 0, 0, 0, 0);
            int unknownRetires = unknownPostSortie(num, dateSortieIso);
            int annules = 0;
            StringBuilder snapshot = new StringBuilder();
            for (Conge c : conges()) {
                if (!c.emp().equals(num)) continue;
                java.time.LocalDate debut = java.time.LocalDate.parse(c.demande());
                java.time.LocalDate retour = debut.plusDays(c.jours());
                boolean affecte = debut.isAfter(sortie)
                        || retour.isAfter(sortie.plusDays(1));
                if (!affecte) continue;
                if (snapshot.length() > 0) snapshot.append("\n");
                snapshot.append(ligneSnapshot(c));
                if (debut.isAfter(sortie)) {
                    if (estUnknown(c))
                        maj("DELETE FROM conge WHERE numconge = ?", c.num());
                    else {
                        maj("UPDATE conge SET statut = 'ANNULE' WHERE numconge = ?",
                                c.num());
                        annules++;
                    }
                } else if (retour.isAfter(sortie.plusDays(1))) {
                    if (joursOuvres(debut, sortie.plusDays(1)) == 0) {
                        if (estUnknown(c))
                            maj("DELETE FROM conge WHERE numconge = ?", c.num());
                        else {
                            maj("UPDATE conge SET statut = 'ANNULE' WHERE numconge = ?",
                                    c.num());
                            annules++;
                        }
                    } else
                        maj("UPDATE conge SET nbrjr = ?, dateretour = ?, decompte = ?"
                                + " WHERE numconge = ?",
                                (int) java.time.temporal.ChronoUnit.DAYS.between(
                                        debut, sortie.plusDays(1)),
                                sortie.plusDays(1).toString(),
                                decompteIntersection(c, debut, sortie.plusDays(1)),
                                c.num());
                }
            }
            StringBuilder pts = new StringBuilder();
            for (Pointage pt : pointages()) {
                if (!pt.emp().equals(num)) continue;
                if (java.time.LocalDate.parse(pt.date().substring(0, 10))
                        .isAfter(sortie)) {
                    if (pts.length() > 0) pts.append("\n");
                    pts.append(pt.date()).append("|").append(pt.valeur());
                }
            }
            maj("MERGE INTO archivage_journal (numemp, date_sortie, snapshot, pointages)"
                    + " KEY(numemp) VALUES (?,?,?,?)", num,
                    java.sql.Date.valueOf(sortie), snapshot.toString(), pts.toString());
            maj("DELETE FROM pointage WHERE numemp = ? AND CAST(datepointage AS DATE) > ?",
                    num, java.sql.Date.valueOf(sortie));
            maj("UPDATE employe SET date_sortie = ? WHERE numemp = ?",
                    java.sql.Date.valueOf(sortie), num);
            synchroniserAbsencesConges();
            reconcilerRegularisations(num);
            int quota = quotaAnnuel(num, sortie.getYear());
            int exces = Math.max(0,
                    joursCongesAnnee(num, sortie.getYear(), null) - quota);
            return new ResultatArchivage(true, unknownRetires, annules, exces, quota);
        });
    }

    public boolean archiverEmploye(String num, String dateSortieIso) throws SQLException {
        return archiverEmployeDetaille(num, dateSortieIso).ok();
    }

    /** Désarchivage : erreur d'archivage réversible, congés ANNULE et
     *  pointages postérieurs restaurés depuis le journal. */
    public boolean desarchiverEmploye(String num) throws SQLException {
        boolean ok = enTransaction(() -> {
            Employe e = employe(num);
            if (e == null || e.sortie() == null) return false;
            String snapshot = null, pts = null;
            try (PreparedStatement p = ps("SELECT snapshot, pointages "
                    + "FROM archivage_journal WHERE numemp = ?", num);
                 ResultSet rs = p.executeQuery()) {
                if (rs.next()) { snapshot = rs.getString(1); pts = rs.getString(2); }
            }
            maj("UPDATE employe SET date_sortie = NULL WHERE numemp = ?", num);
            if (snapshot != null && !snapshot.isBlank()) {
                for (String ligne : snapshot.split("\n")) {
                    Conge orig = congeSnapshot(ligne);
                    maj("DELETE FROM conge WHERE numconge = ?", orig.num());
                    insererConge(orig);
                }
            } else {
                // Archive par une ancienne version : réactiver les ANNULE.
                maj("UPDATE conge SET statut = 'ACTIF' WHERE numemp = ? "
                        + "AND statut = 'ANNULE'", num);
            }
            if (pts != null && !pts.isBlank())
                for (String ligne : pts.split("\n")) {
                    String[] f = ligne.split("\\|");
                    if (f.length >= 2 && !pointageExiste(num, f[0].substring(0, 10)))
                        maj("INSERT INTO pointage (datepointage, numemp, pointage) "
                                + "VALUES (?,?,?)", f[0], num, f[1]);
                }
            maj("DELETE FROM archivage_journal WHERE numemp = ?", num);
            synchroniserAbsencesConges();
            reconcilerRegularisations(num);
            return true;
        });
        if (ok) try { initialiserUnknownAujourdhui(); }
        catch (SQLException ignored) { }
        return ok;
    }

    /** Suppression réelle seulement sans présence, congé saisi ni fiche. */
    public boolean suppressionReellePossible(String num) throws SQLException {
        if (employe(num) == null) return false;
        boolean presence = pointages().stream().anyMatch(pt -> pt.emp().equals(num)
                && "oui".equalsIgnoreCase(pt.valeur()));
        boolean congeSaisi = conges().stream().anyMatch(c -> c.emp().equals(num)
                && !estUnknown(c));
        boolean fiche = existe("SELECT 1 FROM fiche_paie WHERE numemp = ?", num)
                || existe("SELECT 1 FROM regularisation WHERE numemp = ?", num);
        return !presence && !congeSaisi && !fiche;
    }

    public boolean supprimerEmployeReel(String num) throws SQLException {
        return enTransaction(() -> {
            if (!suppressionReellePossible(num)) return false;
            maj("DELETE FROM conge WHERE numemp = ?", num);
            maj("DELETE FROM pointage WHERE numemp = ?", num);
            maj("DELETE FROM restauration_conge WHERE numemp = ?", num);
            maj("DELETE FROM archivage_journal WHERE numemp = ?", num);
            maj("DELETE FROM employe WHERE numemp = ?", num);
            return true;
        });
    }

    // ---- Fiche de paie mensuelle ----
    /**
     * Paie d'un mois : salaire prorata jours ouvrés sous contrat, retenue
     * 10 000 par jour ouvré UNKNOWN ou SANS_SOLDE (unknown d'aujourd'hui
     * jamais compté), net >= 0. Mois en cours : PROVISOIRE.
     *
     * Decision 27 dec. 2026 : un mois termine n'est fige qu'a
     * l'impression/enregistrement du PDF (figerPaie), plus des
     * l'affichage. Avant impression, une correction retroactive
     * (conge justifie, ferie corrige) se reflete donc dans la fiche.
     * Apres impression, la fiche figee en base fait foi a la
     * reimpression, meme si les donnees changent ensuite.
     */
    public FichePaie calculerPaie(String emp, int annee, int mois) throws SQLException {
        FichePaie figee = ficheFigee(emp, annee, mois);
        if (figee != null) return figee;
        return calculerPaieFraiche(emp, annee, mois);
    }

    private FichePaie ficheFigee(String emp, int annee, int mois) throws SQLException {
        try (PreparedStatement p = ps("SELECT * FROM fiche_paie WHERE numemp = ?"
                + " AND annee = ? AND mois = ?", emp, annee, mois);
             ResultSet rs = p.executeQuery()) {
            if (rs.next()) {
                int regul = 0; String detail = null;
                try { regul = rs.getInt("regularisation"); } catch (SQLException ignored) { }
                try { detail = rs.getString("regul_detail"); } catch (SQLException ignored) { }
                int jUnknown = -1, jSansSolde = -1;
                try {
                    Object u = rs.getObject("jours_unknown");
                    Object ss = rs.getObject("jours_sans_solde");
                    if (u != null && ss != null) {
                        jUnknown = ((Number) u).intValue();
                        jSansSolde = ((Number) ss).intValue();
                    }
                } catch (SQLException ignored) { }
                return new FichePaie(emp, annee, mois,
                        rs.getInt("salaire_mois"), rs.getInt("jours_deduits"),
                        rs.getInt("net"), false, true, regul, detail,
                        jUnknown, jSansSolde);
            }
        }
        return null;
    }

    /** Vrai si une fiche deja imprimee (figee) ne correspond plus aux
     *  donnees actuelles : l'utilisateur doit le savoir a l'affichage. */
    public boolean paieFigeeObsolete(String emp, int annee, int mois)
            throws SQLException {
        FichePaie figee = ficheFigee(emp, annee, mois);
        if (figee == null) return false;
        FichePaie fraiche = calculerPaieFraiche(emp, annee, mois);
        return fraiche == null
                || fraiche.salaireMois() != figee.salaireMois()
                || fraiche.joursDeduits() != figee.joursDeduits()
                || (fraiche.net() - fraiche.regularisation())
                        != (figee.net() - figee.regularisation());
    }

    /** Regularisation due apres correction retroactive d'un mois fige :
     *  retenue reellement appliquee (plafonnee au salaire) moins
     *  retenue recalculee plafonnee. Justifier 1 jour sur 3 avec
     *  salaire 15000 donne 0, pas 10000 de remboursement indu. */
    public void reconcilerRegularisations(String emp) throws SQLException {
        java.util.List<FichePaie> figees = new ArrayList<>();
        try (PreparedStatement p = ps("SELECT annee, mois FROM fiche_paie "
                + "WHERE numemp = ?", emp); ResultSet rs = p.executeQuery()) {
            while (rs.next())
                figees.add(ficheFigee(emp, rs.getInt(1), rs.getInt(2)));
        }
        for (FichePaie figee : figees) {
            if (figee == null) continue;
            FichePaie fraiche = calculerPaieFraiche(emp, figee.annee(), figee.mois());
            if (fraiche == null) continue;
            int retenueAppliquee = figee.salaireMois()
                    - (figee.net() - figee.regularisation());
            int retenueRecalculee = Math.min(figee.salaireMois(),
                    fraiche.joursDeduits() * 10000);
            int cible = retenueAppliquee - retenueRecalculee;
            int dejaApplique = 0;
            try (PreparedStatement p = ps("SELECT COALESCE(SUM(montant),0) "
                    + "FROM regularisation WHERE numemp = ? AND annee_origine = ? "
                    + "AND mois_origine = ? AND appliquee_annee IS NOT NULL",
                    emp, figee.annee(), figee.mois());
                 ResultSet rs = p.executeQuery()) {
                if (rs.next()) dejaApplique = rs.getInt(1);
            }
            maj("DELETE FROM regularisation WHERE numemp = ? AND annee_origine = ? "
                    + "AND mois_origine = ? AND appliquee_annee IS NULL",
                    emp, figee.annee(), figee.mois());
            int enAttente = cible - dejaApplique;
            if (enAttente != 0)
                maj("INSERT INTO regularisation (numemp, annee_origine, mois_origine,"
                        + " montant) VALUES (?,?,?,?)",
                        emp, figee.annee(), figee.mois(), enAttente);
        }
    }

    private void reconcilerTous() throws SQLException {
        java.util.Set<String> emps = new java.util.HashSet<>();
        try (PreparedStatement p = ps("SELECT DISTINCT numemp FROM fiche_paie");
             ResultSet rs = p.executeQuery()) {
            while (rs.next()) emps.add(rs.getString(1));
        }
        for (String emp : emps) reconcilerRegularisations(emp);
    }

    /** Regularisations en attente d'origine anterieure a ce mois. */
    public int regularisationEnAttente(String emp, int annee, int mois)
            throws SQLException {
        int total = 0;
        try (PreparedStatement p = ps("SELECT montant, annee_origine, mois_origine "
                + "FROM regularisation WHERE numemp = ? AND appliquee_annee IS NULL",
                emp); ResultSet rs = p.executeQuery()) {
            while (rs.next()) {
                java.time.YearMonth origine = java.time.YearMonth.of(
                        rs.getInt(2), rs.getInt(3));
                if (origine.isBefore(java.time.YearMonth.of(annee, mois)))
                    total += rs.getInt(1);
            }
        }
        return total;
    }

    private String detailRegularisation(String emp, int annee, int mois)
            throws SQLException {
        StringBuilder sb = new StringBuilder();
        try (PreparedStatement p = ps("SELECT montant, annee_origine, mois_origine "
                + "FROM regularisation WHERE numemp = ? AND appliquee_annee IS NULL "
                + "ORDER BY annee_origine, mois_origine", emp);
             ResultSet rs = p.executeQuery()) {
            while (rs.next()) {
                java.time.YearMonth origine = java.time.YearMonth.of(
                        rs.getInt(2), rs.getInt(3));
                if (!origine.isBefore(java.time.YearMonth.of(annee, mois))) continue;
                if (sb.length() > 0) sb.append("; ");
                sb.append(String.format("%04d-%02d:%+d", rs.getInt(2),
                        rs.getInt(3), rs.getInt(1)));
            }
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    /**
     * Fige la fiche a l'impression du PDF : les valeurs affichees et
     * imprimees font foi ensuite. Mois en cours (provisoire) jamais
     * fige. Mois sans jour ouvre sous contrat : rien a figer, pour ne
     * pas bloquer une fiche a zero avant l'embauche.
     * @return true si la fiche est figee (ou l'etait deja)
     */
    public boolean figerPaie(FichePaie fiche) throws SQLException {
        if (fiche == null || fiche.provisoire()) return false;
        if (ficheFigee(fiche.emp(), fiche.annee(), fiche.mois()) != null)
            return true;
        Employe e = employe(fiche.emp());
        if (e == null) return false;
        java.time.YearMonth ym = java.time.YearMonth.of(fiche.annee(), fiche.mois());
        int ouvresContrat = 0;
        for (java.time.LocalDate j = ym.atDay(1); !j.isAfter(ym.atEndOfMonth());
                j = j.plusDays(1))
            if (estJourOuvre(j) && actifLe(e, j)) ouvresContrat++;
        if (ouvresContrat == 0) return false;
        maj("INSERT INTO fiche_paie (numemp, annee, mois, salaire_mois,"
                + " jours_deduits, net, regularisation, regul_detail,"
                + " jours_unknown, jours_sans_solde) "
                + "VALUES (?,?,?,?,?,?,?,?,?,?)",
                fiche.emp(), fiche.annee(), fiche.mois(), fiche.salaireMois(),
                fiche.joursDeduits(), fiche.net(), fiche.regularisation(),
                fiche.regulDetail(),
                fiche.joursUnknown() < 0 ? null : fiche.joursUnknown(),
                fiche.joursSansSolde() < 0 ? null : fiche.joursSansSolde());
        // Regularisations consommees une seule fois par cette fiche.
        // Si le net est plancher a zero, le reste reste en attente.
        int netSansRegul = Math.max(0, fiche.salaireMois()
                - Math.min(fiche.salaireMois(), fiche.joursDeduits() * 10000));
        int applique = fiche.net() - netSansRegul;
        java.util.List<int[]> enAttente = new ArrayList<>();
        try (PreparedStatement p = ps("SELECT id, montant, annee_origine, "
                + "mois_origine FROM regularisation WHERE numemp = ? "
                + "AND appliquee_annee IS NULL ORDER BY annee_origine, mois_origine",
                fiche.emp()); ResultSet rs = p.executeQuery()) {
            while (rs.next()) {
                java.time.YearMonth origine = java.time.YearMonth.of(
                        rs.getInt(3), rs.getInt(4));
                if (origine.isBefore(java.time.YearMonth.of(
                        fiche.annee(), fiche.mois())))
                    enAttente.add(new int[]{rs.getInt(1), rs.getInt(2)});
            }
        }
        for (int[] r : enAttente) {
            if (applique == 0) break;
            if ((applique > 0) != (r[1] > 0)) continue;
            int part = Math.abs(r[1]) <= Math.abs(applique) ? r[1] : applique;
            if (part == r[1])
                maj("UPDATE regularisation SET appliquee_annee = ?, "
                        + "appliquee_mois = ? WHERE id = ?",
                        fiche.annee(), fiche.mois(), r[0]);
            else {
                maj("UPDATE regularisation SET montant = ? WHERE id = ?",
                        r[1] - part, r[0]);
                // Origine conservee pour la partie appliquee.
                try (PreparedStatement p = ps("SELECT annee_origine, mois_origine "
                        + "FROM regularisation WHERE id = ?", r[0]);
                     ResultSet rs = p.executeQuery()) {
                    if (rs.next())
                        maj("INSERT INTO regularisation (numemp, annee_origine, "
                                + "mois_origine, montant, appliquee_annee, "
                                + "appliquee_mois) VALUES (?,?,?,?,?,?)",
                                fiche.emp(), rs.getInt(1), rs.getInt(2), part,
                                fiche.annee(), fiche.mois());
                }
            }
            applique -= part;
        }
        ecrireJournal("FICHE|" + fiche.emp() + "|" + fiche.annee() + "|"
                + fiche.mois() + "|" + fiche.net());
        return true;
    }

    private FichePaie calculerPaieFraiche(String emp, int annee, int mois)
            throws SQLException {
        java.time.YearMonth ym = java.time.YearMonth.of(annee, mois);
        if (ym.isAfter(java.time.YearMonth.now()))
            throw new IllegalArgumentException("future month");
        Employe e = employe(emp);
        if (e == null) return null;
        java.time.LocalDate premier = ym.atDay(1);
        java.time.LocalDate dernier = ym.atEndOfMonth();
        int ouvresMois = joursOuvres(premier, dernier.plusDays(1));
        int ouvresContrat = 0;
        for (java.time.LocalDate j = premier; !j.isAfter(dernier); j = j.plusDays(1))
            if (estJourOuvre(j) && actifLe(e, j)) ouvresContrat++;
        int salaireMois;
        if (ouvresMois == 0) {
            // Mois entièrement non ouvré (exceptions) : salaire au prorata
            // des jours calendaires sous contrat, pas zéro d'office.
            int joursMois = dernier.getDayOfMonth();
            int joursContrat = 0;
            for (java.time.LocalDate j = premier; !j.isAfter(dernier); j = j.plusDays(1))
                if (actifLe(e, j)) joursContrat++;
            salaireMois = (int) Math.round((double) e.salaire() * joursContrat / joursMois);
        } else {
            salaireMois = (int) Math.round(
                    (double) e.salaire() * ouvresContrat / ouvresMois);
        }
        java.util.Set<java.time.LocalDate> deduits = new java.util.HashSet<>();
        java.util.Set<java.time.LocalDate> deduitsUnknown = new java.util.HashSet<>();
        java.util.Set<java.time.LocalDate> deduitsSansSolde = new java.util.HashSet<>();
        java.time.LocalDate aujourdhui = java.time.LocalDate.now();
        for (Conge c : conges()) {
            if (!c.emp().equals(emp)) continue;
            boolean unknown = estUnknown(c);
            if (!unknown && !"SANS_SOLDE".equalsIgnoreCase(c.type())) continue;
            for (java.time.LocalDate j : datesDecomptees(c)) {
                if (j.getYear() != annee || j.getMonthValue() != mois) continue;
                if (!actifLe(e, j)) continue; // hors contrat : pas de retenue
                if (unknown && j.equals(aujourdhui)) continue;
                // Mois en cours provisoire : un jour futur n'est pas encore
                // une absence, pas de retenue d'avance.
                if (j.isAfter(aujourdhui)) continue;
                deduits.add(j);
                (unknown ? deduitsUnknown : deduitsSansSolde).add(j);
            }
        }
        // Même jour dans les deux types : compté une fois, en unknown.
        deduitsSansSolde.removeAll(deduitsUnknown);
        int netSansRegul = Math.max(0, salaireMois - deduits.size() * 10000);
        int regul = regularisationEnAttente(emp, annee, mois);
        int net = Math.max(0, netSansRegul + regul);
        boolean provisoire = ym.equals(java.time.YearMonth.now());
        return new FichePaie(emp, annee, mois, salaireMois,
                deduits.size(), net, provisoire, false, regul,
                detailRegularisation(emp, annee, mois),
                deduitsUnknown.size(), deduitsSansSolde.size());
    }
}
