package views;

import models.CampusDataStore;
import controllers.CampusController;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.ButtonGroup;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

public class AddBookingForm extends JFrame {
    private final JTextField passengerField = UITheme.textField();
    private final JComboBox<CampusDataStore.RouteItem> routeCombo = new JComboBox<>();
    private final JComboBox<CampusDataStore.BusItem> busCombo = new JComboBox<>();
    private final JTextField seatsField = UITheme.textField();
    private final javax.swing.JCheckBox roundTripBox = UITheme.checkBox("Round trip (2x)");
    private final JLabel farePreview = new JLabel("Estimated fare: 0 RWF");
    private final javax.swing.JRadioButton[] roleButtons = {
            UITheme.radioButton("Student (20% discount)"),
            UITheme.radioButton("Lecturer (15% discount)"),
            UITheme.radioButton("Staff (10% discount)"),
            UITheme.radioButton("Visitor / Standard (no discount)")
    };
    private final String[] roles = {"Student", "Lecturer", "Staff", "Visitor / Standard"};

    public AddBookingForm() {
        setTitle("Add Booking");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(760, 680));
        setSize(980, 820);
        getContentPane().setBackground(UITheme.BACKGROUND);
        setLayout(new BorderLayout(18, 18));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(javax.swing.BorderFactory.createEmptyBorder(26, 36, 0, 36));
        header.add(UITheme.title("Book a campus trip"), BorderLayout.WEST);
        add(header, BorderLayout.NORTH);

