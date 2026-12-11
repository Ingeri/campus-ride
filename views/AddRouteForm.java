package views;

import models.CampusDataStore;
import controllers.CampusController;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

public class AddRouteForm extends JFrame {
    private final JTextField fromField = UITheme.textField();
    private final JTextField toField = UITheme.textField();
    private final JTextField fareField = UITheme.textField();
    private final JComboBox<Object> busCombo = new JComboBox<>();
    private final JComboBox<Object> existingRouteCombo = new JComboBox<>();

    public AddRouteForm() {
        setTitle("Add Route");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(1200, 900));
        setSize(1280, 960);
        getContentPane().setBackground(UITheme.BACKGROUND);
        setLayout(new BorderLayout(18, 18));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(javax.swing.BorderFactory.createEmptyBorder(28, 36, 0, 36));
        header.add(UITheme.title("Add a campus route"), BorderLayout.WEST);
        add(header, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(10, 10, 10, 10);
        gc.anchor = GridBagConstraints.WEST;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.weightx = 0;
        addRow(form, gc, 0, "Starting point", fromField);
        addRow(form, gc, 1, "Destination", toField);
        addRow(form, gc, 2, "Base fare (RWF)", fareField);
        busCombo.addItem("Unassigned");
        for (CampusDataStore.BusItem bus : CampusDataStore.buses) busCombo.addItem(bus);
        UITheme.styleCombo(busCombo);
        addRow(form, gc, 3, "Assign bus (optional)", busCombo);
        existingRouteCombo.addItem("Choose an existing route");
        for (CampusDataStore.RouteItem route : CampusDataStore.routes) existingRouteCombo.addItem(route);
        UITheme.styleCombo(existingRouteCombo);
        addRow(form, gc, 4, "Change existing assignment", existingRouteCombo);
        fareField.setText("300");

        JPanel card = UITheme.card();
        card.add(form, BorderLayout.CENTER);
        JScrollPane scroll = new JScrollPane(card);
        scroll.setBorder(null);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getViewport().setBackground(UITheme.BACKGROUND);
        add(scroll, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 14, 14));
        actions.setOpaque(false);
        var save = UITheme.button("Add Route");
        var assign = UITheme.button("Assign Route");
        assign.setToolTipText("Apply route assignment");
        var clear = UITheme.secondaryButton("Clear");
        var home = UITheme.secondaryButton("Home");
        save.addActionListener(event -> addRoute());
        assign.addActionListener(event -> assignExistingRoute());
        clear.addActionListener(event -> clearForm());
        home.addActionListener(event -> goHome());
        actions.add(save);
        actions.add(assign);
        actions.add(clear);
        actions.add(home);
        add(actions, BorderLayout.SOUTH);
        setLocationRelativeTo(null);
    }

    private void addRow(JPanel panel, GridBagConstraints gc, int row, String caption, java.awt.Component field) {
        gc.gridy = row;
        gc.gridx = 0;
        gc.weightx = 0.35;
        panel.add(UITheme.label(caption), gc);
        gc.gridx = 1;
        gc.weightx = 1;
        panel.add(field, gc);
    }

    private void addRoute() {
        String from = fromField.getText().trim();
        String to = toField.getText().trim();
        if (from.isEmpty() || to.isEmpty()) {
            UITheme.showError(this, "Enter both a starting point and destination.");
            return;
        }
        double fare;
        try {
            fare = Double.parseDouble(fareField.getText().trim());
            if (!Double.isFinite(fare) || fare <= 0) throw new NumberFormatException();
        } catch (NumberFormatException exception) {
            UITheme.showError(this, "Base fare must be a positive number.");
            return;
        }
        CampusDataStore.RouteItem route = new CampusDataStore.RouteItem(from, to, fare);
        if (CampusDataStore.findRoute(route.summary()) != null) {
            UITheme.showError(this, "That route already exists.");
            return;
        }
        Object selected = busCombo.getSelectedItem();
        CampusDataStore.BusItem assignedBus = selected instanceof CampusDataStore.BusItem bus ? bus : null;
        if (!CampusController.addRoute(route, assignedBus)) {
            showControllerError("The route could not be saved.");
            return;
        }
        String assigned = assignedBus == null ? "Unassigned" : assignedBus.plateNumber;
        UITheme.showMessage(this, "Added " + route + ". Assigned bus: " + assigned + ".", "Route added");
        clearFields();
    }

    private void assignExistingRoute() {
        Object selectedRoute = existingRouteCombo.getSelectedItem();
        if (!(selectedRoute instanceof CampusDataStore.RouteItem route)) {
            UITheme.showError(this, "Choose an existing route first.");
            return;
        }
        Object selectedBus = busCombo.getSelectedItem();
        CampusDataStore.BusItem assignedBus = selectedBus instanceof CampusDataStore.BusItem bus ? bus : null;
        if (!CampusController.assignBus(route, assignedBus)) {
            showControllerError("The route assignment could not be saved.");
            return;
        }
        String assigned = assignedBus == null ? "Unassigned" : assignedBus.plateNumber;
        UITheme.showMessage(this, route.summary() + " is now assigned to " + assigned + ".", "Assignment updated");
        existingRouteCombo.setSelectedIndex(0);
    }

    private void clearFields() {
        fromField.setText("");
        toField.setText("");
        fareField.setText("300");
        busCombo.setSelectedIndex(0);
        existingRouteCombo.setSelectedIndex(0);
        fromField.requestFocus();
    }

    private void clearForm() {
        if (fromField.getText().isBlank() && toField.getText().isBlank() && "300".equals(fareField.getText())
                && busCombo.getSelectedIndex() == 0 && existingRouteCombo.getSelectedIndex() == 0) return;
        if (UITheme.showConfirm(this, "Clear all entered route details?")) clearFields();
    }

    private void goHome() {
        WindowNavigation.open(this, new Welcome());
    }

    private void showControllerError(String fallback) {
        String error = CampusController.persistenceError();
        UITheme.showError(this, error == null ? fallback : error);
    }

    public static void main(String[] args) {
        CampusController.initialize();
        SwingUtilities.invokeLater(() -> new AddRouteForm().setVisible(true));
    }
}
