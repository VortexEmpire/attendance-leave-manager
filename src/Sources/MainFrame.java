package Sources;

import com.itextpdf.text.Document;
import com.itextpdf.text.Element;
import com.itextpdf.text.FontFactory;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.PageSize;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfContentByte;
import com.itextpdf.text.pdf.PdfWriter;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.io.File;
import java.io.FileOutputStream;
import java.net.URL;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.DefaultListModel;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JComponent;
import javax.swing.JPopupMenu;
import javax.swing.ListSelectionModel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;

/** Interface modernisée, thème et image d'origine : vert sombre (0,105,38). */
public class MainFrame extends JFrame {
    // Palette sombre (refonte Claude, choisie) : fond vert
    // foret, surfaces un ton plus clair, texte creme, or RT rationne.
    static final Color FOND = new Color(0x0F1F18);
    static final Color SIDEBAR = new Color(0x0A1711);
    static final Color CARTE = new Color(0x16281E);
    static final Color RAISED = new Color(0x1E3528);
    static final Color INPUT = new Color(0x12241A);
    static final Color HOVER = new Color(0x1C3326);
    static final Color VERT_CLAIR = new Color(0x2A4A36); // ligne selectionnee
    static final Color LIGNE_ALT = new Color(0x182C21);  // ligne alternee
    static final Color BORD = new Color(0x2A4434);       // separateur doux
    static final Color BORD_CHAMP = new Color(0x4A6B57);
    static final Color TEXTE = new Color(0xF2EFE6);      // creme, contraste eleve
    static final Color GRIS = new Color(0xB8C4BB);       // texte secondaire
    static final Color AIDE = new Color(0xA9BBAE);
    static final Color OR = new Color(0xD4AF5A);
    static final Color OR_SURVOL = new Color(0xE2C274);
    static final Color OR_PRESSE = new Color(0xB8954A);
    static final Color SUR_OR = new Color(0x14231B);
    static final Color VERT = new Color(0x1E7A4C);       // Present seulement
    static final Color VERT_FONCE = TEXTE;
    static final Color ROUGE = new Color(0xA83A32);      // Absent seulement
    static final Color DANGER_TEXTE = new Color(0xF0A49C);
    static final Color DESACTIVE_FOND = new Color(0x22362A);
    static final Color DESACTIVE_TEXTE = new Color(0x8FA396);

    private final Dao dao = new Dao();
    private final CardLayout cartes = new CardLayout();
    private final JPanel centre = new JPanel(cartes);
    private final List<JButton> navBoutons = new ArrayList<>();
    private final java.util.Map<String, Remplir> rafraichisseurs = new java.util.HashMap<>();
    private final List<JLabel> compteurs = new ArrayList<>();
    private String carteActive = "accueil";
    private JButton boutonJour;
    private final List<Runnable> valeursParDefautToutes = new ArrayList<>();
    private LocalDate jourCourant = LocalDate.now();
    // Fiche de paie : aperçu affiché dans le logiciel avant impression PDF
    private JComboBox<String> comboPaie;
    private JLabel apercuHint;
    private JPanel apercuCorps;
    private JButton boutonImprimer;
    private Dao.Employe employePaie;
    private int absencesPaie;
    private int montantPaie;
    private JComboBox<String> comboMoisPaie;
    private Dao.FichePaie fichePaie;
    private BarreRecherche recherchePaie;
    private String selectionPaieSouhaitee;
    private boolean majComboPaie;
    private JTextField champDateAbsences;
    private JLabel titreAccueil;
    private javax.swing.Timer minuteurJour;
    private final java.util.Map<String,Integer> quotasRestants = new java.util.HashMap<>();