        for (CampusDataStore.RouteItem route : CampusDataStore.routes) routeCombo.addItem(route);
        UITheme.styleCombo(routeCombo);
        UITheme.styleCombo(busCombo);
        seatsField.setText("1");
        ButtonGroup roleGroup = new ButtonGroup();
        JPanel rolesPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 4));
        rolesPanel.setOpaque(false);
        for (int i = 0; i < roleButtons.length; i++) {
            roleGroup.add(roleButtons[i]);
            rolesPanel.add(roleButtons[i]);
        }
        roleButtons[0].setSelected(true);
        farePreview.setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 22));
        farePreview.setForeground(UITheme.SUCCESS);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(8, 10, 8, 10);
        gc.anchor = GridBagConstraints.WEST;
        gc.fill = GridBagConstraints.HORIZONTAL;
        addRow(form, gc, 0, "Passenger name", passengerField);
        addRow(form, gc, 1, "Route", routeCombo);
        addRow(form, gc, 2, "Bus", busCombo);
        addRow(form, gc, 3, "Seats", seatsField);
        gc.gridy = 4;
        gc.gridx = 0;
        gc.gridwidth = 2;
        form.add(UITheme.label("Passenger role"), gc);
        gc.gridy = 5;
        form.add(rolesPanel, gc);
        gc.gridy = 6;
        form.add(roundTripBox, gc);
        gc.gridy = 7;
        form.add(farePreview, gc);

        JPanel card = UITheme.card();
        card.add(form, BorderLayout.CENTER);
        JScrollPane scroll = new JScrollPane(card);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(UITheme.BACKGROUND);
        add(scroll, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 14, 12));
        actions.setOpaque(false);
        var save = UITheme.button("Confirm Booking");
        var clear = UITheme.secondaryButton("Clear");
        var home = UITheme.secondaryButton("Home");
        save.addActionListener(event -> addBooking());
        clear.addActionListener(event -> clearForm());
        home.addActionListener(event -> goHome());
        actions.add(save);
        actions.add(clear);
        actions.add(home);
        add(actions, BorderLayout.SOUTH);

        routeCombo.addActionListener(event -> {
            refreshCompatibleBuses();
            updateFarePreview();
        });
        busCombo.addActionListener(event -> updateFarePreview());
        seatsField.getDocument().addDocumentListener((SimpleDocumentListener) this::updateFarePreview);
        roundTripBox.addActionListener(event -> updateFarePreview());
        for (var button : roleButtons) button.addActionListener(event -> updateFarePreview());
        refreshCompatibleBuses();
        updateFarePreview();
        setLocationRelativeTo(null);
    }

    private void addRow(JPanel panel, GridBagConstraints gc, int row, String caption, java.awt.Component field) {
        gc.gridy = row;
        gc.gridx = 0;
        gc.gridwidth = 1;
        gc.weightx = 0.35;
        panel.add(UITheme.label(caption), gc);
        gc.gridx = 1;
        gc.weightx = 1;
        panel.add(field, gc);
    }

    private void refreshCompatibleBuses() {
        Object previous = busCombo.getSelectedItem();
        CampusDataStore.RouteItem route = (CampusDataStore.RouteItem) routeCombo.getSelectedItem();
        busCombo.removeAllItems();
        for (CampusDataStore.BusItem bus : CampusDataStore.buses) {
            if (route == null || "Unassigned".equals(bus.assignedRoute) || route.summary().equals(bus.assignedRoute)) {
                busCombo.addItem(bus);
            }
        }
        if (previous != null) {
            for (int i = 0; i < busCombo.getItemCount(); i++) {
                if (busCombo.getItemAt(i).plateNumber.equals(((CampusDataStore.BusItem) previous).plateNumber)) {
                    busCombo.setSelectedIndex(i);
                    break;
                }
            }
        }
    }

    private String selectedRole() {
        for (int i = 0; i < roleButtons.length; i++) if (roleButtons[i].isSelected()) return roles[i];
        return roles[3];
    }

    private int requestedSeats() {
        try {
            return Integer.parseInt(seatsField.getText().trim());
        } catch (NumberFormatException exception) {
            return -1;
        }
    }

    private void updateFarePreview() {
        CampusDataStore.RouteItem route = (CampusDataStore.RouteItem) routeCombo.getSelectedItem();
        int seats = requestedSeats();
        if (route == null || seats <= 0) {
            farePreview.setText("Estimated fare: —");
            return;
        }
        double total = route.baseFare * seats * CampusDataStore.discountMultiplier(selectedRole())
                * (roundTripBox.isSelected() ? 2 : 1);
        farePreview.setText(String.format("Estimated fare: %,.0f RWF", total));
    }

    private void addBooking() {
        String passenger = passengerField.getText().trim();
        CampusDataStore.RouteItem route = (CampusDataStore.RouteItem) routeCombo.getSelectedItem();
        CampusDataStore.BusItem bus = (CampusDataStore.BusItem) busCombo.getSelectedItem();
        int seats = requestedSeats();
        if (passenger.isEmpty()) {
            UITheme.showError(this, "Enter the passenger's name.");
            return;
        }
        if (route == null || bus == null) {
            UITheme.showError(this, "Add a route and a compatible bus before booking.");
            return;
        }
        if (seats <= 0) {
            UITheme.showError(this, "Seat count must be a positive whole number.");
            return;
        }
        int available = bus.capacity - CampusDataStore.seatsBooked(bus.plateNumber, route.summary());
        if (seats > available) {
            UITheme.showError(this, "Only " + available + " seat(s) remain on " + bus.plateNumber + " for this route.");
            return;
        }
        double fare = route.baseFare * seats * CampusDataStore.discountMultiplier(selectedRole())
                * (roundTripBox.isSelected() ? 2 : 1);
        CampusController.addBooking(new CampusDataStore.BookingItem(passenger, selectedRole(), route.summary(),
                bus.plateNumber, seats, roundTripBox.isSelected(), fare));
        UITheme.showMessage(this, "Booking saved. Total fare: " + String.format("%,.0f RWF", fare), "Booking confirmed");
        clearFields();
    }

    private void clearFields() {
        passengerField.setText("");
        seatsField.setText("1");
        roundTripBox.setSelected(false);
        roleButtons[0].setSelected(true);
        passengerField.requestFocus();
        updateFarePreview();
    }

    private void clearForm() {
        boolean defaultRole = roleButtons[0].isSelected();
        if (passengerField.getText().isBlank() && "1".equals(seatsField.getText()) && !roundTripBox.isSelected()
                && defaultRole && routeCombo.getSelectedIndex() == 0 && busCombo.getSelectedIndex() == 0) return;
        if (UITheme.showConfirm(this, "Clear all entered booking details?")) clearFields();
    }

    private void goHome() {
        new Welcome().setVisible(true);
        dispose();
    }

    @FunctionalInterface
    private interface SimpleDocumentListener extends javax.swing.event.DocumentListener {
        void changed();
        @Override default void insertUpdate(javax.swing.event.DocumentEvent event) { changed(); }
        @Override default void removeUpdate(javax.swing.event.DocumentEvent event) { changed(); }
        @Override default void changedUpdate(javax.swing.event.DocumentEvent event) { changed(); }
    }

    public static void main(String[] args) {
        CampusController.initialize();
        SwingUtilities.invokeLater(() -> new AddBookingForm().setVisible(true));
    }
}
