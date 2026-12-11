package views;

import controllers.CampusController;
import models.CampusDataStore;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;

/** Driver registry and safe active/inactive controls. */
public class DriversFrame extends JFrame {
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"Driver", "License", "Phone", "Assigned bus", "Status"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(model);

    public DriversFrame() {
        setTitle("Drivers");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(1200, 900));
        setSize(1280, 960);
        getContentPane().setBackground(UITheme.BACKGROUND);
        setLayout(new BorderLayout(16, 16));
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(24, 30, 0, 30));
        header.add(UITheme.title("Driver registry"), BorderLayout.WEST);
        add(header, BorderLayout.NORTH);
        table.setRowHeight(34);
        UITheme.styleTable(table);
        JPanel card = UITheme.card();
        card.add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(0, 30, 0, 30));
        body.add(card, BorderLayout.CENTER);
        add(body, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 12));
        actions.setOpaque(false);
        var add = UITheme.button("Add Driver");
        var edit = UITheme.button("Edit Details");
        var toggle = UITheme.secondaryButton("Toggle Status");
        toggle.setToolTipText("Activate or deactivate driver");
        var home = UITheme.secondaryButton("Home");
        add.addActionListener(event -> addDriver());
        edit.addActionListener(event -> editDriver());
        toggle.addActionListener(event -> toggleStatus());
        home.addActionListener(event -> goHome());
        actions.add(add); actions.add(edit); actions.add(toggle); actions.add(home);
        add(actions, BorderLayout.SOUTH);
        refresh();
        setLocationRelativeTo(null);
    }

    private void refresh() {
        model.setRowCount(0);
        for (var driver : CampusDataStore.drivers) {
            String bus = CampusDataStore.buses.stream().filter(item -> item.driverName.equals(driver.fullName))
                    .map(item -> item.plateNumber).findFirst().orElse("Unassigned");
            model.addRow(new Object[]{driver.fullName, driver.licenseNumber,
                    driver.phone == null ? "" : driver.phone, bus, driver.status});
        }
    }

    private CampusDataStore.DriverItem selectedDriver() {
        int row = table.getSelectedRow();
        return row < 0 ? null : CampusDataStore.drivers.get(table.convertRowIndexToModel(row));
    }

    private void addDriver() {
        JTextField name = UITheme.textField();
        JTextField license = UITheme.textField();
        JTextField phone = UITheme.textField();
        JPanel form = new JPanel(new GridLayout(0, 2, 10, 10));
        form.add(UITheme.label("Full name")); form.add(name);
        form.add(UITheme.label("License number")); form.add(license);
        form.add(UITheme.label("Phone (optional)")); form.add(phone);
        int result = JOptionPane.showConfirmDialog(this, form, "Register driver",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) return;
        if (name.getText().isBlank() || license.getText().isBlank()) {
            UITheme.showError(this, "Enter the driver's name and license number.");
            return;
        }
        var driver = new CampusDataStore.DriverItem(name.getText().trim(), license.getText().trim().toUpperCase(),
                phone.getText().trim(), "ACTIVE");
        if (!CampusController.addDriver(driver)) {
            showControllerError("That driver name or license is already registered.");
            return;
        }
        refresh();
    }

    private void editDriver() {
        var driver = selectedDriver();
        if (driver == null) {
            UITheme.showError(this, "Select a driver to edit.");
            return;
        }
        JTextField name = UITheme.textField();
        JTextField license = UITheme.textField();
        JTextField phone = UITheme.textField();
        name.setText(driver.fullName);
        license.setText(driver.licenseNumber);
        phone.setText(driver.phone == null ? "" : driver.phone);
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(8, 8, 8, 8);
        gc.fill = GridBagConstraints.HORIZONTAL;
        addDialogRow(form, gc, 0, "Full name", name);
        addDialogRow(form, gc, 1, "License number", license);
        addDialogRow(form, gc, 2, "Phone (optional)", phone);
        int result = JOptionPane.showConfirmDialog(this, form, "Edit driver details",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) return;
        String updatedName = name.getText().trim();
        String updatedLicense = license.getText().trim().toUpperCase();
        if (updatedName.isEmpty() || updatedLicense.isEmpty()) {
            UITheme.showError(this, "Enter the driver's name and license number.");
            return;
        }
        if (!CampusController.updateDriver(driver, updatedName, updatedLicense, phone.getText().trim())) {
            showControllerError("That driver name or license is already registered.");
            return;
        }
        refresh();
    }

    private void toggleStatus() {
        var driver = selectedDriver();
        if (driver == null) {
            UITheme.showError(this, "Select a driver first.");
            return;
        }
        String next = "ACTIVE".equals(driver.status) ? "INACTIVE" : "ACTIVE";
        if (!CampusController.setDriverStatus(driver, next)) {
            showControllerError("This driver has an upcoming trip. Reschedule it before deactivating the driver.");
            return;
        }
        refresh();
    }

    private void addDialogRow(JPanel panel, GridBagConstraints gc, int row, String label, java.awt.Component field) {
        gc.gridy = row;
        gc.gridx = 0;
        panel.add(UITheme.label(label), gc);
        gc.gridx = 1;
        panel.add(field, gc);
    }

    private void showControllerError(String fallback) {
        String error = CampusController.persistenceError();
        UITheme.showError(this, error == null ? fallback : error);
    }

    private void goHome() { WindowNavigation.open(this, new Welcome()); }
}