    public MainFrame() {
        // Au lancement, tout le monde passe en unknown aujourd'hui
        // sauf les déjà pointés présents ou déjà en congé.
        try { dao.initialiserUnknownAujourdhui(); } catch (Exception ignored) {}
        setTitle(I18n.t("title"));
        setIconImages(List.of(Logo.icone(16), Logo.icone(32), Logo.icone(48),
                Logo.icone(64), Logo.icone(128), Logo.icone(256)));
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1280, 800);
        setMinimumSize(new Dimension(1024, 680));
        setResizable(true);
        setLocationRelativeTo(null);
        getContentPane().setBackground(FOND);
        setLayout(new BorderLayout());
        add(barreLaterale(), BorderLayout.WEST);
        centre.setBackground(FOND);
        centre.add(accueil(), "accueil");
        centre.add(panneauEmployes(), "employes");
        centre.add(panneauConges(), "conges");
        centre.add(panneauPointages(), "pointages");
        centre.add(panneauAbsences(), "absences");
        centre.add(panneauRestants(), "restants");
        centre.add(panneauPaie(), "paie");
        centre.add(panneauFeries(), "feries");
        add(centre, BorderLayout.CENTER);
        javax.swing.UIManager.put("OptionPane.background", CARTE);
        javax.swing.UIManager.put("OptionPane.messageForeground", TEXTE);
        javax.swing.UIManager.put("Panel.background", CARTE);
        javax.swing.UIManager.put("Button.disabledText", DESACTIVE_TEXTE);
        String[] ordreNav = {"accueil", "employes", "pointages", "conges",
                "absences", "restants", "paie", "feries"};
        for (int i = 0; i < ordreNav.length; i++) {
            String carte = ordreNav[i];
            getRootPane().getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW)
                    .put(javax.swing.KeyStroke.getKeyStroke("ctrl " + (i + 1)), carte);
            getRootPane().getActionMap().put(carte, new javax.swing.AbstractAction() {
                public void actionPerformed(java.awt.event.ActionEvent e) { montrer(carte); }
            });
        }
        montrer("accueil");
        // Logiciel laissé ouvert après minuit : nouveau jour = unknown du
        // nouveau jour (jour ouvrable), dates par défaut et compteurs à jour.
        minuteurJour = new javax.swing.Timer(30000, e -> {
            LocalDate aujourdhui = LocalDate.now();
            if (aujourdhui.equals(jourCourant)) return;
            jourCourant = aujourdhui;
            try { dao.initialiserUnknownAujourdhui(); } catch (Exception ignored) {}
            valeursParDefautToutes.forEach(Runnable::run);
            reconstruireMoisPaie();
            montrer(carteActive);
        });
        minuteurJour.start();
        // Restauration detectee : absences suspendues jusqu'a validation.
        try {
            Dao.InfosRestauration infos = dao.infosRestauration();
            if (infos.enAttente()) {
                String message = String.format(I18n.t("restoreDetected"),
                        infos.periodePerdue() == null ? "?"
                                : affichageDate(infos.periodePerdue()),
                        infos.dernierNumeroJournal(),
                        infos.fichesManquantes().isEmpty() ? "-"
                                : String.join(", ", infos.fichesManquantes()));
                javax.swing.SwingUtilities.invokeLater(() -> {
                    if (JOptionPane.showConfirmDialog(this, message, "",
                            JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                        try { dao.validerRestauration(); } catch (Exception ignored) { }
                        montrer(carteActive);
                    }
                });
            }
        } catch (Exception ignored) { }
    }

    @Override public void dispose() {
        if (minuteurJour != null) minuteurJour.stop();
        super.dispose();
    }

    private void majTitreAccueil() {
        if (titreAccueil == null) return;
        String dateTxt = LocalDate.now().format(DateTimeFormatter.ofPattern(
                "EEEE dd.MM.yyyy", switch (I18n.lang()) {
                    case FR -> java.util.Locale.FRENCH;
                    case DE -> java.util.Locale.GERMAN;
                    case EN -> java.util.Locale.ENGLISH;
                }));
        titreAccueil.setText((switch (I18n.lang()) {
            case FR -> "Bonjour. "; case EN -> "Hello. "; case DE -> "Guten Tag. ";
        }) + dateTxt);
    }

    private JLabel toast;
    private javax.swing.Timer toastTimer;
    private void montrerToast(String message) {
        if (toast == null) {
            toast = new JLabel() {
                @Override public boolean contains(int x, int y) { return false; }
            };
            toast.setOpaque(true);
            toast.setBackground(RAISED);
            toast.setForeground(TEXTE);
            toast.setFont(new Font("SansSerif", Font.BOLD, 13));
            toast.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(OR, 1, true),
                    new EmptyBorder(10, 16, 10, 16)));
            toast.setVisible(false);
            getLayeredPane().add(toast, javax.swing.JLayeredPane.POPUP_LAYER);
        }
        toast.setText(message);
        Dimension d = toast.getPreferredSize();
        toast.setBounds(getWidth() - d.width - 32, getHeight() - d.height - 48,
                d.width, d.height);
        toast.setVisible(true);
        if (toastTimer != null) toastTimer.stop();
        toastTimer = new javax.swing.Timer(4000, e -> toast.setVisible(false));
        toastTimer.setRepeats(false);
        toastTimer.start();
    }

    private void montrer(String carte) {
        carteActive = carte;
        cartes.show(centre, carte);
        for (JButton b : navBoutons) b.repaint();
        Remplir r = rafraichisseurs.get(carte);
        if (r != null) executer(r);
        majTitreAccueil();
        majBoutonJour();
        majCompteurs();
    }

    private void majCompteurs() {
        if (compteurs.size() != 4) return;
        compteurs.get(0).setText(compter(() -> (int) dao.employes().stream().filter(e -> !e.archive()).count()));
        compteurs.get(1).setText(compter(() -> (int) dao.nombreCongesReels()));
        compteurs.get(2).setText(compter(() -> (int) dao.nombreAbsentsAujourdhui()));
        compteurs.get(3).setText(compter(() -> (int) dao.nombreUnknownPasses()));
    }

    // ---------- Composants modernes ----------
    static class Carte extends JPanel {
        boolean survol;
        Carte() { setOpaque(false); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(survol || isFocusOwner() ? HOVER : CARTE);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            g2.setColor(survol || isFocusOwner() ? OR : BORD);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    static class BoutonRond extends JButton {
        private final Color fond;
        private final Color fondSurvol;
        private final Color texteCouleur;
        private final boolean contour;
        private boolean survol;
        BoutonRond(String texte, Color fond, Color texteCouleur) {
            this(texte, fond, texteCouleur, false);
        }
        BoutonRond(String texte, Color fond, Color texteCouleur, boolean contour) {
            super(texte);
            this.fond = fond;
            this.fondSurvol = fond.equals(OR) ? OR_SURVOL : HOVER;
            this.texteCouleur = texteCouleur;
            this.contour = contour;
            setForeground(texteCouleur);
            setFont(new Font("SansSerif", Font.BOLD, 14));
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(8, 16, 8, 16));
            setMinimumSize(new Dimension(96, 36));
            addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent e) { survol = true; repaint(); }
                public void mouseExited(MouseEvent e) { survol = false; repaint(); }
            });
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (!isEnabled()) {
                g2.setColor(DESACTIVE_FOND);
                g2.fillRoundRect(2, 2, getWidth() - 4, getHeight() - 4, 6, 6);
                setForeground(DESACTIVE_TEXTE);
            } else if (contour) {
                if (survol) {
                    g2.setColor(getModel().isPressed() ? VERT_CLAIR : HOVER);
                    g2.fillRoundRect(2, 2, getWidth() - 4, getHeight() - 4, 6, 6);
                }
                g2.setColor(texteCouleur.equals(DANGER_TEXTE) ? DANGER_TEXTE : BORD_CHAMP);
                g2.drawRoundRect(2, 2, getWidth() - 5, getHeight() - 5, 6, 6);
                setForeground(texteCouleur);
            } else {
                g2.setColor(getModel().isPressed() && fond.equals(OR) ? OR_PRESSE
                        : survol ? fondSurvol : fond);
                g2.fillRoundRect(2, 2, getWidth() - 4, getHeight() - 4, 6, 6);
                setForeground(texteCouleur);
            }
            if (isFocusOwner()) {
                g2.setColor(fond.equals(OR) && !contour ? TEXTE : OR);
                g2.setStroke(new java.awt.BasicStroke(2));
                g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 6, 6);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private JButton bouton(String cle, Runnable action) {
        // Action principale unique de l'écran : or, texte sombre.
        JButton b = new BoutonRond(I18n.t(cle), OR, SUR_OR);
        b.addActionListener(e -> action.run());
        return b;
    }

    private JButton boutonSecondaire(String cle, Runnable action) {
        JButton b = new BoutonRond(I18n.t(cle), CARTE, TEXTE, true);
        b.addActionListener(e -> action.run());
        return b;
    }

    private JButton boutonDanger(String cle, Runnable action) {
        JButton b = new BoutonRond(I18n.t(cle), CARTE, DANGER_TEXTE, true);
        b.addActionListener(e -> action.run());
        return b;
    }

    // Vert et rouge réservés au pointage.
    private JButton boutonPresent(String cle, Runnable action) {
        JButton b = new BoutonRond(I18n.t(cle), VERT, Color.WHITE);
        b.addActionListener(e -> action.run());
        return b;
    }

    private JButton boutonAbsent(String cle, Runnable action) {
        JButton b = new BoutonRond(I18n.t(cle), ROUGE, Color.WHITE);
        b.addActionListener(e -> action.run());
        return b;
    }

    private void styleCombo(JComboBox<String> combo) {
        combo.setFont(new Font("SansSerif", Font.PLAIN, 14));
        combo.setBackground(INPUT);
        combo.setForeground(TEXTE);
        combo.setBorder(BorderFactory.createLineBorder(BORD_CHAMP, 1, true));
        combo.setPreferredSize(new Dimension(220, 36));
    }

    private JLabel titrePage(String cle) {
        JLabel l = new JLabel(I18n.t(cle));
        l.setFont(new Font("SansSerif", Font.BOLD, 24));
        l.setForeground(TEXTE);
        return l;
    }

    private JTextField champ() {
        JTextField f = new JTextField();
        f.setFont(new Font("SansSerif", Font.PLAIN, 14));
        f.setBackground(INPUT);
        f.setForeground(TEXTE);
        f.setCaretColor(OR);
        f.setSelectionColor(VERT_CLAIR);
        f.setSelectedTextColor(TEXTE);
        javax.swing.border.Border repos = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORD_CHAMP, 1, true),
                new EmptyBorder(7, 10, 7, 10));
        javax.swing.border.Border focus = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(OR, 2, true),
                new EmptyBorder(6, 9, 6, 9));
        f.setBorder(repos);
        f.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusGained(java.awt.event.FocusEvent e) { f.setBorder(focus); }
            public void focusLost(java.awt.event.FocusEvent e) { f.setBorder(repos); }
        });
        f.setPreferredSize(new Dimension(220, 36));
        return f;
    }

    /** Normalisation recherche : casse et accents ignorés. */
    static String normaliserRecherche(String texte) {
        if (texte == null) return "";
        return java.text.Normalizer.normalize(texte, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace("\u2019", "").replace("\u02BC", "").replace("'", "")
                .replace("ß", "ss").replace("ẞ", "ss")
                .replace("œ", "oe").replace("Œ", "oe")
                .replace("æ", "ae").replace("Æ", "ae")
                .toLowerCase();
    }

    /**
     * Tous les mots tapés doivent se trouver dans les valeurs affichées.
     * Dates acceptées en jj.mm.aaaa, aaaa-mm-jj et sans séparateurs.
     */
    static boolean correspondRecherche(String requete, Object... valeurs) {
        String q = normaliserRecherche(requete == null ? "" : requete.trim());
        if (q.isEmpty()) return true;
        StringBuilder sb = new StringBuilder();
        for (Object v : valeurs) {
            if (v == null) continue;
            String texte = String.valueOf(v);
            sb.append(' ').append(normaliserRecherche(texte));
            sb.append(' ').append(normaliserRecherche(texte)
                    .replaceAll("[\\s\\u00A0\\u202F\\u2009_]", ""));
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("(\\d{2})\\.(\\d{2})\\.(\\d{4})").matcher(texte);
            while (m.find())
                sb.append(' ').append(m.group(3)).append('-').append(m.group(2))
                        .append('-').append(m.group(1))
                        .append(' ').append(m.group(1)).append('/').append(m.group(2))
                        .append('/').append(m.group(3));
        }
        String foin = sb.toString();
        for (String mot : q.split("\\s+"))
            if (!mot.isEmpty() && !foin.contains(mot)) return false;
        return true;
    }

    /**
     * Barre de recherche instantanée commune : libellé, champ clair,
     * bouton × pour effacer, filtre à chaque frappe. La table liée
     * affiche « Aucun résultat » quand la recherche ne donne rien.
     */
    final class BarreRecherche extends JPanel {
        final JTextField champRecherche = champ();
        private final JButton effacerBtn;
        private JTable tableLiee;

        BarreRecherche(int largeurChamp, Runnable surChangement) {
            super(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            setOpaque(false);
            JLabel label = new JLabel(I18n.t("search"));
            label.setFont(new Font("SansSerif", Font.BOLD, 13));
            label.setForeground(GRIS);
            label.setLabelFor(champRecherche);
            champRecherche.setPreferredSize(new Dimension(largeurChamp, 36));
            champRecherche.putClientProperty("JTextField.placeholderText",
                    I18n.t("searchHint"));
            champRecherche.setToolTipText(I18n.t("searchHint"));
            effacerBtn = new BoutonRond("×", CARTE, TEXTE, true);
            effacerBtn.setFont(new Font("SansSerif", Font.BOLD, 16));
            effacerBtn.setPreferredSize(new Dimension(36, 36));
            effacerBtn.setMargin(new Insets(0, 0, 0, 0));
            effacerBtn.setBorder(new EmptyBorder(0, 0, 0, 0));
            effacerBtn.setMinimumSize(new Dimension(36, 36));
            effacerBtn.setToolTipText(I18n.t("clearSearch"));
            effacerBtn.getAccessibleContext().setAccessibleName(I18n.t("clearSearch"));
            effacerBtn.setEnabled(false);
            effacerBtn.addActionListener(e -> {
                champRecherche.setText("");
                champRecherche.requestFocusInWindow();
            });
            champRecherche.getDocument().addDocumentListener(new DocumentListener() {
                public void insertUpdate(DocumentEvent e) { change(); }
                public void removeUpdate(DocumentEvent e) { change(); }
                public void changedUpdate(DocumentEvent e) { change(); }
                private void change() {
                    effacerBtn.setEnabled(!champRecherche.getText().isEmpty());
                    if (tableLiee != null) {
                        tableLiee.putClientProperty("rechercheActive",
                                !champRecherche.getText().trim().isEmpty());
                    }
                    surChangement.run();
                }
            });
            add(label);
            add(champRecherche);
            add(effacerBtn);
        }

        String texte() { return champRecherche.getText().trim(); }

        void effacer() {
            if (!champRecherche.getText().isEmpty()) champRecherche.setText("");
        }

        void lierTable(JTable t) {
            tableLiee = t;
            t.putClientProperty("rechercheActive", !texte().isEmpty());
        }
    }

    private JTable tableModerne(String[] colonnes) {
        DefaultTableModel modele = new DefaultTableModel(colonnes, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable t = new JTable(modele);
        t.setFont(new Font("SansSerif", Font.PLAIN, 14));
        t.setBackground(CARTE);
        t.setForeground(TEXTE);
        t.setRowHeight(40);
        t.setShowVerticalLines(false);
        t.setShowHorizontalLines(true);
        t.setGridColor(BORD);
        t.setIntercellSpacing(new Dimension(0, 0));
        t.setSelectionBackground(VERT_CLAIR);
        t.setSelectionForeground(TEXTE);
        t.setFillsViewportHeight(true);
        // Toujours defilement horizontal plutot que colonnes ecrasees :
        // les largeurs sont calculees sur le contenu (ajusterLargeurs),
        // le tableau remplit la zone si la place suffit, sinon il defile
        // de gauche a droite avec l'en-tete aligne.
        t.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        JTableHeader h = t.getTableHeader();
        h.setFont(new Font("SansSerif", Font.BOLD, 13));
        h.setBackground(RAISED);
        h.setForeground(GRIS);
        h.setPreferredSize(new Dimension(0, 36));
        h.setReorderingAllowed(false);
        h.setBorder(BorderFactory.createEmptyBorder());
        DefaultTableCellRenderer rendu = new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable table, Object v,
                    boolean sel, boolean focus, int row, int col) {
                Component c = super.getTableCellRendererComponent(table, v, sel, focus, row, col);
                if (estHighlight(table, row)) {
                    c.setBackground(OR);
                    c.setForeground(SUR_OR);
                    c.setFont(c.getFont().deriveFont(Font.BOLD));
                } else if (!sel) {
                    c.setBackground(row % 2 == 0 ? CARTE : LIGNE_ALT);
                    c.setForeground(TEXTE);
                    c.setFont(c.getFont().deriveFont(Font.PLAIN));
                } else {
                    c.setForeground(TEXTE);
                }
                setToolTipText(v == null ? null : String.valueOf(v));
                if (v != null && String.valueOf(v).startsWith("<"))
                    setText(" " + v);
                setBorder(new EmptyBorder(0, 12, 0, 12));
                return c;
            }
        };
        for (int i = 0; i < colonnes.length; i++)
            t.getColumnModel().getColumn(i).setCellRenderer(rendu);
        // En-tête sans bordures claires du look par défaut.
        h.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable table, Object v,
                    boolean sel, boolean focus, int row, int col) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(
                        table, v, sel, focus, row, col);
                l.setBackground(RAISED);
                l.setForeground(GRIS);
                l.setFont(new Font("SansSerif", Font.BOLD, 13));
                l.setHorizontalAlignment(SwingConstants.LEFT);
                l.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, BORD),
                        new EmptyBorder(0, 12, 0, 12)));
                l.setToolTipText(v == null ? null : String.valueOf(v));
                return l;
            }
        });
        ajusterLargeurs(t);
        return t;
    }

    /**
     * Largeurs de colonnes sur le contenu reel : en-tete et cellule la
     * plus longue, marges comprises, jamais tronque. Si le total tient
     * dans la zone visible, le surplus est reparti pour que le tableau
     * remplisse toute la largeur ; sinon les largeurs restent et le
     * defilement horizontal prend le relais, en-tete aligne.
     */
    static void ajusterLargeurs(JTable t) {
        if (Boolean.TRUE.equals(t.getClientProperty("ajustementEnCours"))) return;
        t.putClientProperty("ajustementEnCours", Boolean.TRUE);
        try {
            java.awt.FontMetrics fmEntete = t.getFontMetrics(
                    new Font("SansSerif", Font.BOLD, 13));
            // Gras 14 : couvre aussi la ligne highlight en gras.
            java.awt.FontMetrics fmCellule = t.getFontMetrics(
                    new Font("SansSerif", Font.BOLD, 14));
            int n = t.getColumnCount();
            int[] souhaitees = new int[n];
            int total = 0;
            for (int vue = 0; vue < n; vue++) {
                int modele = t.convertColumnIndexToModel(vue);
                Object entete = t.getColumnModel().getColumn(vue).getHeaderValue();
                String texteEntete = entete == null ? "" : String.valueOf(entete);
                int largeur = fmEntete.stringWidth(texteEntete) + 30;
                // Barre de progression des jours restants : 120 + nombre.
                if (texteEntete.equals(I18n.t("remainingDays")))
                    largeur = Math.max(largeur, 215);
                for (int r = 0; r < t.getModel().getRowCount(); r++) {
                    Object v = t.getModel().getValueAt(r, modele);
                    if (v != null)
                        largeur = Math.max(largeur,
                                fmCellule.stringWidth(String.valueOf(v)) + 30);
                }
                souhaitees[vue] = Math.max(90, Math.min(460, largeur));
                total += souhaitees[vue];
            }
            int zone = 0;
            if (t.getParent() instanceof javax.swing.JViewport vp)
                zone = vp.getWidth();
            int surplus = zone - total;
            for (int vue = 0; vue < n; vue++) {
                int finale = souhaitees[vue];
                if (surplus > 0 && total > 0)
                    finale += (int) Math.round(
                            (double) surplus * souhaitees[vue] / total);
                javax.swing.table.TableColumn col =
                        t.getColumnModel().getColumn(vue);
                col.setMinWidth(souhaitees[vue]);
                col.setMaxWidth(1200);
                if (col.getPreferredWidth() != finale)
                    col.setPreferredWidth(finale);
                if (col.getWidth() != finale) col.setWidth(finale);
            }
        } finally {
            t.putClientProperty("ajustementEnCours", Boolean.FALSE);
        }
    }

    private JScrollPane scrollModerne(JTable t) {
        JScrollPane s = new JScrollPane(t) {
            @Override public void paint(Graphics g) {
                super.paint(g);
                if (t.getRowCount() > 0) return;
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                boolean recherche = Boolean.TRUE.equals(
                        t.getClientProperty("rechercheActive"));
                String titre = recherche ? switch (I18n.lang()) {
                    case FR -> "Aucun résultat";
                    case EN -> "No results";
                    case DE -> "Keine Treffer";
                } : switch (I18n.lang()) {
                    case FR -> "Aucune donnée";
                    case EN -> "No data yet";
                    case DE -> "Noch keine Daten";
                };
                String aide = recherche ? switch (I18n.lang()) {
                    case FR -> "Essayez un autre mot ou effacez la recherche.";
                    case EN -> "Try another word or clear the search.";
                    case DE -> "Anderes Wort versuchen oder Suche löschen.";
                } : switch (I18n.lang()) {
                    case FR -> "Rien à afficher pour le moment.";
                    case EN -> "Nothing to show for now.";
                    case DE -> "Zurzeit nichts anzuzeigen.";
                };
                g2.setColor(TEXTE);
                g2.setFont(new Font("SansSerif", Font.BOLD, 17));
                int w1 = g2.getFontMetrics().stringWidth(titre);
                g2.drawString(titre, (getWidth() - w1) / 2, getHeight() / 2);
                g2.setColor(GRIS);
                g2.setFont(new Font("SansSerif", Font.PLAIN, 14));
                int w2 = g2.getFontMetrics().stringWidth(aide);
                g2.drawString(aide, (getWidth() - w2) / 2, getHeight() / 2 + 24);
                g2.dispose();
            }
        };
        s.setBorder(BorderFactory.createEmptyBorder());
        s.getViewport().setBackground(CARTE);
        s.setBackground(CARTE);
        s.setHorizontalScrollBarPolicy(
                JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        s.setVerticalScrollBarPolicy(
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        s.getHorizontalScrollBar().setUnitIncrement(24);
        s.getVerticalScrollBar().setUnitIncrement(24);
        // Remplir la zone quand la fenetre change de taille, defiler
        // horizontalement quand le contenu depasse.
        s.getViewport().addComponentListener(
                new java.awt.event.ComponentAdapter() {
                    @Override public void componentResized(
                            java.awt.event.ComponentEvent e) {
                        ajusterLargeurs(t);
                    }
                });
        t.getModel().addTableModelListener(e -> {
            if (Boolean.TRUE.equals(t.getClientProperty("remplissage"))) return;
            ajusterLargeurs(t);
            s.repaint();
        });
        return s;
    }

    // ---------- Barre latérale ----------
    private JPanel barreLaterale() {
        JPanel p = new JPanel();
        p.setBackground(SIDEBAR);
        p.setPreferredSize(new Dimension(232, 0));
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(new EmptyBorder(26, 18, 20, 18));

        JPanel entete = new JPanel(new BorderLayout(12, 0));
        entete.setOpaque(false);
        entete.setAlignmentX(Component.LEFT_ALIGNMENT);
        entete.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
        entete.add(new JLabel(Logo.rond(48)), BorderLayout.WEST);
        JPanel titres = new JPanel();
        titres.setOpaque(false);
        titres.setLayout(new BoxLayout(titres, BoxLayout.Y_AXIS));
        JLabel logo = new JLabel("Pointage & Congés");
        logo.setFont(new Font("SansSerif", Font.BOLD, 13));
        logo.setForeground(TEXTE);
        titres.add(Box.createVerticalGlue());
        titres.add(logo);
        JLabel sous = new JLabel("Raoul Tsimanoitse");
        sous.setFont(new Font("SansSerif", Font.PLAIN, 11));
        sous.setForeground(GRIS);
        titres.add(sous);
        titres.add(Box.createVerticalGlue());
        entete.add(titres, BorderLayout.CENTER);
        p.add(entete);
        p.add(Box.createVerticalStrut(28));

        p.add(boutonNav("title", "accueil", true));
        p.add(boutonNav("employees", "employes", false));
        p.add(boutonNav("attendance", "pointages", false));
        p.add(boutonNav("leaves", "conges", false));
        p.add(boutonNav("absences", "absences", false));
        p.add(boutonNav("remaining", "restants", false));
        p.add(boutonNav("payslip", "paie", false));
        p.add(Box.createVerticalGlue());
        p.add(boutonNav("holidays", "feries", false));
        p.add(Box.createVerticalStrut(16));
        JLabel langue = new JLabel(I18n.t("language"));
        langue.setFont(new Font("SansSerif", Font.BOLD, 12));
        langue.setForeground(GRIS);
        langue.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(langue);
        p.add(Box.createVerticalStrut(6));
        JComboBox<String> choix = new JComboBox<>(new String[]{"English", "Français", "Deutsch"});
        choix.setSelectedItem(switch (I18n.lang()) {
            case EN -> "English"; case FR -> "Français"; case DE -> "Deutsch";
        });
        styleCombo(choix);
        choix.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        choix.setAlignmentX(Component.LEFT_ALIGNMENT);
        choix.addActionListener(e -> {
            I18n.Lang nouvelle = switch ((String) choix.getSelectedItem()) {
                case "Français" -> I18n.Lang.FR;
                case "Deutsch" -> I18n.Lang.DE;
                default -> I18n.Lang.EN;
            };
            if (nouvelle == I18n.lang()) return;
            I18n.setLang(nouvelle);
            java.awt.Rectangle bornes = getBounds();
            int etat = getExtendedState();
            MainFrame f = new MainFrame();
            f.setBounds(bornes);
            f.setExtendedState(etat);
            f.montrer(carteActive);
            f.setVisible(true);
            dispose();
        });
        p.add(choix);
        p.add(Box.createVerticalStrut(14));
        JButton quitter = new BoutonRond(I18n.t("quit"), SIDEBAR, TEXTE, true);
        quitter.setAlignmentX(Component.LEFT_ALIGNMENT);
        quitter.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        quitter.addActionListener(e -> System.exit(0));
        p.add(quitter);
        return p;
    }

    private JButton boutonNav(String cle, String carte, boolean accueil) {
        String texte = switch (cle) {
            case "employees" -> switch (I18n.lang()) { case FR -> "Employés"; case EN -> "Employees"; case DE -> "Mitarbeiter"; };
            case "attendance" -> switch (I18n.lang()) { case FR -> "Pointages"; case EN -> "Attendance"; case DE -> "Anwesenheit"; };
            case "leaves" -> switch (I18n.lang()) { case FR -> "Congés"; case EN -> "Leaves"; case DE -> "Urlaub"; };
            case "absences" -> switch (I18n.lang()) { case FR -> "Absences"; case EN -> "Absences"; case DE -> "Abwesenheiten"; };
            case "remaining" -> switch (I18n.lang()) { case FR -> "Jours restants"; case EN -> "Remaining days"; case DE -> "Resturlaub"; };
            case "holidays" -> switch (I18n.lang()) { case FR -> "Jours fériés"; case EN -> "Holidays"; case DE -> "Feiertage"; };
            default -> I18n.t(cle);
        };
        if (accueil) {
            texte = switch (I18n.lang()) {
                case FR -> "Accueil";
                case EN -> "Home";
                case DE -> "Start";
            };
        }
        JButton b = new JButton(texte) {
            private boolean survol;
            { addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent e) { survol = true; repaint(); }
                public void mouseExited(MouseEvent e) { survol = false; repaint(); }
            }); }
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                boolean actif = carte != null && carte.equals(carteActive);
                if (actif || survol) {
                    g2.setColor(actif ? RAISED : CARTE);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
                }
                if (actif) {
                    g2.setColor(OR);
                    g2.fillRect(0, 6, 3, getHeight() - 12);
                }
                setForeground(actif || survol ? TEXTE : GRIS);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        b.setFont(new Font("SansSerif", Font.BOLD, 14));
        b.getAccessibleContext().setAccessibleName(texte);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setFocusPainted(false);
        b.setBorderPainted(false);
        b.setContentAreaFilled(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(new EmptyBorder(11, 20, 11, 12));
        b.setAlignmentX(Component.LEFT_ALIGNMENT);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        b.setPreferredSize(new Dimension(196, 44));
        if (carte != null) {
            b.addActionListener(e -> montrer(carte));
            navBoutons.add(b);
        }
        return b;
    }

    // ---------- Accueil ----------
    private JPanel accueil() {
        JPanel p = new JPanel(new BorderLayout(0, 16));
        p.setBackground(FOND);
        p.setBorder(new EmptyBorder(24, 24, 24, 24));
        JPanel haut = new JPanel(new BorderLayout(16, 0));
        haut.setOpaque(false);
        String dateTxt = LocalDate.now().format(DateTimeFormatter.ofPattern(
                "EEEE dd.MM.yyyy", switch (I18n.lang()) {
                    case FR -> java.util.Locale.FRENCH;
                    case DE -> java.util.Locale.GERMAN;
                    case EN -> java.util.Locale.ENGLISH;
                }));
        JLabel titre = new JLabel((switch (I18n.lang()) {
            case FR -> "Bonjour. "; case EN -> "Hello. "; case DE -> "Guten Tag. ";
        }) + dateTxt);
        titreAccueil = titre;
        titre.setFont(new Font("SansSerif", Font.BOLD, 24));
        titre.setForeground(TEXTE);
        haut.add(titre, BorderLayout.WEST);
        // Coin du jour : bouton qui inverse ouvré / non-ouvré (exception
        // persistée par date, recliquer annule).
        boutonJour = new BoutonRond("", RAISED, TEXTE, true);
        boutonJour.setFont(new Font("SansSerif", Font.BOLD, 13));
        boutonJour.setToolTipText(I18n.t("dayToggleTip"));
        boutonJour.addActionListener(e -> inverserJourAujourdhui());
        majBoutonJour();
        haut.add(boutonJour, BorderLayout.EAST);
        p.add(haut, BorderLayout.NORTH);

        JPanel centreAccueil = new JPanel(new BorderLayout(0, 16));
        centreAccueil.setOpaque(false);
        JPanel stats = new JPanel(new GridLayout(1, 4, 16, 0));
        stats.setOpaque(false);
        stats.setPreferredSize(new Dimension(0, 136));
        stats.add(carteStat(switch (I18n.lang()) { case FR -> "Employés"; case EN -> "Employees"; case DE -> "Mitarbeiter"; },
                compter(() -> (int) dao.employes().stream().filter(e -> !e.archive()).count()), "employes"));
        stats.add(carteStat(switch (I18n.lang()) { case FR -> "En congé"; case EN -> "On leave"; case DE -> "Im Urlaub"; },
                compter(() -> (int) dao.nombreCongesReels()), "conges"));
        stats.add(carteStat(switch (I18n.lang()) { case FR -> "Absents du jour"; case EN -> "Absent today"; case DE -> "Heute abwesend"; },
                compter(() -> (int) dao.nombreAbsentsAujourdhui()), "absences",
                () -> { if (champDateAbsences != null)
                    champDateAbsences.setText(LocalDate.now().format(FORMAT_DATE)); }));
        stats.add(carteStat(I18n.t("unknownReason"),
                compter(() -> (int) dao.nombreUnknownPasses()), "absences",
                () -> { if (champDateAbsences != null) {
                    try {
                        LocalDate d = dao.derniereAbsenceUnknownPassee();
                        champDateAbsences.setText((d == null ? LocalDate.now() : d)
                                .format(FORMAT_DATE));
                    } catch (Exception ignored) { }
                } }));
        centreAccueil.add(stats, BorderLayout.NORTH);

        byte[] octets = java.util.Base64.getDecoder().decode(ImageAccueil.BASE64);
        if (octets.length > 0) {
            ImageIcon icone = new ImageIcon(octets);
            JLabel image = new JLabel() {
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                            RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g2.setClip(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 10, 10));
                    Image img = icone.getImage();
                    double echelle = Math.max((double) getWidth() / img.getWidth(null),
                            (double) getHeight() / img.getHeight(null));
                    int w = (int) Math.ceil(img.getWidth(null) * echelle);
                    int h = (int) Math.ceil(img.getHeight(null) * echelle);
                    g2.drawImage(img, (getWidth() - w) / 2, (getHeight() - h) / 2, w, h, null);
                    g2.dispose();
                }
            };
            image.setMinimumSize(new Dimension(0, 120));
            centreAccueil.add(image, BorderLayout.CENTER);
        }
        p.add(centreAccueil, BorderLayout.CENTER);
        return p;
    }

    private interface Compteur { int run() throws Exception; }
    private String compter(Compteur c) {
        try { return String.valueOf(c.run()); } catch (Exception e) { return "–"; }
    }

    /** Libellé du bouton du jour : état effectif + action d'inversion. */
    private void majBoutonJour() {
        if (boutonJour == null) return;
        try {
            LocalDate aujourdhui = LocalDate.now();
            boolean ouvre = dao.estJourOuvre(aujourdhui);
            boolean exception = dao.exceptionJour(aujourdhui) != null;
            String etat = I18n.t(ouvre ? "workingDay" : "nonWorkingDayShort");
            String action = I18n.t(ouvre ? "makeNonWorking" : "makeWorking");
            boutonJour.setText((exception ? I18n.t("exceptionDay") + " | " : "")
                    + etat + "  ->  " + action);
            boutonJour.getAccessibleContext().setAccessibleName(boutonJour.getText());
        } catch (Exception ignored) {}
    }

    private void inverserJourAujourdhui() {
        try {
            boolean ouvre = dao.estJourOuvre(LocalDate.now());
            String message = String.format(
                    I18n.t(ouvre ? "confirmMakeNonWorking" : "confirmMakeWorking"),
                    dao.impactInversionJour(LocalDate.now()));
            if (JOptionPane.showConfirmDialog(this, message, "",
                    JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            boolean nouvelEtat = dao.inverserJour(LocalDate.now());
            majBoutonJour();
            majCompteurs();
            rafraichisseurs.values().forEach(r -> executer(r));
            montrerToast(I18n.t(nouvelEtat ? "dayFlippedWorking" : "dayFlippedNonWorking"));
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, I18n.t("error"));
        }
    }

    private JPanel carteStat(String texte, String valeur, String carteCible) {
        return carteStat(texte, valeur, carteCible, null);
    }

    private JPanel carteStat(String texte, String valeur, String carteCible,
                             Runnable avantOuverture) {
        Carte s = new Carte();
        s.setLayout(new BoxLayout(s, BoxLayout.Y_AXIS));
        s.setBorder(new EmptyBorder(20, 20, 20, 20));
        s.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        s.setFocusable(true);
        String destination = switch (carteCible) {
            case "employes" -> I18n.t("employees");
            case "conges" -> I18n.t("leaves");
            default -> I18n.t("absences");
        };
        s.setToolTipText(String.format(I18n.t("openCard"), destination));
        s.getAccessibleContext().setAccessibleName(
                texte + " — " + String.format(I18n.t("openCard"), destination));
        JLabel n = new JLabel(valeur);
        n.setFont(new Font("SansSerif", Font.BOLD, 40));
        n.setForeground(TEXTE);
        compteurs.add(n);
        // Libellé long (carte unknown) : deux lignes au lieu d'être tronqué.
        String affiche = texte.contains(" — ")
                ? "<html>" + texte.replace(" — ", "<br>") + "</html>"
                : texte.length() > 22
                    ? "<html>" + texte.replace(" ", "<br>") + "</html>"
                    : texte;
        JLabel l = new JLabel(affiche);
        l.setToolTipText(texte);
        l.setFont(new Font("SansSerif", Font.PLAIN, texte.length() > 22 ? 12 : 13));
        l.setForeground(GRIS);
        s.add(n);
        s.add(Box.createVerticalStrut(4));
        s.add(l);
        s.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                if (avantOuverture != null) avantOuverture.run();
                montrer(carteCible);
            }
            public void mouseEntered(MouseEvent e) { s.survol = true; s.repaint(); }
            public void mouseExited(MouseEvent e) { s.survol = false; s.repaint(); }
        });
        s.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusGained(java.awt.event.FocusEvent e) { s.repaint(); }
            public void focusLost(java.awt.event.FocusEvent e) { s.repaint(); }
        });
        s.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent e) {
                if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER
                        || e.getKeyCode() == java.awt.event.KeyEvent.VK_SPACE) {
                    if (avantOuverture != null) avantOuverture.run();
                    montrer(carteCible);
                }
            }
        });
        return s;
    }

    /**
     * Champ employé des congés : autocomplétion moderne. Les employés
     * n'apparaissent que pendant la frappe, dans un petit affichage flottant
     * sous le champ. Recherche par prénom, nom ou numéro.
     */
    final class RechercheEmploye extends JPanel {
        final JTextField recherche = champ();
        private final DefaultListModel<String> modele = new DefaultListModel<>();
        private final JList<String> liste = new JList<>(modele);
        private final JPopupMenu popup = new JPopupMenu();
        private java.util.List<String[]> tous = java.util.List.of();
        private java.util.List<String[]> affiches = java.util.List.of();
        private String selectionne;
        private String libelleSelectionne;
        private boolean majInterne;

        RechercheEmploye() {
            super(new BorderLayout());
            setOpaque(false);
            recherche.putClientProperty("JTextField.placeholderText", I18n.t("searchHint"));
            liste.setFont(new Font("SansSerif", Font.PLAIN, 14));
            liste.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            liste.setBackground(RAISED);
            liste.setForeground(TEXTE);
            liste.setSelectionBackground(VERT_CLAIR);
            liste.setSelectionForeground(TEXTE);
            liste.setFixedCellHeight(36);
            JScrollPane scroll = new JScrollPane(liste);
            scroll.setBorder(BorderFactory.createLineBorder(BORD_CHAMP, 1, true));
            scroll.getViewport().setBackground(RAISED);
            popup.setBorder(BorderFactory.createEmptyBorder());
            popup.setFocusable(false);
            popup.add(scroll);
            add(recherche, BorderLayout.CENTER);

            recherche.getDocument().addDocumentListener(new DocumentListener() {
                public void insertUpdate(DocumentEvent e) { frappe(); }
                public void removeUpdate(DocumentEvent e) { frappe(); }
                public void changedUpdate(DocumentEvent e) { frappe(); }
            });
            liste.addMouseListener(new java.awt.event.MouseAdapter() {
                public void mouseClicked(java.awt.event.MouseEvent e) { choisir(); }
            });
            recherche.addKeyListener(new java.awt.event.KeyAdapter() {
                public void keyPressed(java.awt.event.KeyEvent e) {
                    if (!popup.isVisible()) return;
                    int i = liste.getSelectedIndex();
                    if (e.getKeyCode() == java.awt.event.KeyEvent.VK_DOWN) {
                        liste.setSelectedIndex(Math.min(i + 1, modele.size() - 1));
                        liste.ensureIndexIsVisible(liste.getSelectedIndex());
                        e.consume();
                    } else if (e.getKeyCode() == java.awt.event.KeyEvent.VK_UP) {
                        liste.setSelectedIndex(Math.max(i - 1, 0));
                        liste.ensureIndexIsVisible(liste.getSelectedIndex());
                        e.consume();
                    } else if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER) {
                        choisir();
                        e.consume();
                    } else if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ESCAPE) {
                        popup.setVisible(false);
                        e.consume();
                    }
                }
            });
            recherche.addFocusListener(new java.awt.event.FocusAdapter() {
                public void focusLost(java.awt.event.FocusEvent e) {
                    javax.swing.Timer t = new javax.swing.Timer(150,
                            ev -> popup.setVisible(false));
                    t.setRepeats(false);
                    t.start();
                }
            });
        }

        private static String libelle(String[] o) {
            return o[1] + " " + o[2] + " \u2014 " + o[0];
        }

        private void frappe() {
            if (majInterne) return;
            String texte = recherche.getText();
            if (libelleSelectionne != null && !texte.equals(libelleSelectionne)) {
                selectionne = null;
                libelleSelectionne = null;
            }
            if (texte.trim().isEmpty() || texte.equals(libelleSelectionne)) {
                popup.setVisible(false);
                return;
            }
            // Libellé exact tapé ou collé sans cliquer : employé choisi.
            for (String[] o : tous) {
                if (libelle(o).equals(texte.trim())) {
                    selectionne = o[0];
                    libelleSelectionne = texte.trim();
                    popup.setVisible(false);
                    return;
                }
            }
            String q = Dao.normaliser(texte.trim());
            affiches = tous.stream().filter(o -> {
                String t = Dao.normaliser(o[1] + " " + o[2] + " " + o[0]);
                for (String mot : q.split("\\s+"))
                    if (!mot.isEmpty() && !t.contains(mot)) return false;
                return true;
            }).limit(50).toList();
            modele.clear();
            affiches.forEach(o -> modele.addElement(libelle(o)));
            if (affiches.isEmpty()) {
                popup.setVisible(false);
                return;
            }
            liste.setSelectedIndex(0);
            int hauteur = Math.min(affiches.size(), 6) * 36 + 4;
            popup.setPopupSize(Math.max(recherche.getWidth(), 220), hauteur);
            if (recherche.isShowing()) popup.show(recherche, 0, recherche.getHeight() + 4);
            recherche.requestFocusInWindow();
        }

        private void choisir() {
            int i = liste.getSelectedIndex();
            if (i < 0 || i >= affiches.size()) return;
            selectionne = affiches.get(i)[0];
            libelleSelectionne = libelle(affiches.get(i));
            majInterne = true;
            recherche.setText(libelleSelectionne);
            majInterne = false;
            popup.setVisible(false);
            recherche.requestFocusInWindow();
        }

        void rafraichir(java.util.List<String[]> options) {
            tous = options;
            if (selectionne != null) {
                tous.stream().filter(o -> o[0].equals(selectionne)).findFirst()
                        .ifPresent(o -> {
                            libelleSelectionne = libelle(o);
                            majInterne = true;
                            recherche.setText(libelleSelectionne);
                            majInterne = false;
                        });
            }
        }

        String valeur() { return selectionne; }

        void selectionner(String id) {
            selectionne = id;
            popup.setVisible(false);
            var trouve = tous.stream().filter(o -> o[0].equals(id)).findFirst();
            majInterne = true;
            if (trouve.isPresent()) {
                libelleSelectionne = libelle(trouve.get());
                recherche.setText(libelleSelectionne);
            } else {
                libelleSelectionne = id;
                recherche.setText(id);
            }
            majInterne = false;
        }

        void effacer() {
            selectionne = null;
            libelleSelectionne = null;
            popup.setVisible(false);
            majInterne = true;
            recherche.setText("");
            majInterne = false;
        }
    }

    /** Ligne highlight : dernière donnée ajoutée/modifiée (id interne en colonne 0 du modèle). */
    static boolean estHighlight(JTable table, int row) {
        Object id = table.getClientProperty("highlightId");
        if (id == null || row < 0 || table.getModel().getColumnCount() == 0) return false;
        int modele = table.convertRowIndexToModel(row);
        Object v = table.getModel().getValueAt(modele, 0);
        return v != null && String.valueOf(v).equals(String.valueOf(id));
    }

    static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    static final DateTimeFormatter FORMAT_DATE_HEURE =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");

    /** Date ISO interne -> dd.mm.yyyy affiché. */
    static String affichageDate(String iso) {
        try { return LocalDate.parse(iso).format(FORMAT_DATE); }
        catch (Exception e) { return iso == null ? "" : iso; }
    }

    static String affichageDateHeure(String iso) {
        try {
            return LocalDateTime.parse(iso.replace(' ', 'T')).format(FORMAT_DATE_HEURE);
        } catch (Exception e) { return iso == null ? "" : iso; }
    }

    /**
     * Saisie de date : l'utilisateur tape juste les chiffres, les points
     * (et l'espace + les deux-points pour l'heure) s'ajoutent automatiquement.
     */
    static void masqueDate(JTextField champ, boolean avecHeure) {
        appliquerMasque(champ, avecHeure ? 14 : 8, chiffres -> {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < chiffres.length(); i++) {
                if (i == 2 || i == 4) sb.append('.');
                if (avecHeure && i == 8) sb.append(' ');
                if (avecHeure && (i == 10 || i == 12)) sb.append(':');
                sb.append(chiffres.charAt(i));
            }
            return sb.toString();
        }, texte -> {
            // Collage ISO aaaa-mm-jj accepte et remis en jj.mm.aaaa.
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("^(\\d{4})[-/.](\\d{1,2})[-/.](\\d{1,2})$")
                    .matcher(texte.trim());
            if (!m.matches()) return null;
            return String.format("%02d%02d%s", Integer.parseInt(m.group(3)),
                    Integer.parseInt(m.group(2)), m.group(1));
        });
    }

    /**
     * Masque numerique commun (dates, salaires, heures) : chiffres seulement,
     * separateurs automatiques pendant la frappe, curseur conserve a sa place
     * (y compris au milieu), effacer un separateur efface le chiffre voisin
     * (Retour arriere : celui d'avant, Suppr : celui d'apres), collage avec
     * ou sans separateurs accepte et reformatte.
     */
    private static void appliquerMasque(JTextField champ, int maxChiffres,
            java.util.function.Function<String, String> formater,
            java.util.function.Function<String, String> normaliserCollage) {
        ((AbstractDocument) champ.getDocument()).setDocumentFilter(new DocumentFilter() {
            private int compterChiffres(String s, int fin) {
                int n = 0;
                for (int i = 0; i < Math.min(fin, s.length()); i++)
                    if (Character.isDigit(s.charAt(i))) n++;
                return n;
            }
            @Override public void insertString(FilterBypass fb, int offset, String texte,
                    AttributeSet attr) throws BadLocationException {
                replace(fb, offset, 0, texte, attr);
            }
            @Override public void replace(FilterBypass fb, int offset, int longueur,
                    String texte, AttributeSet attr) throws BadLocationException {
                String actuel = fb.getDocument().getText(0, fb.getDocument().getLength());
                String insere = texte == null ? "" : texte;
                String retire = actuel.substring(offset, offset + longueur);
                String nouveau = actuel.substring(0, offset) + insere
                        + actuel.substring(offset + longueur);
                int chiffresAvantCurseur = compterChiffres(nouveau,
                        offset + insere.length());
                // Effacement du seul separateur : sans cela le separateur
                // reviendrait aussitot et le curseur resterait bloque.
                if (insere.isEmpty() && longueur > 0
                        && retire.chars().noneMatch(Character::isDigit)
                        && retire.chars().anyMatch(c -> !Character.isDigit(c))) {
                    boolean retourArriere = champ.getCaretPosition() > offset;
                    if (retourArriere) {
                        int i = offset - 1;
                        while (i >= 0 && !Character.isDigit(actuel.charAt(i))) i--;
                        if (i >= 0) {
                            nouveau = actuel.substring(0, i)
                                    + actuel.substring(offset + longueur);
                            chiffresAvantCurseur = compterChiffres(nouveau, i);
                        }
                    } else {
                        int i = offset + longueur;
                        while (i < actuel.length()
                                && !Character.isDigit(actuel.charAt(i))) i++;
                        if (i < actuel.length()) {
                            nouveau = actuel.substring(0, offset)
                                    + actuel.substring(i + 1);
                            chiffresAvantCurseur = compterChiffres(nouveau, offset);
                        }
                    }
                }
                String chiffres = normaliserCollage == null ? null
                        : normaliserCollage.apply(nouveau);
                if (chiffres != null) {
                    chiffresAvantCurseur = chiffres.length();
                } else {
                    chiffres = nouveau.replaceAll("[^0-9]", "");
                }
                if (chiffres.length() > maxChiffres)
                    chiffres = chiffres.substring(0, maxChiffres);
                chiffresAvantCurseur = Math.min(chiffresAvantCurseur, chiffres.length());
                String formate = formater.apply(chiffres);
                fb.replace(0, fb.getDocument().getLength(), formate, attr);
                // Replace le curseur apres le meme nombre de chiffres.
                int pos = 0, vus = 0;
                while (pos < formate.length() && vus < chiffresAvantCurseur) {
                    if (Character.isDigit(formate.charAt(pos))) vus++;
                    pos++;
                }
                final int curseur = pos;
                if (champ.isFocusOwner())
                    javax.swing.SwingUtilities.invokeLater(
                            () -> champ.setCaretPosition(
                                    Math.min(curseur, champ.getText().length())));
            }
            @Override public void remove(FilterBypass fb, int offset, int longueur)
                    throws BadLocationException {
                replace(fb, offset, longueur, "", null);
            }
        });
    }

    // ---------- Panneaux CRUD ----------
    private interface Remplir { void run() throws Exception; }

    private interface ActionForm {
        /** @return id interne de la donnée ajoutée/modifiée (highlight), ou null */
        String run(String idSelectionne, String[] valeurs) throws Exception;
    }

    private JPanel panneau(String carte, String titreCle, String[] colonnes, String[] champs,
                           Remplir remplir, java.util.function.Consumer<JTable> surSelection,
                           ActionForm ajouter, ActionForm modifier, ActionForm supprimer,
                           JTextField[] champsRef, JTable[] tableRef,
                           JPanel barreExtra, String cleConfirmSuppression,
                           Runnable valeursParDefaut) {
        return panneau(carte, titreCle, colonnes, champs, remplir, surSelection, ajouter,
                modifier, supprimer, champsRef, tableRef, barreExtra, cleConfirmSuppression,
                valeursParDefaut, 0, null, null, null, null, null, "add");
    }

    private JPanel panneau(String carte, String titreCle, String[] colonnes, String[] champs,
                           Remplir remplir, java.util.function.Consumer<JTable> surSelection,
                           ActionForm ajouter, ActionForm modifier, ActionForm supprimer,
                           JTextField[] champsRef, JTable[] tableRef,
                           JPanel barreExtra, String cleConfirmSuppression,
                           Runnable valeursParDefaut, int colonnesCachees,
                           RechercheEmploye comboPremierChamp,
                           java.util.function.Supplier<java.util.List<String[]>> optionsCombo,
                           java.util.function.Consumer<String> reinitialiserFiltre, String cleChampSupplementaire,
                           JComponent champSupplementaire, String cleBoutonAjouter) {
        return panneau(carte, titreCle, colonnes, champs, remplir, surSelection, ajouter,
                modifier, supprimer, champsRef, tableRef, barreExtra, cleConfirmSuppression,
                valeursParDefaut, colonnesCachees, comboPremierChamp, optionsCombo,
                reinitialiserFiltre, cleChampSupplementaire, champSupplementaire,
                cleBoutonAjouter, "delete");
    }

    private JPanel panneau(String carte, String titreCle, String[] colonnes, String[] champs,
                           Remplir remplir, java.util.function.Consumer<JTable> surSelection,
                           ActionForm ajouter, ActionForm modifier, ActionForm supprimer,
                           JTextField[] champsRef, JTable[] tableRef,
                           JPanel barreExtra, String cleConfirmSuppression,
                           Runnable valeursParDefaut, int colonnesCachees,
                           RechercheEmploye comboPremierChamp,
                           java.util.function.Supplier<java.util.List<String[]>> optionsCombo,
                           java.util.function.Consumer<String> reinitialiserFiltre, String cleChampSupplementaire,
                           JComponent champSupplementaire, String cleBoutonAjouter,
                           String cleBoutonSupprimer) {
        return panneau(carte, titreCle, colonnes, champs, remplir, surSelection, ajouter,
                modifier, supprimer, champsRef, tableRef, barreExtra, cleConfirmSuppression,
                valeursParDefaut, colonnesCachees, comboPremierChamp, optionsCombo,
                reinitialiserFiltre, cleChampSupplementaire, champSupplementaire,
                cleBoutonAjouter, cleBoutonSupprimer, null);
    }

    private JPanel panneau(String carte, String titreCle, String[] colonnes, String[] champs,
                           Remplir remplir, java.util.function.Consumer<JTable> surSelection,
                           ActionForm ajouter, ActionForm modifier, ActionForm supprimer,
                           JTextField[] champsRef, JTable[] tableRef,
                           JPanel barreExtra, String cleConfirmSuppression,
                           Runnable valeursParDefaut, int colonnesCachees,
                           RechercheEmploye comboPremierChamp,
                           java.util.function.Supplier<java.util.List<String[]>> optionsCombo,
                           java.util.function.Consumer<String> reinitialiserFiltre, String cleChampSupplementaire,
                           JComponent champSupplementaire, String cleBoutonAjouter,
                           String cleBoutonSupprimer,
                           java.util.function.Predicate<String> suppressionAutorisee) {
        String[] idSelectionne = new String[1];
        String[][] valeursSelection = new String[1][];
        JPanel p = new JPanel(new BorderLayout(16, 16));
        p.setBackground(FOND);
        p.setBorder(new EmptyBorder(24, 24, 24, 24));
        JPanel haut = new JPanel(new BorderLayout());
        haut.setOpaque(false);
        haut.add(titrePage(titreCle), BorderLayout.WEST);
        if (barreExtra != null) haut.add(barreExtra, BorderLayout.EAST);
        p.add(haut, BorderLayout.NORTH);

        Carte carteTable = new Carte();
        carteTable.setLayout(new BorderLayout());
        carteTable.setBorder(new EmptyBorder(8, 8, 8, 8));
        JTable table = tableModerne(colonnes);
        tableRef[0] = table;
        for (int i = 0; i < colonnesCachees; i++)
            table.removeColumn(table.getColumnModel().getColumn(0));
        ajusterLargeurs(table);
        // Modifier/Supprimer (Archiver, Absent) : actifs seulement avec une
        // ligne sélectionnée. Sélection perdue (recherche, tri, filtre,
        // Annuler) = id effacé, boutons désactivés, pas d'action périmée.
        JButton[] boutonsSelection = new JButton[2];
        Runnable majBoutonsSelection = () -> {
            if (boutonsSelection[0] != null)
                boutonsSelection[0].setEnabled(idSelectionne[0] != null);
            // Supprimer/Absent peut avoir une condition propre à la ligne
            // sélectionnée (ex. Absent désactivé un jour non ouvré).
            if (boutonsSelection[1] != null)
                boutonsSelection[1].setEnabled(idSelectionne[0] != null
                        && (suppressionAutorisee == null
                            || suppressionAutorisee.test(idSelectionne[0])));
        };
        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            if (table.getSelectedRow() >= 0) {
                Object id = table.getModel().getValueAt(
                        table.convertRowIndexToModel(table.getSelectedRow()), 0);
                idSelectionne[0] = id == null ? null : String.valueOf(id);
                majBoutonsSelection.run();
                // Restauration après filtre : ne pas écraser le formulaire.
                if (!Boolean.TRUE.equals(table.getClientProperty("remplissage"))) {
                    surSelection.accept(table);
                    valeursSelection[0] = valeurs(champsRef, comboPremierChamp);
                }
            } else if (idSelectionne[0] != null) {
                idSelectionne[0] = null;
                // Pendant un remplissage (recherche), le highlight survit :
                // il réapparaît quand la ligne redevient visible.
                if (!Boolean.TRUE.equals(table.getClientProperty("remplissage")))
                    table.putClientProperty("highlightId", null);
                majBoutonsSelection.run();
                table.repaint();
            }
        });
        carteTable.add(scrollModerne(table), BorderLayout.CENTER);
        p.add(carteTable, BorderLayout.CENTER);

        // Panneau latéral de saisie 360 px à droite du tableau.
        Carte carteForm = new Carte();
        carteForm.setLayout(new BorderLayout(0, 16));
        carteForm.setBorder(new EmptyBorder(20, 20, 20, 20));
        carteForm.setPreferredSize(new Dimension(360, 0));
        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        for (int i = 0; i < champs.length; i++) {
            JLabel label = new JLabel(I18n.t(champs[i]));
            label.setFont(new Font("SansSerif", Font.BOLD, 13));
            label.setForeground(GRIS);
            label.setAlignmentX(Component.LEFT_ALIGNMENT);
            form.add(label);
            form.add(Box.createVerticalStrut(4));
            champsRef[i] = champ();
            JComponent champAffiche = (i == 0 && comboPremierChamp != null)
                    ? comboPremierChamp : champsRef[i];
            label.setLabelFor(champAffiche instanceof RechercheEmploye
                    ? ((RechercheEmploye) champAffiche).recherche : champAffiche);
            champAffiche.setAlignmentX(Component.LEFT_ALIGNMENT);
            champAffiche.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
            champAffiche.setPreferredSize(new Dimension(320, 36));
            form.add(champAffiche);
            form.add(Box.createVerticalStrut(12));
        }
        if (champSupplementaire != null) {
            JLabel label = new JLabel(I18n.t(cleChampSupplementaire));
            label.setFont(new Font("SansSerif", Font.BOLD, 13));
            label.setForeground(GRIS);
            label.setAlignmentX(Component.LEFT_ALIGNMENT);
            label.setLabelFor(champSupplementaire);
            form.add(label);
            form.add(Box.createVerticalStrut(4));
            champSupplementaire.setAlignmentX(Component.LEFT_ALIGNMENT);
            champSupplementaire.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
            form.add(champSupplementaire);
            form.add(Box.createVerticalStrut(12));
        }
        JScrollPane formScroll = new JScrollPane(form);
        formScroll.setBorder(BorderFactory.createEmptyBorder());
        formScroll.setOpaque(false);
        formScroll.getViewport().setOpaque(false);
        formScroll.setHorizontalScrollBarPolicy(
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        carteForm.add(formScroll, BorderLayout.CENTER);

        Runnable nettoyer = () -> {
            for (JTextField f : champsRef) f.setText("");
            if (champSupplementaire instanceof JComboBox<?> comboSupp
                    && comboSupp.getItemCount() > 0) comboSupp.setSelectedIndex(0);
            if (comboPremierChamp != null) comboPremierChamp.effacer();
            table.clearSelection();
            table.putClientProperty("highlightId", null);
            table.repaint();
            idSelectionne[0] = null;
            valeursSelection[0] = null;
            if (valeursParDefaut != null) valeursParDefaut.run();
        };
        Remplir rafraichir = () -> {
            if (comboPremierChamp != null && optionsCombo != null) {
                comboPremierChamp.rafraichir(optionsCombo.get());
            }
            remplir.run();
            majCompteurs();
        };
        // Dernière donnée ajoutée/modifiée : highlight + visible sans défilement.
        java.util.function.Consumer<String> montrer = id -> {
            if (id == null) return;
            table.putClientProperty("highlightId", id);
            for (int essai = 0; essai < 2; essai++) {
                for (int r = 0; r < table.getRowCount(); r++) {
                    Object v = table.getModel().getValueAt(
                            table.convertRowIndexToModel(r), 0);
                    if (v != null && String.valueOf(v).equals(id)) {
                        table.setRowSelectionInterval(r, r);
                        table.scrollRectToVisible(table.getCellRect(r, 0, true));
                        table.repaint();
                        return;
                    }
                }
                // Cachée par un filtre/tri : on réinitialise et on réessaie.
                if (essai == 0 && reinitialiserFiltre != null) {
                    reinitialiserFiltre.accept(id);
                    executer(rafraichir);
                    table.putClientProperty("highlightId", id);
                }
            }
            table.repaint();
        };
        rafraichisseurs.put(carte, rafraichir);
        JPanel actions = new JPanel();
        actions.setOpaque(false);
        actions.setLayout(new BoxLayout(actions, BoxLayout.Y_AXIS));
        java.util.function.Consumer<JButton> empiler = b -> {
            b.setAlignmentX(Component.LEFT_ALIGNMENT);
            b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            actions.add(b);
            actions.add(Box.createVerticalStrut(8));
        };
        Runnable actionAjouter = () -> executer(() -> {
            String[] v = valeurs(champsRef, comboPremierChamp);
            // Formulaire inchangé depuis la sélection (double clic Ajouter
            // après un ajout, ligne highlight sélectionnée) : pas de doublon.
            if (idSelectionne[0] != null && valeursSelection[0] != null
                    && java.util.Arrays.equals(v, valeursSelection[0])) {
                JOptionPane.showMessageDialog(this, I18n.t("alreadySaved"));
                return;
            }
            String id = ajouter.run(idSelectionne[0], v);
            // Annulation dans un dialogue (congé Ok, rétro Non) : id null,
            // on ne nettoie pas le formulaire et pas de toast de succès.
            if (id == null) return;
            nettoyer.run();
            rafraichir.run();
            montrer.accept(id);
            montrerToast(I18n.t(cleBoutonAjouter) + " ✓");
        });
        empiler.accept("present".equals(cleBoutonAjouter)
                ? boutonPresent(cleBoutonAjouter, actionAjouter)
                : bouton(cleBoutonAjouter, actionAjouter));
        if (modifier != null) {
            boutonsSelection[0] = boutonSecondaire("edit", () -> executer(() -> {
                String id = modifier.run(idSelectionne[0], valeurs(champsRef, comboPremierChamp));
                // Annulation dans un dialogue : rien n'a changé, on garde
                // le formulaire et on n'affiche pas de succès.
                if (id == null) return;
                nettoyer.run();
                rafraichir.run();
                montrer.accept(id);
                montrerToast(I18n.t("edit") + " ✓");
            }));
            empiler.accept(boutonsSelection[0]);
        }
        Runnable actionSupprimer = () -> {
            String[] v = valeurs(champsRef, comboPremierChamp);
            String id = idSelectionne[0] != null ? idSelectionne[0]
                        : (champs.length == colonnes.length ? v[0] : null);
            if (id == null || id.isBlank()) {
                JOptionPane.showMessageDialog(this, I18n.t("selectFirst"));
                return;
            }
            if (cleConfirmSuppression == null
                    || JOptionPane.showConfirmDialog(this, I18n.t(cleConfirmSuppression), "",
                    JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                executer(() -> {
                    String resultat = supprimer.run(idSelectionne[0], v);
                    // Annulation dans le handler : sélection et formulaire préservés.
                    if ("cancel".equals(resultat)) return;
                    nettoyer.run();
                    rafraichir.run();
                    if (resultat != null && resultat.startsWith("toast:"))
                        montrerToast(I18n.t(resultat.substring(6)));
                });
            }
        };
        boutonsSelection[1] = "absent".equals(cleBoutonSupprimer)
                ? boutonAbsent(cleBoutonSupprimer, actionSupprimer)
                : boutonDanger(cleBoutonSupprimer, actionSupprimer);
        empiler.accept(boutonsSelection[1]);
        empiler.accept(boutonSecondaire("clear", nettoyer));
        majBoutonsSelection.run();
        carteForm.add(actions, BorderLayout.SOUTH);
        p.add(carteForm, BorderLayout.EAST);
        if (valeursParDefaut != null) {
            valeursParDefautToutes.add(valeursParDefaut);
            valeursParDefaut.run();
        }
        executer(remplir);
        return p;
    }

    private String[] valeurs(JTextField[] champs) {
        return valeurs(champs, null);
    }

    private String[] valeurs(JTextField[] champs, RechercheEmploye comboPremierChamp) {
        String[] v = new String[champs.length];
        for (int i = 0; i < champs.length; i++) v[i] = champs[i].getText().trim();
        if (comboPremierChamp != null) {
            String id = comboPremierChamp.valeur();
            v[0] = id == null ? "" : id;
        }
        return v;
    }

    @SuppressWarnings("unchecked")
    static String comboValeur(JComboBox<String> combo) {
        int i = combo.getSelectedIndex();
        java.util.List<String> ids =
                (java.util.List<String>) combo.getClientProperty("ids");
        return i >= 0 && ids != null && i < ids.size() ? ids.get(i) : null;
    }

    @SuppressWarnings("unchecked")
    static void comboSelectionner(JComboBox<String> combo, String id) {
        java.util.List<String> ids =
                (java.util.List<String>) combo.getClientProperty("ids");
        if (id != null && ids != null && ids.contains(id))
            combo.setSelectedIndex(ids.indexOf(id));
    }

    private void remplirTable(JTable table, List<Object[]> lignes) {
        DefaultTableModel m = (DefaultTableModel) table.getModel();
        // Sélection préservée si la ligne reste visible après un filtre
        // de recherche ; si elle disparaît, la sélection tombe et les
        // boutons Modifier/Archiver/Absent se désactivent (listener).
        Object idSelectionne = null;
        int sel = table.getSelectedRow();
        if (sel >= 0 && m.getColumnCount() > 0)
            idSelectionne = m.getValueAt(table.convertRowIndexToModel(sel), 0);
        table.putClientProperty("remplissage", Boolean.TRUE);
        try {
        m.setRowCount(0);
        lignes.forEach(m::addRow);
        if (idSelectionne != null) {
            for (int r = 0; r < m.getRowCount(); r++) {
                Object v = m.getValueAt(r, 0);
                if (v != null && String.valueOf(v).equals(String.valueOf(idSelectionne))) {
                    int vue = table.convertRowIndexToView(r);
                    if (vue >= 0) table.setRowSelectionInterval(vue, vue);
                    break;
                }
            }
        }
        } finally {
            table.putClientProperty("remplissage", Boolean.FALSE);
        }
        ajusterLargeurs(table);
    }

    private void executer(Remplir r) {
        try {
            r.run();
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, I18n.t("error"));
        }
    }

    private void erreur(String cle) {
        throw new IllegalArgumentException(I18n.t(cle));
    }

    private void verifier(String[] v) {
        for (String s : v) {
            if (s.isEmpty()) erreur("fillAll");
            if (s.length() > 32) erreur("tooLong");
        }
    }

    /** Saisie salaire : chiffres seulement, espace automatique tous les 3 chiffres. */
    private void masqueSalaire(JTextField champ) {
        appliquerMasque(champ, 12, chiffres -> {
            String c = chiffres.replaceFirst("^0+(?=\\d)", "");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < c.length(); i++) {
                if (i > 0 && (c.length() - i) % 3 == 0) sb.append(' ');
                sb.append(c.charAt(i));
            }
            return sb.toString();
        }, texte -> {
            // Collage avec decimales nulles (800000.00 / 800 000,00) accepte.
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("^([0-9][0-9 .'_]*)[.,]0{1,2}$")
                    .matcher(texte.trim());
            return m.matches() ? m.group(1).replaceAll("[^0-9]", "") : null;
        });
    }

    /** Saisie heure hh:mm : chiffres seulement, deux-points automatique. */
    private void masqueHeure(JTextField champ) {
        appliquerMasque(champ, 4, chiffres -> chiffres.length() <= 2 ? chiffres
                : chiffres.substring(0, 2) + ":" + chiffres.substring(2), null);
    }

    private String heureValide(String texte) {
        try {
            java.time.LocalTime h = java.time.LocalTime.parse(texte.trim(),
                    java.time.format.DateTimeFormatter.ofPattern("HH:mm")
                            .withResolverStyle(ResolverStyle.STRICT));
            return h.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
        } catch (Exception e) {
            erreur("invalidDateTime");
            return null;
        }
    }

    private LocalDate dateValide(String s) {
        // Format affiché/saisi : dd.mm.yyyy (points automatiques).
        try {
            LocalDate d = LocalDate.parse(s.trim(), DateTimeFormatter.ofPattern("dd.MM.uuuu")
                    .withResolverStyle(ResolverStyle.STRICT));
            if (d.getYear() < 2000 || d.getYear() > 2100) erreur("invalidDate");
            return d;
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            erreur("invalidDate");
            return null;
        }
    }

    private String dateHeureValide(String s) {
        for (String motif : new String[]{"dd.MM.uuuu HH:mm:ss", "dd.MM.uuuu HH:mm"}) {
            try {
                return LocalDateTime.parse(s.trim(),
                        DateTimeFormatter.ofPattern(motif)
                                .withResolverStyle(ResolverStyle.STRICT))
                        .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            } catch (Exception ignored) {
            }
        }
        erreur("invalidDateTime");
        return null;
    }

    private String presentValide(String s) {
        return switch (s.toLowerCase()) {
            case "oui", "yes", "ja" -> "oui";
            case "non", "no", "nein" -> "non";
            default -> { erreur("presentValue"); yield null; }
        };
    }

    private int nombre(String s) {
        try { return Integer.parseInt(s); }
        catch (NumberFormatException e) { throw new IllegalArgumentException(I18n.t("invalidNumber")); }
    }

    /** Montant lisible : un espace tous les trois chiffres, ex. 1 000 000. */
    static String formaterMontant(long montant) {
        String signe = montant < 0 ? "- " : "";
        String chiffres = String.valueOf(Math.abs(montant));
        StringBuilder sb = new StringBuilder(signe);
        for (int i = 0; i < chiffres.length(); i++) {
            if (i > 0 && (chiffres.length() - i) % 3 == 0) sb.append(' ');
            sb.append(chiffres.charAt(i));
        }
        return sb.toString();
    }

    /** Salaire saisi, avec ou sans espaces : "1 000 000" comme "1000000". */
    private int salaireSaisi(String s) {
        String chiffres = s.replaceAll("[^0-9-]", "");
        long valeur;
        try { valeur = Long.parseLong(chiffres); }
        catch (NumberFormatException e) {
            throw new IllegalArgumentException(I18n.t("invalidNumber"));
        }
        if (valeur > 999_999_999L) erreur("salaryTooHigh");
        return (int) valeur;
    }

    private void selectionVersChamps(JTable t, JTextField[] champs) {
        int r = t.convertRowIndexToModel(t.getSelectedRow());
        for (int i = 0; i < champs.length && i < t.getModel().getColumnCount(); i++) {
            Object v = t.getModel().getValueAt(r, i);
            champs[i].setText(v == null ? "" : String.valueOf(v));
        }
    }

    private Dao.Employe employeValide(String numero, String[] v) {
        // v = prénom, nom, poste, salaire, embauche, sortie (sortie optionnelle)
        for (int i = 0; i < 5; i++) {
            if (v[i].isEmpty()) erreur("fillAll");
            if (v[i].length() > 32) erreur("tooLong");
        }
        int salaire = salaireSaisi(v[3]);
        if (salaire < 0) erreur("salaryPositive");
        LocalDate embauche = dateValide(v[4]);
        LocalDate sortie = v[5].isEmpty() ? null : dateValide(v[5]);
        if (sortie != null && sortie.isBefore(embauche)) erreur("exitBeforeHire");
        return new Dao.Employe(numero, v[1], v[0], v[2], salaire,
                embauche.toString(), sortie == null ? null : sortie.toString());
    }

    private JPanel panneauEmployes() {
        JTextField[] champs = new JTextField[6];
        JTable[] table = new JTable[1];
        javax.swing.JCheckBox voirArchives = new javax.swing.JCheckBox(I18n.t("archived"));
        JPanel recherche = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        recherche.setOpaque(false);
        // Tri par salaire : 0 = aucun, 1 = croissant, -1 = décroissant (clic sur l'en-tête).
        int[] triSalaire = {0};
        BarreRecherche[] barreEmployes = new BarreRecherche[1];
        Runnable chercher = () -> executer(() -> {
                    java.util.stream.Stream<Dao.Employe> flux =
                            dao.chercherEmployes(barreEmployes[0].texte()).stream();
                    if (triSalaire[0] != 0) {
                        java.util.Comparator<Dao.Employe> parSalaire =
                                java.util.Comparator.comparingInt(Dao.Employe::salaire)
                                        .thenComparing(Dao.Employe::num);
                        flux = flux.sorted(triSalaire[0] > 0 ? parSalaire : parSalaire.reversed());
                    }
                    remplirTable(table[0], flux
                            .filter(e -> voirArchives.isSelected() ? e.archive() : !e.archive())
                            .map(e -> new Object[]{e.num(), e.prenom(), e.nom(), e.poste(),
                                    formaterMontant(e.salaire()),
                                    e.embauche() == null ? "" : affichageDate(e.embauche()),
                                    e.sortie() == null ? "" : affichageDate(e.sortie())})
                            .toList());
                });
        // Recherche instantanée : le tableau change à chaque frappe, sans bouton.
        BarreRecherche barre = new BarreRecherche(150, chercher);
        barreEmployes[0] = barre;
        recherche.add(barre);
        voirArchives.setOpaque(false);
        voirArchives.setForeground(GRIS);
        barre.champRecherche.getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(javax.swing.KeyStroke.getKeyStroke("ctrl F"), "chercher");
        barre.champRecherche.getActionMap().put("chercher", new javax.swing.AbstractAction() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                montrer("employes");
                barre.champRecherche.requestFocusInWindow();
                barre.champRecherche.selectAll();
            }
        });
        voirArchives.setFont(new Font("SansSerif", Font.BOLD, 13));
        voirArchives.setForeground(GRIS);
        voirArchives.addActionListener(e -> chercher.run());
        recherche.add(voirArchives);
        JPanel p = panneau("employes", "employees",
                new String[]{I18n.t("empNo"), I18n.t("firstName"), I18n.t("lastName"),
                        I18n.t("position"), I18n.t("salary"), I18n.t("hireDate"),
                        I18n.t("exitDate")},
                new String[]{"firstName", "lastName", "position", "salary", "hireDate",
                        "exitDate"},
                chercher::run,
                t -> {
                    int r = t.getSelectedRow();
                    for (int i = 0; i < champs.length; i++) {
                        Object v = t.getValueAt(r, i + 1);
                        champs[i].setText(v == null ? "" : String.valueOf(v));
                    }
                },
                (id, v) -> {
                    // Valider d'abord : un ajout refusé ne brûle pas de numéro.
                    // Numéro généré automatiquement, jamais réutilisé.
                    Dao.Employe valide = employeValide("", v);
                    Dao.Employe e = new Dao.Employe(dao.genererNumeroEmploye(),
                            valide.nom(), valide.prenom(), valide.poste(),
                            valide.salaire(), valide.embauche(), valide.sortie());
                    if (!dao.ajouterEmploye(e)) erreur("duplicate");
                    return e.num();
                },
                (id, v) -> {
                    if (id == null) erreur("selectFirst");
                    Dao.Employe e = employeValide(id, v);
                    if (dao.employe(id) == null) erreur("recordNotFound");
                    int horsContrat = dao.compterHorsContrat(e);
                    if (horsContrat > 0 && JOptionPane.showConfirmDialog(this,
                            String.format(I18n.t("confirmContractClean"), horsContrat), "",
                            JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION)
                        return null;
                    if (!dao.modifierEmploye(id, e)) erreur("recordNotFound");
                    return id;
                },
                (id, v) -> {
                    if (id == null) erreur("selectFirst");
                    Dao.Employe emp = dao.employe(id);
                    if (emp == null) erreur("recordNotFound");
                    if (emp.archive()) {
                        if (JOptionPane.showConfirmDialog(this,
                                I18n.t("confirmUnarchive"), "",
                                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION)
                            return "cancel";
                        if (!dao.desarchiverEmploye(id)) erreur("recordNotFound");
                        return "toast:unarchivedDone";
                    }
                    // Suppression réelle seulement sans historique ; sinon archiver.
                    if (dao.suppressionReellePossible(id)) {
                        Object[] options = {I18n.t("deleteRealOption"),
                                I18n.t("archive"), I18n.t("clear")};
                        int choix = JOptionPane.showOptionDialog(this,
                                I18n.t("confirmArchive"), "",
                                JOptionPane.DEFAULT_OPTION,
                                JOptionPane.INFORMATION_MESSAGE, null,
                                options, options[1]);
                        if (choix == 0) {
                            if (!dao.supprimerEmployeReel(id)) erreur("recordNotFound");
                            return "toast:deletedDone";
                        }
                        if (choix != 1) return "cancel";
                    } else if (JOptionPane.showConfirmDialog(this,
                            I18n.t("confirmArchive"), "",
                            JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
                        return "cancel";
                    }
                    // Meme masque date que partout : points automatiques.
                    JTextField champSortie = champ();
                    masqueDate(champSortie, false);
                    champSortie.setText(LocalDate.now().format(FORMAT_DATE));
                    javax.swing.SwingUtilities.invokeLater(() -> {
                        champSortie.requestFocusInWindow();
                        champSortie.selectAll();
                    });
                    if (JOptionPane.showConfirmDialog(this,
                            new Object[]{I18n.t("askExitDate"), champSortie}, "",
                            JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION)
                        return "cancel";
                    String saisie = champSortie.getText();
                    LocalDate sortie = dateValide(saisie.trim());
                    if (emp.embauche() != null && sortie.isBefore(
                            LocalDate.parse(emp.embauche())))
                        erreur("exitBeforeHire");
                    if (dao.congesPostSortie(id, sortie.toString()) > 0
                            && JOptionPane.showConfirmDialog(this,
                                    I18n.t("cancelFutureLeaves"), "",
                                    JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION)
                        return "cancel";
                    Dao.ResultatArchivage res =
                            dao.archiverEmployeDetaille(id, sortie.toString());
                    if (!res.ok()) erreur("recordNotFound");
                    if (!sortie.isBefore(LocalDate.now()))
                        JOptionPane.showMessageDialog(this, I18n.t("archiveFuture"));
                    if (res.unknownRetires() > 0 || res.congesAnnules() > 0
                            || res.joursExces() > 0)
                        JOptionPane.showMessageDialog(this, String.format(
                                I18n.t("archiveRecap"), res.unknownRetires(),
                                res.congesAnnules(), res.quota(), res.joursExces()));
                    return "toast:archivedDone";
                },
                champs, table, recherche, null,
                () -> champs[4].setText(LocalDate.now().format(FORMAT_DATE)),
                0, null, null,
                id -> {
                    // Donnée cachée par la recherche ou la case Archivés :
                    // tout réafficher du bon côté, tri annulé.
                    try {
                        Dao.Employe cible = dao.employe(id);
                        if (cible != null) voirArchives.setSelected(cible.archive());
                    } catch (Exception ignored) { }
                    triSalaire[0] = 0;
                    table[0].getColumnModel().getColumn(4).setHeaderValue(I18n.t("salary"));
                    table[0].getTableHeader().repaint();
                    barreEmployes[0].effacer();
                }, null, null, "add", "archive");
        barreEmployes[0].lierTable(table[0]);
        // Salaire aligné à droite dans le tableau.
        DefaultTableCellRenderer droite = new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v,
                    boolean sel, boolean focus, int row, int col) {
                Component c = super.getTableCellRendererComponent(t, v, sel, focus, row, col);
                if (estHighlight(t, row)) {
                    c.setBackground(OR);
                    c.setForeground(SUR_OR);
                    c.setFont(c.getFont().deriveFont(Font.BOLD));
                } else if (!sel) {
                    c.setBackground(row % 2 == 0 ? CARTE : LIGNE_ALT);
                    c.setForeground(TEXTE);
                } else {
                    c.setForeground(TEXTE);
                }
                setBorder(new EmptyBorder(0, 12, 0, 12));
                setHorizontalAlignment(SwingConstants.RIGHT);
                return c;
            }
        };
        table[0].getColumnModel().getColumn(4).setCellRenderer(droite);
        // Clic sur l'en-tête Salaire : croissant, décroissant, puis tri annulé.
        table[0].getTableHeader().setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        table[0].getTableHeader().addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int col = table[0].columnAtPoint(e.getPoint());
                if (col != 4) return;
                triSalaire[0] = triSalaire[0] == 1 ? -1 : triSalaire[0] == -1 ? 0 : 1;
                table[0].getColumnModel().getColumn(4).setHeaderValue(I18n.t("salary")
                        + (triSalaire[0] > 0 ? " \u2191" : triSalaire[0] < 0 ? " \u2193" : ""));
                table[0].getTableHeader().repaint();
                chercher.run();
            }
        });
        masqueSalaire(champs[3]);
        masqueDate(champs[4], false);
        masqueDate(champs[5], false);
        return p;
    }

    private String typeCongeSelectionne;
    // Affichage seulement : le motif interne reste « unknown » en base.
    private String motifAffiche(String motif) {
        return dao.motifInconnu(motif) ? I18n.t("typeUnknown") : motif;
    }

    private Dao.Conge congeValide(String numero, String[] v) {
        // v = employé (id interne), motif, date de début, date de fin.
        // Le libellé affiché redevient le motif interne « unknown ».
        if (v[1] != null && (v[1].trim().equalsIgnoreCase("Absence sans motif")
                || v[1].trim().equalsIgnoreCase("Unjustified absence")
                || v[1].trim().equalsIgnoreCase("Unentschuldigte Abwesenheit")))
            v[1] = "unknown";
        // Nombre de jours calculé : différence début -> fin (10.04 au 15.04 = 5).
        verifier(v);
        try {
            // Motif unknown réservé au système ; on peut seulement modifier
            // un unknown déjà existant (ex. le justifier après coup).
            if (dao.motifInconnu(v[1]) && !dao.congeExiste(numero))
                erreur("unknownReserved");
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            erreur("error");
        }
        LocalDate debut = dateValide(v[2]);
        LocalDate fin = dateValide(v[3]);
        if (fin.isBefore(debut)) erreur("returnBefore");
        long jours = ChronoUnit.DAYS.between(debut, fin);
        if (jours < 1 || jours > 1826) erreur("daysRange");
        String type = typeCongeSelectionne == null ? "ANNUEL" : typeCongeSelectionne;
        boolean existantUnknown = false;
        try {
            existantUnknown = dao.conges().stream()
                    .anyMatch(c -> c.num().equals(numero) && dao.estUnknown(c));
        } catch (Exception ignored) { }
        if (existantUnknown && dao.motifInconnu(v[1]) && !"UNKNOWN".equals(type)) {
            // Justifier en changeant seulement le type : le motif suit.
            v[1] = libelleType(type);
        } else if (existantUnknown && "UNKNOWN".equals(type) && !dao.motifInconnu(v[1])) {
            // Justifier en changeant seulement le motif : le type suit.
            String m = Dao.normaliser(v[1]);
            type = (m.contains("malad") || m.contains("sick") || m.contains("krank")
                    || m.contains("grippe")) ? "MALADIE"
                    : m.contains("matern") ? "MATERNITE"
                    : (m.contains("sans solde") || m.contains("unpaid")
                            || m.contains("unbezahlt")) ? "SANS_SOLDE" : "ANNUEL";
        }
        // Type Absence sans motif reserve au systeme : pas de creation
        // manuelle, et pas de motif reel avec type unknown (paie faussee).
        if ("UNKNOWN".equals(type) && !dao.motifInconnu(v[1]))
            erreur("unknownReserved");
        if (dao.motifInconnu(v[1])) type = "UNKNOWN";
        try {
            Dao.Employe empConge = dao.employe(v[0]);
            if (empConge == null) erreur("notFound");
            if (empConge.embauche() != null
                    && debut.isBefore(LocalDate.parse(empConge.embauche())))
                erreur("notUnderContract");
            if (empConge.sortie() != null
                    && fin.minusDays(1).isAfter(LocalDate.parse(empConge.sortie())))
                erreur("notUnderContract");
            // Quota en jours ouvrés : vendredi -> lundi retour = 1 jour.
            if (dao.joursOuvres(debut, fin) == 0) erreur("noWorkingDay");
            if (dao.congeChevauche(v[0], debut.toString(), (int) jours, numero)
                    && !dao.chevauchementRemplacable(v[0], debut.toString(),
                            (int) jours, numero, type))
                erreur("leaveOverlap");
            if ("ANNUEL".equals(type)) {
                int[] depassement = dao.depassementLimiteConges(v[0], debut.toString(),
                        (int) jours, numero);
                // Quota rétréci après coup (sortie, férié supprimé) : corriger
                // un congé existant sans l'allonger reste possible.
                if (depassement != null) {
                    Dao.Conge ancien = dao.conges().stream()
                            .filter(c -> c.num().equals(numero)).findFirst().orElse(null);
                    if (ancien != null && "ANNUEL".equalsIgnoreCase(ancien.type())
                            && ancien.emp().equals(v[0])
                            && dao.joursOuvres(debut, fin) <= dao.joursDecomptes(ancien))
                        depassement = null;
                }
                if (depassement != null)
                    throw new IllegalArgumentException(String.format(
                            I18n.t("leaveLimit"), depassement[0], depassement[1]));
            }
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            erreur("error");
        }
        return new Dao.Conge(numero, v[0], "", v[1], (int) jours,
                debut.toString(), fin.toString(), type);
    }

    /** Conge pose sur un jour deja pointe present : prevenir, le present
     *  deviendra absent. @return false si l'utilisateur annule. */
    private boolean confirmerCongeSurPresent(Dao.Conge c) throws Exception {
        LocalDate debut = LocalDate.parse(c.demande());
        boolean present = dao.pointages().stream().anyMatch(pt ->
                pt.emp().equals(c.emp()) && pt.valeur().equalsIgnoreCase("oui")
                && !LocalDate.parse(pt.date().substring(0, 10)).isBefore(debut)
                && LocalDate.parse(pt.date().substring(0, 10))
                        .isBefore(debut.plusDays(c.jours())));
        return !present || JOptionPane.showConfirmDialog(this,
                I18n.t("leaveOverPresent"), "",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    private JPanel panneauConges() {
        JTextField[] champs = new JTextField[4];
        JTable[] table = new JTable[1];
        RechercheEmploye comboEmploye = new RechercheEmploye();
        int[] triJours = {0};
        JComboBox<String> comboType = new JComboBox<>(new String[]{
                I18n.t("typeAnnual"), I18n.t("typeSick"), I18n.t("typeMaternity"),
                I18n.t("typeUnpaid"), I18n.t("typeUnknown")});
        styleCombo(comboType);
        String[] types = {"ANNUEL", "MALADIE", "MATERNITE", "SANS_SOLDE", "UNKNOWN"};
        comboType.addActionListener(e ->
                typeCongeSelectionne = types[comboType.getSelectedIndex()]);
        typeCongeSelectionne = "ANNUEL";
        BarreRecherche barreConges = new BarreRecherche(210,
                () -> executer(rafraichisseurs.get("conges")));
        JPanel p = panneau("conges", "leaves",
                // Colonne 0 cachée : numéro de congé, référence interne.
                // Le numéro d'employé est affiché pour distinguer les homonymes.
                new String[]{"", I18n.t("employee"), I18n.t("empNo"), I18n.t("reason"),
                        I18n.t("leaveType"), I18n.t("days"), I18n.t("requestDate"),
                        I18n.t("returnDate")},
                new String[]{"employee", "reason", "requestDate", "returnDate"},
                () -> {
                    java.util.List<Dao.Conge> liste = new java.util.ArrayList<>(dao.conges());
                    // Congé unknown du jour même : caché, l'employé peut se repointer.
                    liste.removeIf(c -> dao.estUnknown(c)
                            && c.demande().equals(LocalDate.now().toString()));
                    if (triJours[0] != 0) {
                        java.util.Map<String,Integer> ouvres = new java.util.HashMap<>();
                        for (Dao.Conge c : liste) ouvres.put(c.num(),
                                dao.joursDecomptes(c));
                        java.util.Comparator<Dao.Conge> cmp = java.util.Comparator
                                .comparingInt((Dao.Conge c) -> ouvres.getOrDefault(c.num(), 0))
                                .thenComparing(Dao.Conge::num);
                        liste.sort(triJours[0] > 0 ? cmp : cmp.reversed());
                    }
                    java.util.List<Object[]> lignes = new ArrayList<>();
                    for (Dao.Conge c : liste) {
                        int joursOuvres = dao.joursDecomptes(c);
                        if (!correspondRecherche(barreConges.texte(), c.empNom(),
                                c.emp(), motifAffiche(c.motif()), c.motif(),
                                libelleType(c.type()), joursOuvres,
                                affichageDate(c.demande()),
                                affichageDate(c.retour()))) continue;
                        lignes.add(new Object[]{c.num(), c.empNom(), c.emp(), motifAffiche(c.motif()),
                                libelleType(c.type()), joursOuvres,
                                affichageDate(c.demande()), affichageDate(c.retour())});
                    }
                    remplirTable(table[0], lignes);
                },
                t -> {
                    int r = t.convertRowIndexToModel(t.getSelectedRow());
                    comboEmploye.selectionner(
                            String.valueOf(t.getModel().getValueAt(r, 2)));
                    champs[1].setText(String.valueOf(t.getModel().getValueAt(r, 3)));
                    String lib = String.valueOf(t.getModel().getValueAt(r, 4));
                    for (int i = 0; i < types.length; i++)
                        if (libelleType(types[i]).equals(lib)) comboType.setSelectedIndex(i);
                    champs[2].setText(String.valueOf(t.getModel().getValueAt(r, 6)));
                    champs[3].setText(String.valueOf(t.getModel().getValueAt(r, 7)));
                },
                (id, v) -> {
                    // Valider d'abord : un ajout refuse ne brule pas de numero.
                    Dao.Conge valide = congeValide("", v);
                    if (dao.chevauchementRemplacable(valide.emp(), valide.demande(),
                            valide.jours(), "", valide.type())
                            && JOptionPane.showConfirmDialog(this,
                                    I18n.t("confirmSickOverLeave"), "",
                                    JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION)
                        return null;
                    if (!confirmerCongeSurPresent(valide)) return null;
                    Dao.Conge c = new Dao.Conge(dao.genererNumeroConge(),
                            valide.emp(), "", valide.motif(), valide.jours(),
                            valide.demande(), valide.retour(), valide.type());
                    if (!dao.ajouterConge(c)) erreur("duplicate");
                    return c.num();
                },
                (id, v) -> {
                    if (id == null) erreur("selectFirst");
                    Dao.Conge c = congeValide(id, v);
                    if (!dao.congeExiste(id)) erreur("recordNotFound");
                    if (dao.chevauchementRemplacable(c.emp(), c.demande(),
                            c.jours(), id, c.type())
                            && JOptionPane.showConfirmDialog(this,
                                    I18n.t("confirmSickOverLeave"), "",
                                    JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION)
                        return null;
                    if (!confirmerCongeSurPresent(c)) return null;
                    if (!dao.modifierConge(id, c)) erreur("recordNotFound");
                    return id;
                },
                (id, v) -> {
                    if (id == null) erreur("selectFirst");
                    if (!dao.supprimerConge(id)) erreur("recordNotFound");
                    return null;
                },
                champs, table, barreConges, "confirmDelete",
                () -> champs[2].setText(LocalDate.now().format(FORMAT_DATE)),
                1, comboEmploye,
                () -> {
                    try {
                        return dao.employes().stream()
                                .map(e -> new String[]{e.num(), e.prenom(), e.nom()})
                                .toList();
                    } catch (Exception ex) {
                        return java.util.List.of();
                    }
                },
                id -> {
                    triJours[0] = 0;
                    table[0].getColumnModel().getColumn(4)
                            .setHeaderValue(I18n.t("days"));
                    table[0].getTableHeader().repaint();
                    barreConges.effacer();
                }, "leaveType", comboType, "add");
        barreConges.lierTable(table[0]);
        // Tri par nombre de jours : clic croissant, clic décroissant, clic annulé.
        table[0].getTableHeader().addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                int col = table[0].columnAtPoint(e.getPoint());
                if (col != 4) return;
                triJours[0] = triJours[0] == 1 ? -1 : triJours[0] == -1 ? 0 : 1;
                table[0].getColumnModel().getColumn(4).setHeaderValue(
                        I18n.t("days") + (triJours[0] == 1 ? " \u2191"
                                : triJours[0] == -1 ? " \u2193" : ""));
                table[0].getTableHeader().repaint();
                executer(rafraichisseurs.get("conges"));
            }
        });
        masqueDate(champs[2], false);
        masqueDate(champs[3], false);
        // Badge coloré du type de congé (libellé toujours lisible).
        table[0].getColumnModel().getColumn(3).setCellRenderer(
                new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v,
                    boolean sel, boolean focus, int row, int col) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(
                        t, v, sel, focus, row, col);
                String txt = v == null ? "" : String.valueOf(v);
                Color fond; Color texte;
                if (txt.equals(libelleType("MALADIE"))) { fond = new Color(0x4A1F38); texte = new Color(0xF3B8D4); }
                else if (txt.equals(libelleType("MATERNITE"))) { fond = new Color(0x322A52); texte = new Color(0xCFC4F5); }
                else if (txt.equals(libelleType("SANS_SOLDE"))) { fond = new Color(0x4D380F); texte = new Color(0xF2C879); }
                else if (txt.equals(libelleType("UNKNOWN"))) { fond = new Color(0x52221F); texte = new Color(0xF3B3AC); }
                else { fond = new Color(0x1D3A52); texte = new Color(0xA9CFF2); }
                if (estHighlight(t, row)) { fond = OR; texte = SUR_OR; }
                else if (sel) { fond = VERT_CLAIR; texte = TEXTE; }
                l.setBackground(fond);
                l.setForeground(texte);
                l.setFont(l.getFont().deriveFont(Font.BOLD, 12f));
                l.setHorizontalAlignment(SwingConstants.CENTER);
                l.setBorder(new EmptyBorder(6, 8, 6, 8));
                l.setToolTipText(txt);
                return l;
            }
        });
        return p;
    }

    private String libelleType(String type) {
        return switch (type == null ? "ANNUEL" : type.toUpperCase()) {
            case "MALADIE" -> I18n.t("typeSick");
            case "MATERNITE" -> I18n.t("typeMaternity");
            case "SANS_SOLDE" -> I18n.t("typeUnpaid");
            case "UNKNOWN" -> I18n.t("typeUnknown");
            default -> I18n.t("typeAnnual");
        };
    }

    private JPanel panneauFeries() {
        JTextField[] champs = new JTextField[2];
        JTable[] table = new JTable[1];
        BarreRecherche barreFeries = new BarreRecherche(210,
                () -> executer(rafraichisseurs.get("feries")));
        JPanel p = panneau("feries", "holidays",
                new String[]{"", I18n.t("date"), I18n.t("holidayLabel")},
                new String[]{"date", "holidayLabel"},
                () -> remplirTable(table[0], dao.holidays().stream()
                        .filter(h -> correspondRecherche(barreFeries.texte(),
                                h.libelle(), affichageDate(h.date())))
                        .map(h -> new Object[]{h.date(), affichageDate(h.date()),
                                h.libelle()}).toList()),
                t -> {
                    int r = t.convertRowIndexToModel(t.getSelectedRow());
                    champs[0].setText(String.valueOf(t.getModel().getValueAt(r, 1)));
                    champs[1].setText(String.valueOf(t.getModel().getValueAt(r, 2)));
                },
                (id, v) -> {
                    if (v[0].isEmpty() || v[1].isEmpty()) erreur("fillAll");
                    if (v[1].length() > 64) erreur("tooLong");
                    LocalDate d = dateValide(v[0]);
                    if (d.isBefore(LocalDate.now())
                            && JOptionPane.showConfirmDialog(this,
                                    String.format(I18n.t("confirmHolidayPastAdd"),
                                            dao.impactAjoutFerie(d)), "",
                                    JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION)
                        return null;
                    if (!dao.ajouterHoliday(d.toString(), v[1])) erreur("duplicate");
                    return d.toString();
                },
                null,
                (id, v) -> {
                    if (id == null) erreur("selectFirst");
                    String message = LocalDate.parse(id).isBefore(LocalDate.now())
                            ? String.format(I18n.t("confirmHolidayPastDelete"),
                                    dao.impactSuppressionFerie(LocalDate.parse(id)))
                            : I18n.t("confirmDelete");
                    if (JOptionPane.showConfirmDialog(this, message, "",
                            JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION)
                        return "cancel";
                    if (!dao.supprimerHoliday(id)) erreur("recordNotFound");
                    return "toast:deletedDone";
                },
                champs, table, barreFeries, null, null, 1, null, null,
                id -> barreFeries.effacer(), null, null, "add");
        barreFeries.lierTable(table[0]);
        masqueDate(champs[0], false);
        return p;
    }

    private JPanel panneauPointages() {
        JTextField[] champs = new JTextField[2];
        JTable[] table = new JTable[1];
        RechercheEmploye comboEmploye = new RechercheEmploye();
        BarreRecherche barrePointages = new BarreRecherche(210,
                () -> executer(rafraichisseurs.get("pointages")));
        // Pas d'heure dans cette version, pas de colonne présence :
        // on appuie sur Présent pour ajouter. Les jours de congé ont
        // automatiquement un pointage absent (voir Dao).
        JPanel p = panneau("pointages", "attendance",
                new String[]{"", "", I18n.t("employee"), I18n.t("date")},
                new String[]{"employee", "date"},
                () -> remplirTable(table[0], dao.pointages().stream()
                        // Seuls les présents, aujourd'hui et jours passés, sont
                        // affichés. Les absents restent en base et dans l'écran
                        // des absences, jamais dans ce tableau.
                        .filter(pt -> pt.valeur().equalsIgnoreCase("oui")
                                && !LocalDate.parse(pt.date().substring(0, 10))
                                        .isAfter(LocalDate.now())
                                && correspondRecherche(barrePointages.texte(),
                                        pt.empNom(), pt.emp(),
                                        affichageDate(pt.date().substring(0, 10)),
                                        I18n.t("present")))
                        .map(pt -> new Object[]{pt.num(), pt.emp(), pt.empNom(),
                                affichageDate(pt.date().substring(0, 10))})
                        .toList()),
                t -> {
                    int r = t.convertRowIndexToModel(t.getSelectedRow());
                    comboEmploye.selectionner(
                            String.valueOf(t.getModel().getValueAt(r, 1)));
                    champs[1].setText(String.valueOf(t.getModel().getValueAt(r, 3)));
                },
                (id, v) -> {
                    verifier(v);
                    LocalDate jour = dateValide(v[1]);
                    if (jour.isAfter(LocalDate.now())) erreur("futureDate");
                    String date = jour.toString();
                    Dao.Employe employePointage = dao.employe(v[0]);
                    if (employePointage == null) erreur("notFound");
                    // Hors contrat : refuser avant de proposer d'annuler un
                    // congé, sinon le congé serait perdu pour rien.
                    if (!dao.actifLe(employePointage, jour)) erreur("notUnderContract");
                    boolean dejaPresent = dao.pointages().stream().anyMatch(pt ->
                            pt.emp().equals(v[0]) && pt.date().startsWith(date)
                                    && pt.valeur().equalsIgnoreCase("oui"));
                    if (dejaPresent) erreur("alreadyPresent");
                    Dao.Conge couvrant = dao.congeCouvrant(v[0], date);
                    int choixConge = -1;
                    if (couvrant != null && !dao.estUnknown(couvrant)) {
                        Object[] options = {I18n.t("cancelLeaveDay"),
                                I18n.t("cancelLeaveFull"), "Ok"};
                        String message = I18n.t("onLeave");
                        if (LocalDate.parse(couvrant.demande()).isBefore(LocalDate.now()))
                            message += "\n" + I18n.t("leaveStartedPast");
                        // Échap / croix = Ok : on ne change rien. Le choix est
                        // seulement collecté ici, appliqué après la confirmation
                        // rétroactive ci-dessous (un Non ne doit rien annuler).
                        choixConge = JOptionPane.showOptionDialog(this,
                                message, "",
                                JOptionPane.DEFAULT_OPTION,
                                JOptionPane.INFORMATION_MESSAGE, null,
                                options, options[2]);
                        if (choixConge != 0 && choixConge != 1) return null;
                    }
                    // Pointage rétroactif un jour ouvrable : prévenir avant de
                    // marquer tous les autres absents ce jour-là (faute de date).
                    if (jour.isBefore(LocalDate.now()) && dao.estJourOuvre(jour)) {
                        boolean autresConcernes = false;
                        for (Dao.Employe autre : dao.employes()) {
                            if (autre.num().equals(v[0])) continue;
                            if (!dao.actifLe(autre, jour)) continue;
                            boolean present = dao.pointages().stream().anyMatch(pt ->
                                    pt.emp().equals(autre.num())
                                            && pt.date().startsWith(date)
                                            && pt.valeur().equalsIgnoreCase("oui"));
                            if (!present && dao.congeCouvrant(autre.num(), date) == null)
                                autresConcernes = true;
                        }
                        if (autresConcernes && JOptionPane.showConfirmDialog(this,
                                String.format(I18n.t("retroPresent"),
                                        affichageDate(date)), "",
                                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION)
                            return null;
                    }
                    int num = choixConge == 0 || choixConge == 1
                            ? dao.marquerPresentEnAnnulantConge(v[0], date,
                                    choixConge == 1)
                            : dao.marquerPresent(v[0], date, "unknown");
                    if (num == -3) erreur("notUnderContract");
                    if (num == -2) erreur("onLeave");
                    if (num < 0) erreur("notFound");
                    return String.valueOf(num);
                },
                null,
                (id, v) -> {
                    if (id == null) erreur("selectFirst");
                    // C'est la date de la ligne sélectionnée qui compte,
                    // pas le champ date modifié. Jour ouvré : Absent crée
                    // une absence sans motif. Jour non ouvré (week-end,
                    // férié) : Absent retire juste le présent saisi par
                    // erreur, sans absence sans motif ni retenue.
                    Dao.Pointage ligne = dao.pointages().stream()
                            .filter(pt -> String.valueOf(pt.num()).equals(id))
                            .findFirst().orElse(null);
                    if (ligne == null) erreur("recordNotFound");
                    boolean ouvre = dao.estJourOuvre(LocalDate.parse(
                            ligne.date().substring(0, 10)));
                    String messageAbsent = dao.aRestaurationConge(ligne.emp(),
                            ligne.date().substring(0, 10))
                            ? I18n.t("confirmRestoreLeave")
                            : I18n.t(ouvre ? "confirmAbsent"
                                    : "confirmRemovePresent");
                    if (JOptionPane.showConfirmDialog(this, messageAbsent, "",
                            JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION)
                        return "cancel";
                    if (!dao.marquerAbsentParSuppression(Integer.parseInt(id),
                            "unknown"))
                        erreur("recordNotFound");
                    return null;
                },
                champs, table, barrePointages, null,
                () -> champs[1].setText(LocalDate.now().format(FORMAT_DATE)),
                2, comboEmploye,
                () -> {
                    try {
                        return dao.employes().stream()
                                .map(e -> new String[]{e.num(), e.prenom(), e.nom()})
                                .toList();
                    } catch (Exception ex) {
                        return java.util.List.of();
                    }
                },
                id -> barrePointages.effacer(), null, null, "present", "absent");
        barrePointages.lierTable(table[0]);
        masqueDate(champs[1], false);
        return p;
    }

    private JPanel panneauSimple(String titreCle, String noteCle, String[] colonnes,
                                 JPanel controles) {
        JPanel p = new JPanel(new BorderLayout(0, 16));
        p.setBackground(FOND);
        p.setBorder(new EmptyBorder(24, 24, 24, 24));
        JPanel haut = new JPanel();
        haut.setOpaque(false);
        haut.setLayout(new BoxLayout(haut, BoxLayout.Y_AXIS));
        haut.add(titrePage(titreCle));
        if (noteCle != null) {
            haut.add(Box.createVerticalStrut(6));
            JLabel note = new JLabel(I18n.t(noteCle));
            note.setFont(new Font("SansSerif", Font.PLAIN, 13));
            note.setForeground(GRIS);
            haut.add(note);
        }
        p.add(haut, BorderLayout.NORTH);
        haut.add(Box.createVerticalStrut(12));
        haut.add(controles);
        Carte carte = new Carte();
        carte.setLayout(new BorderLayout());
        carte.setBorder(new EmptyBorder(8, 8, 8, 8));
        JTable table = tableModerne(colonnes);
        carte.add(scrollModerne(table), BorderLayout.CENTER);
        p.add(carte, BorderLayout.CENTER);
        controles.putClientProperty("table", table);
        return p;
    }

    private JPanel panneauAbsences() {
        JPanel controles = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        controles.setOpaque(false);
        controles.setAlignmentX(Component.LEFT_ALIGNMENT);
        JTextField date = champ();
        champDateAbsences = date;
        masqueDate(date, false);
        date.setText(LocalDate.now().format(FORMAT_DATE));
        date.setPreferredSize(new Dimension(160, 38));
        JLabel label = new JLabel(I18n.t("date") + " (dd.mm.yyyy)");
        label.setFont(new Font("SansSerif", Font.BOLD, 13));
        label.setForeground(GRIS);
        controles.add(label);
        controles.add(date);
        JTable[] ref = new JTable[1];
        Remplir[] listerRef = new Remplir[1];
        BarreRecherche barreAbsences = new BarreRecherche(190,
                () -> executer(listerRef[0]));
        Remplir lister = () -> {
            String texte = date.getText().trim();
            if (texte.isEmpty()) {
                texte = LocalDate.now().format(FORMAT_DATE);
                date.setText(texte);
            }
            LocalDate d = dateValide(texte);
            java.util.List<Object[]> lignes = new ArrayList<>();
            for (Dao.Employe e : dao.absents(d.toString())) {
                Dao.Conge c = dao.congeCouvrant(e.num(), d.toString());
                String motif = c == null ? "" : motifAffiche(c.motif());
                String type = c == null ? "" : libelleType(c.type());
                if (!correspondRecherche(barreAbsences.texte(), e.num(),
                        e.prenom(), e.nom(), motif, type,
                        c == null ? "" : c.motif())) continue;
                lignes.add(new Object[]{e.num(), e.prenom(), e.nom(), motif, type});
            }
            remplirTable(ref[0], lignes);
        };
        listerRef[0] = lister;
        date.addActionListener(e -> executer(lister));
        controles.add(bouton("list", () -> executer(lister)));
        controles.add(barreAbsences);
        JPanel p = panneauSimple("absences", "absentList",
                new String[]{I18n.t("empNo"), I18n.t("firstName"), I18n.t("lastName"),
                        I18n.t("reason"), I18n.t("leaveType")}, controles);
        ref[0] = (JTable) controles.getClientProperty("table");
        barreAbsences.lierTable(ref[0]);
        // Date choisie preservee en revenant sur l'ecran.
        rafraichisseurs.put("absences", lister);
        return p;
    }

    private JPanel panneauRestants() {
        JPanel controles = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        controles.setOpaque(false);
        controles.setAlignmentX(Component.LEFT_ALIGNMENT);
        JTable[] ref = new JTable[1];
        Remplir[] listerRef = new Remplir[1];
        BarreRecherche barreRestants = new BarreRecherche(210,
                () -> executer(listerRef[0]));
        Remplir lister = () -> {
            quotasRestants.clear();
            for (Dao.Employe e : dao.employes())
                quotasRestants.put(e.num(),
                        dao.quotaAnnuel(e.num(), LocalDate.now().getYear()));
            remplirTable(ref[0], dao.joursRestants().stream()
                    .filter(l -> correspondRecherche(barreRestants.texte(), l))
                    .toList());
        };
        listerRef[0] = lister;
        controles.add(bouton("list", () -> executer(lister)));
        controles.add(barreRestants);
        JPanel p = panneauSimple("remaining", "remainingNote",
                new String[]{I18n.t("empNo"), I18n.t("firstName"), I18n.t("lastName"),
                        I18n.t("quotaDays"), I18n.t("takenDays"),
                        I18n.t("remainingDays")}, controles);
        ref[0] = (JTable) controles.getClientProperty("table");
        barreRestants.lierTable(ref[0]);
        // Barre de progression des jours restants, nombre toujours visible.
        ref[0].getColumnModel().getColumn(5).setCellRenderer(
                new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v,
                    boolean sel, boolean focus, int row, int col) {
                JPanel cellule = new JPanel(new BorderLayout(10, 0));
                cellule.setBackground(estHighlight(t, row) ? OR
                        : sel ? VERT_CLAIR : row % 2 == 0 ? CARTE : LIGNE_ALT);
                cellule.setBorder(new EmptyBorder(0, 12, 0, 12));
                int jours = 0;
                try { jours = Integer.parseInt(String.valueOf(v).trim()); }
                catch (Exception ignored) {}
                Object numEmp = t.getModel().getValueAt(
                        t.convertRowIndexToModel(row), 0);
                int quota = Math.max(1, quotasRestants.getOrDefault(
                        String.valueOf(numEmp), 30));
                int j = Math.max(0, Math.min(quota, jours));
                JPanel barre = new JPanel() {
                    @Override protected void paintComponent(Graphics g) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                                RenderingHints.VALUE_ANTIALIAS_ON);
                        g2.setColor(BORD);
                        g2.fillRoundRect(0, getHeight() / 2 - 3, 120, 6, 6, 6);
                        g2.setColor(j == 0 ? new Color(0xD9534A)
                                : j < 5 ? new Color(0xD9A441) : new Color(0x2E9E5B));
                        g2.fillRoundRect(0, getHeight() / 2 - 3, 120 * j / quota, 6, 6, 6);
                        g2.dispose();
                    }
                };
                barre.setOpaque(false);
                barre.setPreferredSize(new Dimension(120, 40));
                JLabel nombre = new JLabel(String.valueOf(v));
                nombre.setFont(new Font("SansSerif", Font.BOLD, 14));
                nombre.setForeground(estHighlight(t, row) ? SUR_OR : TEXTE);
                cellule.add(barre, BorderLayout.WEST);
                cellule.add(nombre, BorderLayout.CENTER);
                return cellule;
            }
        });
        rafraichisseurs.put("restants", lister);
        return p;
    }

    // ---------- Fiche de paie : aperçu dans le logiciel, puis Imprimer ----------
    private JPanel panneauPaie() {
        JPanel p = new JPanel(new BorderLayout(16, 16));
        p.setBackground(FOND);
        p.setBorder(new EmptyBorder(24, 24, 24, 24));
        p.add(titrePage("payslip"), BorderLayout.NORTH);

        // Réglages en panneau latéral 360 px, aperçu A4 blanc à droite.
        Carte controles = new Carte();
        controles.setLayout(new BoxLayout(controles, BoxLayout.Y_AXIS));
        controles.setBorder(new EmptyBorder(20, 20, 20, 20));
        controles.setPreferredSize(new Dimension(360, 0));
        recherchePaie = new BarreRecherche(170,
                () -> executer(this::rafraichirPaie));
        recherchePaie.setAlignmentX(Component.LEFT_ALIGNMENT);
        recherchePaie.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        controles.add(recherchePaie);
        controles.add(Box.createVerticalStrut(12));
        JLabel label = new JLabel(I18n.t("employee"));
        label.setFont(new Font("SansSerif", Font.BOLD, 13));
        label.setForeground(GRIS);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        controles.add(label);
        controles.add(Box.createVerticalStrut(4));
        comboPaie = new JComboBox<>();
        comboPaie.addActionListener(e -> {
            if (!majComboPaie) {
                selectionPaieSouhaitee = comboValeur(comboPaie);
                if (employePaie != null && !employePaie.num()
                        .equals(selectionPaieSouhaitee)) invaliderApercuPaie();
            }
        });
        styleCombo(comboPaie);
        label.setLabelFor(comboPaie);
        comboPaie.setAlignmentX(Component.LEFT_ALIGNMENT);
        comboPaie.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        controles.add(comboPaie);
        controles.add(Box.createVerticalStrut(12));
        JLabel labelMois = new JLabel(I18n.t("month"));
        labelMois.setFont(new Font("SansSerif", Font.BOLD, 13));
        labelMois.setForeground(GRIS);
        labelMois.setAlignmentX(Component.LEFT_ALIGNMENT);
        controles.add(labelMois);
        controles.add(Box.createVerticalStrut(4));
        comboMoisPaie = new JComboBox<>();
        styleCombo(comboMoisPaie);
        labelMois.setLabelFor(comboMoisPaie);
        comboMoisPaie.setAlignmentX(Component.LEFT_ALIGNMENT);
        comboMoisPaie.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        java.util.List<String> moisIds = new ArrayList<>();
        java.time.YearMonth courant = java.time.YearMonth.now();
        java.util.Locale locale = switch (I18n.lang()) {
            case FR -> java.util.Locale.FRENCH;
            case DE -> java.util.Locale.GERMAN;
            case EN -> java.util.Locale.ENGLISH;
        };
        for (int i = 0; i <= 120; i++) {
            java.time.YearMonth ym = courant.minusMonths(i);
            moisIds.add(ym.toString());
            comboMoisPaie.addItem(ym.getMonth().getDisplayName(
                    java.time.format.TextStyle.FULL, locale) + " " + ym.getYear());
        }
        comboMoisPaie.putClientProperty("ids", moisIds);
        comboMoisPaie.setSelectedIndex(1); // mois précédent par défaut
        comboMoisPaie.addActionListener(e -> {
            if (fichePaie != null) {
                String sel = comboValeur(comboMoisPaie);
                if (sel != null && !sel.equals(String.format("%04d-%02d",
                        fichePaie.annee(), fichePaie.mois())))
                    invaliderApercuPaie();
            }
        });
        controles.add(comboMoisPaie);
        controles.add(Box.createVerticalStrut(16));
        JButton afficher = bouton("show", this::afficherPaie);
        afficher.setAlignmentX(Component.LEFT_ALIGNMENT);
        afficher.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        controles.add(afficher);
        controles.add(Box.createVerticalGlue());
        boutonImprimer = boutonSecondaire("print", this::imprimerPaie);
        boutonImprimer.setEnabled(false);
        boutonImprimer.setAlignmentX(Component.LEFT_ALIGNMENT);
        boutonImprimer.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        controles.add(boutonImprimer);
        p.add(controles, BorderLayout.WEST);

        // Aperçu : page blanche texte noir, comme le PDF.
        JPanel carte = new JPanel(new BorderLayout(0, 14)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Color.WHITE);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        carte.setOpaque(false);
        carte.setBorder(new EmptyBorder(24, 32, 24, 32));

        apercuHint = new JLabel("<html>" + I18n.t("payslipHint") + "</html>");
        apercuHint.setFont(new Font("SansSerif", Font.PLAIN, 14));
        apercuHint.setForeground(new Color(0x5A6B60));
        apercuHint.setHorizontalAlignment(SwingConstants.CENTER);

        apercuCorps = new JPanel();
        apercuCorps.setOpaque(false);
        apercuCorps.setLayout(new BoxLayout(apercuCorps, BoxLayout.Y_AXIS));
        apercuCorps.setVisible(false);

        JPanel centreApercu = new JPanel(new BorderLayout());
        centreApercu.setOpaque(false);
        centreApercu.add(apercuHint, BorderLayout.CENTER);
        centreApercu.add(apercuCorps, BorderLayout.NORTH);
        JScrollPane apercuScroll = new JScrollPane(centreApercu);
        apercuScroll.setBorder(BorderFactory.createEmptyBorder());
        apercuScroll.setOpaque(false);
        apercuScroll.getViewport().setOpaque(false);
        carte.add(apercuScroll, BorderLayout.CENTER);
        p.add(carte, BorderLayout.CENTER);

        rafraichisseurs.put("paie", this::rafraichirPaie);
        return p;
    }

    // ----- Maquette Claude 27 dec. : net d'abord, puis mois/nom, detail -----
    private record LignePaie(String libelle, String jours, String gain,
                             String retenue) {}

    private static String montantPaie(long montant, String signe) {
        return signe + formaterMontant(Math.abs(montant)).replace(' ', '\u00A0')
                + "\u00A0AR";
    }

    private static java.util.List<long[]> regulLignes(Dao.FichePaie f) {
        java.util.List<long[]> lignes = new ArrayList<>();
        if (f == null) return lignes;
        if (f.regulDetail() != null) {
            for (String part : f.regulDetail().split(";")) {
                String[] kv = part.trim().split(":");
                if (kv.length != 2) continue;
                try {
                    String[] ym = kv[0].split("-");
                    lignes.add(new long[]{Long.parseLong(ym[0]),
                            Long.parseLong(ym[1]), Long.parseLong(kv[1])});
                } catch (NumberFormatException ignored) { }
            }
        }
        if (lignes.isEmpty() && f.regularisation() != 0)
            lignes.add(new long[]{0, 0, f.regularisation()});
        return lignes;
    }

    private static java.util.List<LignePaie> lignesPaie(Dao.FichePaie f) {
        java.util.List<LignePaie> lignes = new ArrayList<>();
        lignes.add(new LignePaie(I18n.t("proratedGross"), "",
                montantPaie(f.salaireMois(), "+ "), ""));
        if (f.joursUnknown() >= 0 && f.joursSansSolde() >= 0) {
            if (f.joursUnknown() > 0)
                lignes.add(new LignePaie(I18n.t("unknownReason"),
                        String.valueOf(f.joursUnknown()), "",
                        montantPaie(f.joursUnknown() * 10000L, "- ")));
            if (f.joursSansSolde() > 0)
                lignes.add(new LignePaie(I18n.t("unpaidLeaveLabel"),
                        String.valueOf(f.joursSansSolde()), "",
                        montantPaie(f.joursSansSolde() * 10000L, "- ")));
        } else if (f.joursDeduits() > 0) {
            // Ancienne fiche figee sans detail par type.
            lignes.add(new LignePaie(I18n.t("unknownReason") + " / "
                    + I18n.t("unpaidLeaveLabel"),
                    String.valueOf(f.joursDeduits()), "",
                    montantPaie(f.joursDeduits() * 10000L, "- ")));
        }
        for (long[] r : regulLignes(f)) {
            String libelle = I18n.t("regularisation")
                    + (r[0] > 0 ? String.format(" (%02d.%04d)", r[1], r[0]) : "");
            if (r[2] >= 0)
                lignes.add(new LignePaie(libelle, "", montantPaie(r[2], "+ "), ""));
            else
                lignes.add(new LignePaie(libelle, "", "",
                        montantPaie(r[2], "- ")));
        }
        return lignes;
    }

    private static long montantNonRetenu(Dao.FichePaie f) {
        long gains = f.salaireMois();
        long retenues = f.joursDeduits() * 10000L;
        for (long[] r : regulLignes(f)) {
            if (r[2] >= 0) gains += r[2]; else retenues += -r[2];
        }
        return Math.max(0, retenues - gains);
    }

    private static String moisPaie(java.time.YearMonth ym) {
        java.util.Locale locale = switch (I18n.lang()) {
            case FR -> java.util.Locale.FRENCH;
            case DE -> java.util.Locale.GERMAN;
            case EN -> java.util.Locale.ENGLISH;
        };
        String mois = ym.getMonth().getDisplayName(
                java.time.format.TextStyle.FULL, locale);
        return Character.toUpperCase(mois.charAt(0)) + mois.substring(1)
                + " " + ym.getYear();
    }

    private JLabel labelPaie(String texte, int style, int taille, Color couleur) {
        JLabel l = new JLabel(texte);
        l.setFont(new Font("SansSerif", style, taille));
        l.setForeground(couleur);
        return l;
    }

    private void construireApercuPaie(Dao.Employe e, java.time.YearMonth ym) {
        Color vert = new Color(0x14382A), texte = new Color(0x111A15);
        Color secondaire = new Color(0x4A5A52), trait = new Color(0xC5D1CA);
        apercuCorps.removeAll();

        JPanel entete = new JPanel(new BorderLayout(14, 0));
        entete.setOpaque(false);
        entete.setAlignmentX(Component.LEFT_ALIGNMENT);
        entete.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
        entete.add(new JLabel(Logo.rond(56)), BorderLayout.WEST);
        JPanel titres = new JPanel();
        titres.setOpaque(false);
        titres.setLayout(new BoxLayout(titres, BoxLayout.Y_AXIS));
        titres.add(Box.createVerticalGlue());
        titres.add(labelPaie(I18n.t("payslip"), Font.BOLD, 24, vert));
        titres.add(labelPaie(moisPaie(ym), Font.PLAIN, 13, secondaire));
        titres.add(Box.createVerticalGlue());
        entete.add(titres, BorderLayout.CENTER);
        if (fichePaie.provisoire()) {
            JLabel badge = labelPaie(I18n.t("provisional"), Font.BOLD, 12, vert);
            badge.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createDashedBorder(secondaire, 1.2f, 4f, 3f, true),
                    new EmptyBorder(4, 10, 4, 10)));
            JPanel badgeWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 12));
            badgeWrap.setOpaque(false);
            badgeWrap.add(badge);
            entete.add(badgeWrap, BorderLayout.EAST);
        }
        apercuCorps.add(entete);
        apercuCorps.add(Box.createVerticalStrut(18));

        // Net a payer d'abord : bandeau vert, filet or.
        JPanel net = new JPanel(new BorderLayout(16, 0)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(0x14382A));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        net.setOpaque(false);
        net.setAlignmentX(Component.LEFT_ALIGNMENT);
        net.setMaximumSize(new Dimension(Integer.MAX_VALUE, 76));
        net.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 3, 0, OR),
                new EmptyBorder(12, 18, 12, 18)));
        JLabel netLabel = labelPaie(I18n.t("netPay"), Font.BOLD, 14,
                new Color(0xF2EFE6));
        net.add(netLabel, BorderLayout.WEST);
        JLabel netMontant = labelPaie(montantPaie(fichePaie.net(), ""),
                Font.BOLD, 33, Color.WHITE);
        netMontant.setHorizontalAlignment(SwingConstants.RIGHT);
        net.add(netMontant, BorderLayout.EAST);
        apercuCorps.add(net);
        apercuCorps.add(Box.createVerticalStrut(18));

        apercuCorps.add(labelPaie(e.prenom() + " " + e.nom(), Font.BOLD, 17, texte));
        apercuCorps.add(labelPaie(e.num() + "  ·  " + e.poste(),
                Font.PLAIN, 12, secondaire));
        apercuCorps.add(labelPaie(I18n.t("period") + " : "
                + ym.atDay(1).format(FORMAT_DATE) + " – "
                + ym.atEndOfMonth().format(FORMAT_DATE),
                Font.PLAIN, 12, secondaire));
        apercuCorps.add(Box.createVerticalStrut(18));

        // Detail : Libelle | Jours | Gain | Retenue
        JPanel table = new JPanel(new GridBagLayout());
        table.setOpaque(false);
        table.setAlignmentX(Component.LEFT_ALIGNMENT);
        String[] colonnes = {I18n.t("payLabel"), I18n.t("payDays"),
                I18n.t("payGain"), I18n.t("payDeduction")};
        java.util.List<LignePaie> lignes = lignesPaie(fichePaie);
        for (int r = 0; r <= lignes.size(); r++) {
            String[] valeurs = r == 0 ? colonnes : new String[]{
                    lignes.get(r - 1).libelle(), lignes.get(r - 1).jours(),
                    lignes.get(r - 1).gain(), lignes.get(r - 1).retenue()};
            for (int c = 0; c < 4; c++) {
                JLabel cellule = labelPaie(valeurs[c],
                        r == 0 ? Font.BOLD : Font.PLAIN, r == 0 ? 12 : 13,
                        r == 0 ? secondaire : texte);
                cellule.setHorizontalAlignment(c == 0
                        ? SwingConstants.LEFT : SwingConstants.RIGHT);
                cellule.setOpaque(r == 0);
                if (r == 0) cellule.setBackground(new Color(0xE8EFEB));
                cellule.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, trait),
                        new EmptyBorder(7, 10, 7, 10)));
                GridBagConstraints gbc = new GridBagConstraints();
                gbc.gridx = c; gbc.gridy = r;
                gbc.fill = GridBagConstraints.BOTH;
                gbc.weightx = c == 0 ? 1.0 : 0.0;
                gbc.ipadx = c == 1 ? 24 : (c > 1 ? 70 : 0);
                table.add(cellule, gbc);
            }
        }
        apercuCorps.add(table);
        long nonRetenu = montantNonRetenu(fichePaie);
        if (nonRetenu > 0) {
            apercuCorps.add(Box.createVerticalStrut(10));
            apercuCorps.add(labelPaie(I18n.t("notWithheld") + " : "
                    + montantPaie(nonRetenu, ""), Font.BOLD, 13, texte));
        }
        apercuCorps.add(Box.createVerticalStrut(18));
        apercuCorps.add(labelPaie(I18n.t("date") + " : "
                + LocalDate.now().format(FORMAT_DATE), Font.PLAIN, 11, secondaire));
        apercuCorps.revalidate();
        apercuCorps.repaint();
    }

    /** Apercu perime : employe/mois change ou donnees modifiees ailleurs,
     *  Imprimer desactive jusqu'au prochain Afficher. */
    private void invaliderApercuPaie() {
        employePaie = null;
        fichePaie = null;
        if (apercuCorps != null) apercuCorps.setVisible(false);
        if (apercuHint != null) apercuHint.setVisible(true);
        if (boutonImprimer != null) boutonImprimer.setEnabled(false);
    }

    private void rafraichirPaie() throws Exception {
        String selection = selectionPaieSouhaitee != null
                ? selectionPaieSouhaitee : comboValeur(comboPaie);
        String q = recherchePaie == null ? "" : recherchePaie.texte();
        java.util.List<Dao.Employe> employes = dao.employes().stream()
                .filter(e -> correspondRecherche(q, e.prenom(), e.nom(),
                        e.num(), e.poste()))
                .toList();
        majComboPaie = true;
        try {
            comboPaie.putClientProperty("ids",
                    employes.stream().map(Dao.Employe::num).toList());
            comboPaie.removeAllItems();
            for (Dao.Employe e : employes) {
                comboPaie.addItem(e.prenom() + " " + e.nom() + " — " + e.num());
            }
            comboSelectionner(comboPaie, selection);
        } finally {
            majComboPaie = false;
        }
        if (employePaie != null) {
            boolean perime = !employePaie.equals(dao.employe(employePaie.num()));
            // Recherche qui exclut l'employé affiché, ou combo sur un autre.
            if (!perime && employes.stream()
                    .noneMatch(e -> e.num().equals(employePaie.num()))) perime = true;
            if (!perime) {
                String sel = comboValeur(comboPaie);
                if (sel != null && !sel.equals(employePaie.num())) perime = true;
            }
            // Données modifiées dans un autre écran : recalculer et comparer.
            // Mois terminé non imprimé : le recalcul suit les corrections
            // rétroactives, l'aperçu périmé est invalidé. Fiche imprimée
            // figée : le recalcul rend la fiche figée, aucun écart.
            if (!perime && fichePaie != null) {
                Dao.FichePaie recalculee = dao.calculerPaie(employePaie.num(),
                        fichePaie.annee(), fichePaie.mois());
                if (recalculee == null
                        || recalculee.salaireMois() != fichePaie.salaireMois()
                        || recalculee.joursDeduits() != fichePaie.joursDeduits()
                        || recalculee.regularisation() != fichePaie.regularisation()
                        || recalculee.net() != fichePaie.net()) perime = true;
            }
            if (perime) invaliderApercuPaie();
        }
    }

    /** Liste des mois de paie reconstruite (changement de mois à minuit). */
    private void reconstruireMoisPaie() {
        if (comboMoisPaie == null) return;
        String selection = comboValeur(comboMoisPaie);
        java.util.List<String> moisIds = new ArrayList<>();
        java.time.YearMonth courant = java.time.YearMonth.now();
        java.util.Locale locale = switch (I18n.lang()) {
            case FR -> java.util.Locale.FRENCH;
            case DE -> java.util.Locale.GERMAN;
            case EN -> java.util.Locale.ENGLISH;
        };
        comboMoisPaie.removeAllItems();
        for (int i = 0; i <= 120; i++) {
            java.time.YearMonth ym = courant.minusMonths(i);
            moisIds.add(ym.toString());
            comboMoisPaie.addItem(ym.getMonth().getDisplayName(
                    java.time.format.TextStyle.FULL, locale) + " " + ym.getYear());
        }
        comboMoisPaie.putClientProperty("ids", moisIds);
        comboSelectionner(comboMoisPaie, selection);
        if (comboMoisPaie.getSelectedIndex() < 0) comboMoisPaie.setSelectedIndex(1);
    }

    private void afficherPaie() {
        executer(() -> {
            String num = comboValeur(comboPaie);
            if (num == null) {
                JOptionPane.showMessageDialog(this,
                        recherchePaie != null && !recherchePaie.texte().isEmpty()
                                ? I18n.t("noResults") : I18n.t("noEmployee"));
                return;
            }
            Dao.Employe e = dao.employe(num);
            if (e == null) {
                JOptionPane.showMessageDialog(this, I18n.t("notFound"));
                return;
            }
            employePaie = e;
            java.time.YearMonth ym = java.time.YearMonth.parse(comboValeur(comboMoisPaie));
            fichePaie = dao.calculerPaie(e.num(), ym.getYear(), ym.getMonthValue());
            if (fichePaie.figee() && dao.paieFigeeObsolete(
                    e.num(), ym.getYear(), ym.getMonthValue()))
                JOptionPane.showMessageDialog(this,
                        I18n.t("payslipFrozenObsolete"));
            absencesPaie = fichePaie.joursDeduits();
            montantPaie = fichePaie.net();
            construireApercuPaie(e, ym);
            apercuHint.setVisible(false);
            apercuCorps.setVisible(true);
            boutonImprimer.setEnabled(true);
            revalidate();
            repaint();
        });
    }

    private void imprimerPaie() {
        if (employePaie == null) return;
        // Dernière vérification : l'aperçu doit correspondre aux choix.
        String selEmp = comboValeur(comboPaie);
        String selMois = comboValeur(comboMoisPaie);
        if (fichePaie == null
                || (selEmp != null && !selEmp.equals(employePaie.num()))
                || (selMois != null && !selMois.equals(String.format("%04d-%02d",
                        fichePaie.annee(), fichePaie.mois())))) {
            invaliderApercuPaie();
            JOptionPane.showMessageDialog(this, I18n.t("payslipHint"));
            return;
        }
        JFileChooser choix = new JFileChooser();
        choix.setDialogTitle(I18n.t("print") + " - " + I18n.t("payslip"));
        choix.setFileFilter(new FileNameExtensionFilter("PDF (*.pdf)", "pdf"));
        choix.setAcceptAllFileFilterUsed(false);
        File dossier = new File(System.getProperty("user.home"), "Documents");
        if (!dossier.isDirectory()) dossier = new File(System.getProperty("user.home"));
        choix.setCurrentDirectory(dossier);
        choix.setSelectedFile(new File(dossier, "FichePaie_"
                + employePaie.num().replaceAll("[^A-Za-z0-9._-]", "_")
                + (fichePaie == null ? "" : String.format("_%04d-%02d",
                        fichePaie.annee(), fichePaie.mois())) + ".pdf"));
        if (choix.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File fichier = choix.getSelectedFile();
        if (!fichier.getName().toLowerCase().endsWith(".pdf")) {
            fichier = new File(fichier.getParentFile(), fichier.getName() + ".pdf");
        }
        if (fichier.exists() && JOptionPane.showConfirmDialog(this,
                I18n.t("overwriteFile"), "", JOptionPane.YES_NO_OPTION)
                != JOptionPane.YES_OPTION) {
            return;
        }
        File cible = fichier;
        executer(() -> {
            try {
                ecrirePdfPaie(cible);
            } catch (java.io.IOException ex) {
                JOptionPane.showMessageDialog(this, I18n.t("pdfLocked"));
                return;
            }
            // Fiche figée seulement maintenant : PDF réellement écrit.
            // Un affichage ou une impression annulée ne fige rien.
            try {
                if (dao.figerPaie(fichePaie) && fichePaie != null)
                    fichePaie = new Dao.FichePaie(fichePaie.emp(),
                            fichePaie.annee(), fichePaie.mois(),
                            fichePaie.salaireMois(), fichePaie.joursDeduits(),
                            fichePaie.net(), fichePaie.provisoire(), true,
                            fichePaie.regularisation(), fichePaie.regulDetail(),
                            fichePaie.joursUnknown(), fichePaie.joursSansSolde());
            } catch (Exception ignored) { }
            if (JOptionPane.showConfirmDialog(this,
                    String.format(I18n.t("pdfSavedPath"), cible.getAbsolutePath()), "",
                    JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION
                    && Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(cible);
            }
        });
    }

    private void ecrirePdfPaie(File fichier) throws Exception {
        Dao.Employe e = employePaie;
        // Ecriture atomique : PDF temporaire dans le meme dossier, puis
        // remplacement. Un echec ne laisse pas un PDF corrompu.
        File dossier = fichier.getAbsoluteFile().getParentFile();
        File temporaire = File.createTempFile("fiche-paie-", ".pdf", dossier);
        boolean termine = false;
        try {
            // Maquette Claude : A4, marges 15 mm (42,52 pt).
            float marge = 42.52f;
            Document doc = new Document(PageSize.A4, marge, marge, marge, marge);
            try {
                PdfWriter.getInstance(doc, new FileOutputStream(temporaire));
                doc.open();
                com.itextpdf.text.BaseColor vert =
                        new com.itextpdf.text.BaseColor(0x14, 0x38, 0x2A);
                com.itextpdf.text.BaseColor or =
                        new com.itextpdf.text.BaseColor(0xD4, 0xAF, 0x5A);
                com.itextpdf.text.BaseColor texte =
                        new com.itextpdf.text.BaseColor(0x11, 0x1A, 0x15);
                com.itextpdf.text.BaseColor secondaire =
                        new com.itextpdf.text.BaseColor(0x4A, 0x5A, 0x52);
                com.itextpdf.text.BaseColor trait =
                        new com.itextpdf.text.BaseColor(0xC5, 0xD1, 0xCA);
                com.itextpdf.text.BaseColor enteteFond =
                        new com.itextpdf.text.BaseColor(0xE8, 0xEF, 0xEB);
                java.time.YearMonth ym = fichePaie == null
                        ? java.time.YearMonth.now().minusMonths(1)
                        : java.time.YearMonth.of(fichePaie.annee(), fichePaie.mois());

                // En-tete : logo RT dore, titre, mois, badge provisoire.
                PdfPTable entete = new PdfPTable(new float[]{1.15f, 5f, 2.2f});
                entete.setWidthPercentage(100);
                com.itextpdf.text.Image logoPdf =
                        com.itextpdf.text.Image.getInstance(logoRondBytes());
                logoPdf.scaleToFit(54, 54);
                PdfPCell cLogo = new PdfPCell(logoPdf);
                cLogo.setBorder(PdfPCell.NO_BORDER);
                cLogo.setPadding(0);
                entete.addCell(cLogo);
                PdfPCell cTitre = new PdfPCell();
                cTitre.setBorder(PdfPCell.NO_BORDER);
                cTitre.setPadding(0);
                cTitre.setVerticalAlignment(Element.ALIGN_MIDDLE);
                Paragraph titre = new Paragraph(I18n.t("payslip"),
                        policePdf(true, 21, vert));
                titre.setLeading(24);
                cTitre.addElement(titre);
                Paragraph sousTitre = new Paragraph(moisPaie(ym),
                        policePdf(false, 10.5f, secondaire));
                sousTitre.setLeading(13);
                cTitre.addElement(sousTitre);
                entete.addCell(cTitre);
                PdfPCell cBadge = new PdfPCell();
                cBadge.setBorder(PdfPCell.NO_BORDER);
                cBadge.setPadding(0);
                cBadge.setHorizontalAlignment(Element.ALIGN_RIGHT);
                cBadge.setVerticalAlignment(Element.ALIGN_MIDDLE);
                if (fichePaie != null && fichePaie.provisoire()) {
                    PdfPTable badge = new PdfPTable(1);
                    badge.setWidthPercentage(88);
                    badge.setHorizontalAlignment(Element.ALIGN_RIGHT);
                    PdfPCell cb = new PdfPCell(new Phrase(I18n.t("provisional"),
                            policePdf(true, 9, vert)));
                    cb.setHorizontalAlignment(Element.ALIGN_CENTER);
                    cb.setBorder(PdfPCell.NO_BORDER);
                    // Pointille : cadre en tirets dessine a la main.
                    cb.setCellEvent((cell, rect, canvases) -> {
                        PdfContentByte canvas = canvases[PdfPTable.LINECANVAS];
                        canvas.saveState();
                        canvas.setColorStroke(secondaire);
                        canvas.setLineWidth(0.8f);
                        canvas.setLineDash(4f, 3f, 0f);
                        canvas.rectangle(rect.getLeft(), rect.getBottom(),
                                rect.getWidth(), rect.getHeight());
                        canvas.stroke();
                        canvas.restoreState();
                    });
                    cb.setPadding(5);
                    badge.addCell(cb);
                    cBadge.addElement(badge);
                }
                entete.addCell(cBadge);
                doc.add(entete);
                doc.add(espacePaie(18));

                // Net a payer d'abord : bandeau vert, filet or, bloc entier.
                PdfPTable net = new PdfPTable(new float[]{2.2f, 3.8f});
                net.setWidthPercentage(100);
                net.setKeepTogether(true);
                PdfPCell cNetLabel = new PdfPCell(new Phrase(I18n.t("netPay"),
                        policePdf(true, 10.5f,
                                new com.itextpdf.text.BaseColor(0xF2, 0xEF, 0xE6))));
                cNetLabel.setBackgroundColor(vert);
                cNetLabel.setBorder(PdfPCell.BOTTOM);
                cNetLabel.setBorderColor(or);
                cNetLabel.setBorderWidthBottom(2.2f);
                cNetLabel.setPadding(14);
                cNetLabel.setVerticalAlignment(Element.ALIGN_MIDDLE);
                net.addCell(cNetLabel);
                PdfPCell cNet = new PdfPCell(new Phrase(
                        montantPaie(montantPaie, ""),
                        policePdf(true, 33, com.itextpdf.text.BaseColor.WHITE)));
                cNet.setBackgroundColor(vert);
                cNet.setBorder(PdfPCell.BOTTOM);
                cNet.setBorderColor(or);
                cNet.setBorderWidthBottom(2.2f);
                cNet.setPadding(14);
                cNet.setHorizontalAlignment(Element.ALIGN_RIGHT);
                cNet.setVerticalAlignment(Element.ALIGN_MIDDLE);
                net.addCell(cNet);
                doc.add(net);
                doc.add(espacePaie(18));

                // Puis mois et nom : employe, numero, poste, periode.
                Paragraph nom = new Paragraph(e.prenom() + " " + e.nom(),
                        policePdf(true, 16.5f, texte));
                nom.setLeading(19);
                doc.add(nom);
                Paragraph details = new Paragraph(e.num() + "  ·  " + e.poste()
                        + "\n" + I18n.t("period") + " : "
                        + ym.atDay(1).format(FORMAT_DATE) + " – "
                        + ym.atEndOfMonth().format(FORMAT_DATE),
                        policePdf(false, 9, secondaire));
                details.setLeading(12);
                doc.add(details);
                doc.add(espacePaie(18));

                // Detail : Libelle | Jours | Gain | Retenue.
                // En-tete repete si le tableau deborde sur une page 2.
                PdfPTable table = new PdfPTable(new float[]{4.6f, 1.1f, 2.15f, 2.15f});
                table.setWidthPercentage(100);
                table.setHeaderRows(1);
                String[] colonnes = {I18n.t("payLabel"), I18n.t("payDays"),
                        I18n.t("payGain"), I18n.t("payDeduction")};
                for (int c = 0; c < 4; c++) {
                    PdfPCell cell = new PdfPCell(new Phrase(colonnes[c],
                            policePdf(true, 9, secondaire)));
                    cell.setBackgroundColor(enteteFond);
                    cell.setBorder(PdfPCell.BOTTOM);
                    cell.setBorderColor(trait);
                    cell.setBorderWidthBottom(0.7f);
                    cell.setPadding(6);
                    cell.setHorizontalAlignment(c == 0
                            ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT);
                    table.addCell(cell);
                }
                if (fichePaie != null) {
                    for (LignePaie ligne : lignesPaie(fichePaie)) {
                        String[] valeurs = {ligne.libelle(), ligne.jours(),
                                ligne.gain(), ligne.retenue()};
                        for (int c = 0; c < 4; c++) {
                            PdfPCell cell = new PdfPCell(new Phrase(valeurs[c],
                                    policePdf(false, 10.5f, texte)));
                            cell.setBorder(PdfPCell.BOTTOM);
                            cell.setBorderColor(trait);
                            cell.setBorderWidthBottom(0.5f);
                            cell.setPadding(6);
                            cell.setHorizontalAlignment(c == 0
                                    ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT);
                            table.addCell(cell);
                        }
                    }
                }
                doc.add(table);

                if (fichePaie != null && montantNonRetenu(fichePaie) > 0) {
                    doc.add(espacePaie(10));
                    Paragraph nonRetenu = new Paragraph(I18n.t("notWithheld")
                            + " : " + montantPaie(montantNonRetenu(fichePaie), ""),
                            policePdf(true, 10.5f, texte));
                    doc.add(nonRetenu);
                }
                doc.add(espacePaie(18));
                Paragraph pied = new Paragraph(I18n.t("date") + " : "
                        + LocalDate.now().format(FORMAT_DATE),
                        policePdf(false, 8, secondaire));
                doc.add(pied);
            } finally {
                if (doc.isOpen()) doc.close();
            }
            try {
                java.nio.file.Files.move(temporaire.toPath(), fichier.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException ex) {
                java.nio.file.Files.move(temporaire.toPath(), fichier.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            termine = true;
        } finally {
            if (!termine) temporaire.delete();
        }
    }

    private static byte[] logoRondBytes() throws Exception {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                216, 216, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        Logo.rond(216).paintIcon(null, g, 0, 0);
        g.dispose();
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    private static Paragraph espacePaie(float hauteur) {
        Paragraph p = new Paragraph(" ", policePdf(false, 2));
        p.setLeading(hauteur);
        p.setSpacingBefore(0);
        p.setSpacingAfter(0);
        return p;
    }

    private static com.itextpdf.text.Font policePdf(boolean gras, float taille,
            com.itextpdf.text.BaseColor couleur) {
        com.itextpdf.text.Font f = policePdf(gras, taille);
        f.setColor(couleur);
        return f;
    }

    private static com.itextpdf.text.Font policePdf(boolean gras, float taille) {
        try {
            com.itextpdf.text.pdf.BaseFont base =
                    com.itextpdf.text.pdf.BaseFont.createFont(
                            gras ? "DejaVuSans-Bold.ttf" : "DejaVuSans.ttf",
                            com.itextpdf.text.pdf.BaseFont.IDENTITY_H,
                            com.itextpdf.text.pdf.BaseFont.EMBEDDED, true,
                            gras ? PolicePdf.gras() : PolicePdf.regulier(), null);
            return new com.itextpdf.text.Font(base, taille);
        } catch (Exception ex) {
            return FontFactory.getFont(gras
                    ? FontFactory.HELVETICA_BOLD : FontFactory.HELVETICA, taille);
        }
    }
}
