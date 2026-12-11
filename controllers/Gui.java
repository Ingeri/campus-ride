package controllers;

import views.Welcome;
import javax.swing.SwingUtilities;

public class Gui {
    public static void main(String[] args) {
        CampusController.initialize();
        SwingUtilities.invokeLater(() -> {
            String error = CampusController.persistenceError();
            if (error != null) {
                javax.swing.JOptionPane.showMessageDialog(null, error, "Database unavailable",
                        javax.swing.JOptionPane.ERROR_MESSAGE);
            }
            new Welcome().setVisible(true);
        });
    }
}
