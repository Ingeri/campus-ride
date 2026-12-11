package views;

import models.CampusDataStore;
import controllers.CampusController;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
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
    private final JComboBox<CampusDataStore.TripItem> tripCombo = new JComboBox<>();
    private final JComboBox<CampusDataStore.TripItem> returnTripCombo = new JComboBox<>();
    private final JLabel returnTripLabel = UITheme.label("Return departure");
    private final JTextField seatsField = UITheme.textField();
    private final javax.swing.JCheckBox roundTripBox = UITheme.checkBox("Round trip");
    private final JLabel farePreview = new JLabel("Estimated fare: 0 RWF");
    private final JLabel tripInfo = new JLabel("Choose a trip; the app will assign a bus with enough seats.");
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
        setMinimumSize(new Dimension(1200, 900));
        setSize(1280, 960);
        getContentPane().setBackground(UITheme.BACKGROUND);
        setLayout(new BorderLayout(18, 18));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(javax.swing.BorderFactory.createEmptyBorder(26, 36, 0, 36));
        header.add(UITheme.title("Book a campus trip"), BorderLayout.WEST);
        add(header, BorderLayout.NORTH);

        for (CampusDataStore.TripItem trip : CampusDataStore.tripGroups()) {
            if (("SCHEDULED".equals(trip.status) || "BOARDING".equals(trip.status))
                    && trip.departureTime.isAfter(java.time.LocalDateTime.now())
                    && CampusDataStore.remainingSeats(trip) > 0) tripCombo.addItem(trip);
        }
        UITheme.styleCombo(tripCombo);
        UITheme.styleCombo(returnTripCombo);
        returnTripCombo.setEnabled(false);
        seatsField.setText("1");
        ButtonGroup roleGroup = new ButtonGroup();
        JPanel rolesPanel = new JPanel(new GridLayout(2, 2, 18, 14));
        rolesPanel.setOpaque(false);
        for (var roleButton : roleButtons) roleButton.setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 32));
        for (int i = 0; i < roleButtons.length; i++) {
            roleGroup.add(roleButtons[i]);
            rolesPanel.add(roleButtons[i]);
        }
        roleButtons[0].setSelected(true);
        farePreview.setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 28));
        farePreview.setForeground(UITheme.SUCCESS);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(8, 10, 8, 10);
        gc.anchor = GridBagConstraints.WEST;
        gc.fill = GridBagConstraints.HORIZONTAL;
        addRow(form, gc, 0, "Passenger name", passengerField);
        addRow(form, gc, 1, "Available departure", tripCombo);
        addRow(form, gc, 2, "Trip details", tripInfo);
        gc.gridy = 3;
        gc.gridx = 0;
        gc.weightx = 0.35;
        form.add(returnTripLabel, gc);
        gc.gridx = 1;
        gc.weightx = 1;
        form.add(returnTripCombo, gc);
        returnTripLabel.setVisible(false);
        returnTripCombo.setVisible(false);
        addRow(form, gc, 4, "Seats", seatsField);
        gc.gridy = 5;
        gc.gridx = 0;
        gc.gridwidth = 2;
        form.add(UITheme.label("Passenger role"), gc);
        gc.gridy = 6;
        form.add(rolesPanel, gc);
        gc.gridy = 7;
        form.add(roundTripBox, gc);
        gc.gridy = 8;
        form.add(farePreview, gc);

        JPanel card = UITheme.card();
        card.add(form, BorderLayout.CENTER);
        JScrollPane scroll = new JScrollPane(card);
        scroll.setBorder(null);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getViewport().setBackground(UITheme.BACKGROUND);
        add(scroll, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 14, 12));
        actions.setOpaque(false);
        var save = UITheme.button("Book Trip");
        save.setToolTipText("Confirm booking");
        var clear = UITheme.secondaryButton("Clear");
        var home = UITheme.secondaryButton("Home");
        save.addActionListener(event -> addBooking());
        clear.addActionListener(event -> clearForm());
        home.addActionListener(event -> goHome());
        actions.add(save);
        actions.add(clear);
        actions.add(home);
        add(actions, BorderLayout.SOUTH);

        tripCombo.addActionListener(event -> { updateReturnTrips(); updateFarePreview(); });
        returnTripCombo.addActionListener(event -> updateFarePreview());
        seatsField.getDocument().addDocumentListener((SimpleDocumentListener) this::updateFarePreview);
        roundTripBox.addActionListener(event -> { updateReturnTrips(); updateFarePreview(); });
        for (var button : roleButtons) button.addActionListener(event -> updateFarePreview());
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
        CampusDataStore.TripItem trip = (CampusDataStore.TripItem) tripCombo.getSelectedItem();
        CampusDataStore.TripItem returnTrip = roundTripBox.isSelected()
                ? (CampusDataStore.TripItem) returnTripCombo.getSelectedItem() : null;
        int seats = requestedSeats();
        if (trip == null || seats <= 0) {
            tripInfo.setText("Choose a scheduled departure to see availability.");
            farePreview.setText("Estimated fare: —");
            return;
        }
        int remaining = CampusDataStore.remainingSeats(trip);
        CampusDataStore.RouteItem route = CampusDataStore.findRoute(trip.routeSummary);
        int busCount = CampusDataStore.assignedBuses(trip).size();
        String info = busCount + (busCount == 1 ? " bus" : " buses") + " on this trip · "
                + trip.departureTime.format(java.time.format.DateTimeFormatter.ofPattern("EEE, dd MMM yyyy 'at' HH:mm"))
                + " · " + remaining + " seat(s) across the trip · up to "
                + CampusDataStore.largestAvailableBusCapacity(trip) + " on one bus (assigned automatically)";
        if (returnTrip != null) info += " | Return: " + returnTrip.departureTime.format(
                java.time.format.DateTimeFormatter.ofPattern("dd MMM HH:mm")) + " · "
                + CampusDataStore.remainingSeats(returnTrip) + " seats left";
        tripInfo.setText(info);
        if (route == null || roundTripBox.isSelected() && returnTrip == null) {
            farePreview.setText(roundTripBox.isSelected() ? "Choose a return departure" : "Estimated fare: —");
            return;
        }
        double total = CampusDataStore.bookingFare(trip, returnTrip, seats, selectedRole());
        farePreview.setText(String.format("Estimated fare: %,.0f RWF", total));
    }

    private void addBooking() {
        String passenger = passengerField.getText().trim();
        CampusDataStore.TripItem trip = (CampusDataStore.TripItem) tripCombo.getSelectedItem();
        int seats = requestedSeats();
        if (passenger.isEmpty()) {
            UITheme.showError(this, "Enter the passenger's name.");
            return;
        }
        if (trip == null) {
            UITheme.showError(this, "Schedule a future trip with at least one active bus and driver before taking bookings.");
            return;
        }
        if (seats <= 0) {
            UITheme.showError(this, "Seat count must be a positive whole number.");
            return;
        }
        int available = CampusDataStore.remainingSeats(trip);
        if (seats > available) {
            UITheme.showError(this, "Only " + available + " seat(s) remain for this departure.");
            return;
        }
        int maxOnOneBus = CampusDataStore.largestAvailableBusCapacity(trip);
        if (seats > maxOnOneBus) {
            UITheme.showError(this, "One booking must fit on one bus. The largest available bus has "
                    + maxOnOneBus + " seat(s) free.");
            return;
        }
        CampusDataStore.TripItem returnTrip = roundTripBox.isSelected()
                ? (CampusDataStore.TripItem) returnTripCombo.getSelectedItem() : null;
        if (roundTripBox.isSelected() && returnTrip == null) {
            UITheme.showError(this, "Choose a scheduled return departure. Add a reverse route and trip if none are listed.");
            return;
        }
        if (returnTrip != null && seats > CampusDataStore.remainingSeats(returnTrip)) {
            UITheme.showError(this, "The return departure does not have enough seats remaining.");
            return;
        }
        if (returnTrip != null && seats > CampusDataStore.largestAvailableBusCapacity(returnTrip)) {
            UITheme.showError(this, "The return booking must fit on one bus. Choose fewer seats or another return trip.");
            return;
        }
        CampusDataStore.RouteItem route = CampusDataStore.findRoute(trip.routeSummary);
        if (route == null) { UITheme.showError(this, "The selected route is unavailable."); return; }
        double fare = CampusDataStore.bookingFare(trip, returnTrip, seats, selectedRole());
        CampusDataStore.BookingItem booking = new CampusDataStore.BookingItem(passenger, selectedRole(), trip.routeSummary,
                trip.busPlate, seats, roundTripBox.isSelected(), fare);
        booking.trip = trip;
        booking.returnTrip = returnTrip;
        if (!CampusController.addBooking(booking)) {
            String error = CampusController.persistenceError();
            UITheme.showError(this, error == null
                    ? "The trip no longer has enough available seats or is no longer accepting bookings." : error);
            return;
        }
        UITheme.showMessage(this, "Booking saved. Total fare: " + String.format("%,.0f RWF", fare), "Booking confirmed");
        clearFields();
    }

    private void clearFields() {
        passengerField.setText("");
        seatsField.setText("1");
        roundTripBox.setSelected(false);
        updateReturnTrips();
        roleButtons[0].setSelected(true);
        passengerField.requestFocus();
        updateFarePreview();
    }

    private void updateReturnTrips() {
        boolean visible = roundTripBox.isSelected();
        returnTripLabel.setVisible(visible);
        returnTripCombo.setVisible(visible);
        returnTripCombo.setEnabled(visible);
        CampusDataStore.TripItem outbound = (CampusDataStore.TripItem) tripCombo.getSelectedItem();
        Object previous = returnTripCombo.getSelectedItem();
        returnTripCombo.removeAllItems();
        if (visible && outbound != null) {
            for (CampusDataStore.TripItem option : CampusDataStore.possibleReturnTrips(outbound)) returnTripCombo.addItem(option);
            if (previous instanceof CampusDataStore.TripItem old) {
                for (int i = 0; i < returnTripCombo.getItemCount(); i++) {
                    if (returnTripCombo.getItemAt(i) == old) returnTripCombo.setSelectedIndex(i);
                }
            }
        }
        revalidate();
        repaint();
    }

    private void clearForm() {
        boolean defaultRole = roleButtons[0].isSelected();
        if (passengerField.getText().isBlank() && "1".equals(seatsField.getText()) && !roundTripBox.isSelected()
                && defaultRole && tripCombo.getSelectedIndex() == 0) return;
        if (UITheme.showConfirm(this, "Clear all entered booking details?")) clearFields();
    }

    private void goHome() {
        WindowNavigation.open(this, new Welcome());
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
