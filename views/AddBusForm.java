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

public class AddBusForm extends JFrame {
    private final JTextField plateField = UITheme.textField();
    private final JComboBox<Object> driverCombo = new JComboBox<>();
    private final JTextField capacityField = UITheme.textField();
    private final JComboBox<Object> routeCombo = new JComboBox<>();

    public AddBusForm() {
        setTitle("Add Bus");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(1200, 900));
        setSize(1280, 960);
        getContentPane().setBackground(UITheme.BACKGROUND);
        setLayout(new BorderLayout(18, 18));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(javax.swing.BorderFactory.createEmptyBorder(28, 36, 0, 36));
        header.add(UITheme.title("Add a bus to the fleet"), BorderLayout.WEST);
        add(header, BorderLayout.NORTH);

        driverCombo.addItem("Unassigned");
        for (CampusDataStore.DriverItem driver : CampusDataStore.drivers) {
            boolean inUse = CampusDataStore.buses.stream().anyMatch(bus -> bus.driverName.equals(driver.fullName));
            if (!inUse && "ACTIVE".equals(driver.status)) driverCombo.addItem(driver);
        }
        UITheme.styleCombo(driverCombo);
        routeCombo.addItem("Unassigned");
        for (CampusDataStore.RouteItem route : CampusDataStore.routes) routeCombo.addItem(route);
        UITheme.styleCombo(routeCombo);
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(10, 10, 10, 10);
        gc.anchor = GridBagConstraints.WEST;
        gc.fill = GridBagConstraints.HORIZONTAL;
        addRow(form, gc, 0, "Plate number", plateField);
        addRow(form, gc, 1, "Assigned driver", driverCombo);
        addRow(form, gc, 2, "Seat capacity", capacityField);
        addRow(form, gc, 3, "Assigned route (optional)", routeCombo);
        JPanel card = UITheme.card();
        card.add(form, BorderLayout.CENTER);
        JScrollPane scroll = new JScrollPane(card);
        scroll.setBorder(null);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getViewport().setBackground(UITheme.BACKGROUND);
        add(scroll, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 14, 14));
        actions.setOpaque(false);
        var save = UITheme.button("Add Bus");
        var clear = UITheme.secondaryButton("Clear");
        var home = UITheme.secondaryButton("Home");
        save.addActionListener(event -> addBus());
        clear.addActionListener(event -> clearForm());
        home.addActionListener(event -> goHome());
        actions.add(save);
        actions.add(clear);
        actions.add(home);
        add(actions, BorderLayout.SOUTH);
        setLocationRelativeTo(null);
    }

    private void addRow(JPanel panel, GridBagConstraints gc, int row, String caption, java.awt.Component field) {
        gc.gridy = row;
        gc.gridx = 0;
        gc.weightx = 0.4;
        panel.add(UITheme.label(caption), gc);
        gc.gridx = 1;
        gc.weightx = 1;
        panel.add(field, gc);
    }

    private void addBus() {
        String plate = plateField.getText().trim().toUpperCase();
        Object selectedDriver = driverCombo.getSelectedItem();
        if (plate.isEmpty()) {
            UITheme.showError(this, "Enter the bus plate number.");
            return;
        }
        if (CampusDataStore.findBus(plate) != null) {
            UITheme.showError(this, "A bus with that plate number already exists.");
            return;
        }
        int capacity;
        try {
            capacity = Integer.parseInt(capacityField.getText().trim());
            if (capacity <= 0) throw new NumberFormatException();
        } catch (NumberFormatException exception) {
            UITheme.showError(this, "Seat capacity must be a positive whole number.");
            return;
        }
        Object selected = routeCombo.getSelectedItem();
        String route = selected instanceof CampusDataStore.RouteItem item ? item.summary() : "Unassigned";
        String driverName = selectedDriver instanceof CampusDataStore.DriverItem driver ? driver.fullName : "Unassigned";
        boolean saved = CampusController.addBus(new CampusDataStore.BusItem(plate, driverName, capacity, route));
        if (!saved) {
            String error = CampusController.persistenceError();
            UITheme.showError(this, error == null ? "That driver is already assigned to another bus." : error);
            return;
        }
        UITheme.showMessage(this, "Bus " + plate + " has been added.", "Bus added");
        clearFields();
    }

    private void clearFields() {
        plateField.setText("");
        driverCombo.setSelectedIndex(driverCombo.getItemCount() == 0 ? -1 : 0);
        capacityField.setText("");
        routeCombo.setSelectedIndex(0);
        plateField.requestFocus();
    }

    private void clearForm() {
        if (plateField.getText().isBlank() && capacityField.getText().isBlank()
                && routeCombo.getSelectedIndex() == 0) return;
        if (UITheme.showConfirm(this, "Clear all entered bus details?")) clearFields();
    }

    private void goHome() {
        WindowNavigation.open(this, new Welcome());
    }
}
