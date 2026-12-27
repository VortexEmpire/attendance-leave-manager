package Sources;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/** Point d'entrée, gardé pour le workflow d'installation. */
public class NewJFrame {
    public static void main(String[] args) {
        try {
            // Swing pur, peinture personnalisée (refonte Claude).
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        SwingUtilities.invokeLater(() -> {
            try {
                new MainFrame().setVisible(true);
            } catch (Exception e) {
                // Base inaccessible/corrompue ou déjà ouverte : le dire
                // clairement au lieu de ne rien afficher.
                javax.swing.JOptionPane.showMessageDialog(null, I18n.t("dbError"));
            }
        });
    }
}
