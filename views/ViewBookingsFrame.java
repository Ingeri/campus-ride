package views;

import models.CampusDataStore;
import controllers.CampusController;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.regex.Pattern;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

public class ViewBookingsFrame extends JFrame {
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"Passenger", "Role", "Route", "Departure", "Bus return time", "Bus", "Seats", "Trip Type", "Total Fare (RWF)"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(model);
    private final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(model);
    private final JTextField search = UITheme.textField();
    private final JComboBox<String> category = new JComboBox<>(new String[]{
            "All fields", "Passenger", "Role", "Route", "Departure", "Bus return time", "Bus", "Trip type"});

    public ViewBookingsFrame() {
        setTitle("View Bookings");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(1200, 900));
        setSize(1280, 960);
        getContentPane().setBackground(UITheme.BACKGROUND);
        setLayout(new BorderLayout(18, 18));
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(javax.swing.BorderFactory.createEmptyBorder(24, 30, 0, 30));
        header.add(UITheme.title("Passenger bookings"), BorderLayout.WEST);
        add(header, BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(12, 12));
        content.setOpaque(false);
        content.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 30, 0, 30));
        JPanel filters = new JPanel(new BorderLayout(12, 8));
        filters.setOpaque(false);
        category.setPreferredSize(new Dimension(190, 46));
        UITheme.styleCombo(category);
        filters.add(search, BorderLayout.CENTER);
        filters.add(category, BorderLayout.EAST);
        content.add(filters, BorderLayout.NORTH);
        table.setRowSorter(sorter);
        UITheme.styleTable(table);
        JPanel card = UITheme.card();
        card.add(new JScrollPane(table), BorderLayout.CENTER);
        content.add(card, BorderLayout.CENTER);
        add(content, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 12));
        actions.setOpaque(false);
        var edit = UITheme.button("Edit");
        edit.setToolTipText("Update booking");
        var delete = UITheme.dangerButton("Delete");
        var home = UITheme.secondaryButton("Home");
        edit.addActionListener(event -> editBooking());
        delete.addActionListener(event -> deleteBooking());
        home.addActionListener(event -> goHome());
        actions.add(edit);
        actions.add(delete);
        actions.add(home);
        add(actions, BorderLayout.SOUTH);
        search.getDocument().addDocumentListener(new FilterListener(this::applyFilter));
        category.addActionListener(event -> applyFilter());
        refreshTable();
        setLocationRelativeTo(null);
    }

    private void refreshTable() {
        model.setRowCount(0);
        for (CampusDataStore.BookingItem booking : CampusDataStore.bookings) {
            model.addRow(new Object[]{booking.passengerName, booking.passengerRole, booking.routeSummary,
                    booking.trip == null ? "" : booking.trip.departureTime.toString(),
                    busReturnTime(booking),
                    booking.busPlate, booking.seats,
                    booking.roundTrip ? "Round Trip" : "One-Way",
                    (int) booking.totalFare});
        }
        applyFilter();
    }

    private void applyFilter() {
        String text = search.getText().trim();
        if (text.isEmpty()) {
            sorter.setRowFilter(null);
            return;
        }
        int selected = category.getSelectedIndex();
        int column = switch (selected) {
            case 1 -> 0; case 2 -> 1; case 3 -> 2; case 4 -> 3;
            case 5 -> 4; case 6 -> 5; case 7 -> 7; default -> 0;
        };
        sorter.setRowFilter(RowFilter.regexFilter("(?i)" + Pattern.quote(text),
                selected == 0 ? new int[]{0, 1, 2, 3, 4, 5, 6, 7, 8} : new int[]{column}));
    }

    private CampusDataStore.BookingItem selectedBooking() {
        int row = table.getSelectedRow();
        return row < 0 ? null : CampusDataStore.bookings.get(table.convertRowIndexToModel(row));
    }

    private void editBooking() {
        CampusDataStore.BookingItem booking = selectedBooking();
        if (booking == null) {
            UITheme.showError(this, "Select a booking to update.");
            return;
        }
        JTextField passenger = UITheme.textField();
        passenger.setText(booking.passengerName);
        JComboBox<String> role = new JComboBox<>(new String[]{
                "Student", "Lecturer", "Staff", "Visitor / Standard"});
        role.setSelectedItem(booking.passengerRole);
        UITheme.styleCombo(role);
        JComboBox<CampusDataStore.TripItem> trip = new JComboBox<>();
        for (CampusDataStore.TripItem item : CampusDataStore.tripGroups()) {
            if ("SCHEDULED".equals(item.status) || "BOARDING".equals(item.status)
                    || booking.trip != null && item.groupId.equals(booking.trip.groupId)) trip.addItem(item);
        }
        selectGroup(trip, booking.trip);
        UITheme.styleCombo(trip);
        JComboBox<CampusDataStore.TripItem> returnTrip = new JComboBox<>();
        UITheme.styleCombo(returnTrip);
        javax.swing.JLabel returnInfo = UITheme.label("");
        javax.swing.JLabel returnInfoLabel = UITheme.label("Return details");
        javax.swing.JLabel legacyReturnLabel = UITheme.label("Existing return departure");
        JTextField seats = UITheme.textField();
        seats.setText(String.valueOf(booking.seats));
        javax.swing.JCheckBox roundTrip = UITheme.checkBox("Round trip");
        roundTrip.setSelected(booking.roundTrip);
        boolean hasLegacyReturn = booking.returnTrip != null;
        Runnable refreshReturns = () -> {
            CampusDataStore.TripItem outbound = (CampusDataStore.TripItem) trip.getSelectedItem();
            boolean sameBusReturn = outbound != null
                    && CampusDataStore.TripItem.RETURN.equals(outbound.tripType);
            boolean preserveLegacyReturn = hasLegacyReturn && sameGroup(booking.trip, outbound)
                    && !sameBusReturn;
            roundTrip.setEnabled(sameBusReturn || preserveLegacyReturn);
            if (!roundTrip.isEnabled()) roundTrip.setSelected(false);
            boolean showLegacyReturn = roundTrip.isSelected() && preserveLegacyReturn;
            returnTrip.setVisible(showLegacyReturn);
            legacyReturnLabel.setVisible(showLegacyReturn);
            returnInfo.setVisible(roundTrip.isSelected());
            returnInfoLabel.setVisible(roundTrip.isSelected());
            if (roundTrip.isSelected() && sameBusReturn) {
                returnInfo.setText("Same bus returns at "
                        + outbound.returnTime.format(java.time.format.DateTimeFormatter.ofPattern("EEE, dd MMM yyyy 'at' HH:mm")));
            } else if (showLegacyReturn) {
                returnInfo.setText("Existing reverse-route departure");
            } else {
                returnInfo.setText("");
            }
            Object previous = returnTrip.getSelectedItem();
            returnTrip.removeAllItems();
            if (showLegacyReturn && outbound != null) {
                for (var option : CampusDataStore.possibleReturnTrips(outbound)) returnTrip.addItem(option);
                boolean containsExistingReturn = booking.returnTrip != null;
                for (int i = 0; containsExistingReturn && i < returnTrip.getItemCount(); i++) {
                    if (returnTrip.getItemAt(i).groupId.equals(booking.returnTrip.groupId)) {
                        containsExistingReturn = false;
                    }
                }
                if (containsExistingReturn) {
                    returnTrip.addItem(booking.returnTrip);
                }
                if (previous instanceof CampusDataStore.TripItem old) {
                    for (int i = 0; i < returnTrip.getItemCount(); i++) {
                        if (returnTrip.getItemAt(i).groupId.equals(old.groupId)) returnTrip.setSelectedIndex(i);
                    }
                }
            }
            returnTrip.setEnabled(showLegacyReturn);
        };
        trip.addActionListener(event -> refreshReturns.run());
        roundTrip.addActionListener(event -> refreshReturns.run());
        refreshReturns.run();
        if (booking.returnTrip != null) selectGroup(returnTrip, booking.returnTrip);
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(7, 7, 7, 7);
        gc.fill = GridBagConstraints.HORIZONTAL;
        addDialogRow(form, gc, 0, "Passenger", passenger);
        addDialogRow(form, gc, 1, "Role", role);
        addDialogRow(form, gc, 2, "Departure", trip);
        gc.gridy = 3;
        gc.gridx = 0;
        form.add(returnInfoLabel, gc);
        gc.gridx = 1;
        form.add(returnInfo, gc);
        gc.gridy = 4;
        gc.gridx = 0;
        form.add(legacyReturnLabel, gc);
        gc.gridx = 1;
        form.add(returnTrip, gc);
        addDialogRow(form, gc, 5, "Seats", seats);
        gc.gridy = 6;
        gc.gridx = 1;
        form.add(roundTrip, gc);
        int choice = javax.swing.JOptionPane.showConfirmDialog(this, form, "Edit booking",
                javax.swing.JOptionPane.OK_CANCEL_OPTION, javax.swing.JOptionPane.PLAIN_MESSAGE);
        if (choice != javax.swing.JOptionPane.OK_OPTION) return;
        CampusDataStore.TripItem selectedTrip = (CampusDataStore.TripItem) trip.getSelectedItem();
        CampusDataStore.TripItem selectedReturn = roundTrip.isSelected()
                && !CampusDataStore.TripItem.RETURN.equals(selectedTrip == null ? null : selectedTrip.tripType)
                ? (CampusDataStore.TripItem) returnTrip.getSelectedItem() : null;
        int seatCount;
        try {
            seatCount = Integer.parseInt(seats.getText().trim());
            if (passenger.getText().trim().isEmpty() || selectedTrip == null || seatCount <= 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException exception) {
            UITheme.showError(this, "Enter a passenger, departure, and positive whole-number seat count.");
            return;
        }
        int available = CampusDataStore.remainingSeats(selectedTrip)
                + (sameGroup(booking.trip, selectedTrip) || sameGroup(booking.returnTrip, selectedTrip)
                ? booking.seats : 0);
        if (seatCount > available) {
            UITheme.showError(this, "Only " + available + " seat(s) remain on the selected departure.");
            return;
        }
        int largestOutbound = CampusDataStore.largestAvailableBusCapacity(selectedTrip)
                + (sameGroup(booking.trip, selectedTrip) ? booking.seats : 0);
        if (seatCount > largestOutbound) {
            UITheme.showError(this, "The booking must fit on one bus. Choose fewer seats or another trip.");
            return;
        }
        if (roundTrip.isSelected() && selectedReturn == null
                && !CampusDataStore.TripItem.RETURN.equals(selectedTrip.tripType)) {
            UITheme.showError(this, "Choose a trip scheduled to return on the same bus.");
            return;
        }
        int returnAvailable = selectedReturn == null ? Integer.MAX_VALUE : CampusDataStore.remainingSeats(selectedReturn)
                + (sameGroup(booking.returnTrip, selectedReturn) || sameGroup(booking.trip, selectedReturn)
                ? booking.seats : 0);
        if (seatCount > returnAvailable) {
            UITheme.showError(this, "The return trip does not have enough seats remaining.");
            return;
        }
        if (selectedReturn != null && seatCount > CampusDataStore.largestAvailableBusCapacity(selectedReturn)
                + (sameGroup(booking.returnTrip, selectedReturn) ? booking.seats : 0)) {
            UITheme.showError(this, "The return booking must fit on one bus. Choose fewer seats or another return trip.");
            return;
        }
        if (!CampusController.updateBooking(booking, passenger.getText().trim(), (String) role.getSelectedItem(),
                selectedTrip, selectedReturn, seatCount, roundTrip.isSelected())) {
            showControllerError("The selected trip is no longer accepting bookings.");
            return;
        }
        refreshTable();
    }

    private void deleteBooking() {
        CampusDataStore.BookingItem booking = selectedBooking();
        if (booking == null) {
            UITheme.showError(this, "Select a booking to delete.");
            return;
        }
        if (!UITheme.showConfirm(this, "Delete the booking for " + booking.passengerName + "?")) return;
        if (!CampusController.deleteBooking(booking)) {
            showControllerError("The booking could not be deleted.");
            return;
        }
        refreshTable();
    }

    private void addDialogRow(JPanel panel, GridBagConstraints gc, int row, String label, java.awt.Component field) {
        gc.gridy = row;
        gc.gridx = 0;
        panel.add(UITheme.label(label), gc);
        gc.gridx = 1;
        panel.add(field, gc);
    }

    private static boolean sameGroup(CampusDataStore.TripItem first, CampusDataStore.TripItem second) {
        return first != null && second != null && first.groupId.equals(second.groupId);
    }

    private static String busReturnTime(CampusDataStore.BookingItem booking) {
        if (booking.returnTrip != null) return booking.returnTrip.departureTime.toString();
        if (booking.trip != null && CampusDataStore.TripItem.RETURN.equals(booking.trip.tripType)) {
            return booking.trip.returnTime.toString();
        }
        return "—";
    }

    private static void selectGroup(JComboBox<CampusDataStore.TripItem> combo,
                                    CampusDataStore.TripItem assignment) {
        if (assignment == null) return;
        for (int i = 0; i < combo.getItemCount(); i++) {
            if (combo.getItemAt(i).groupId.equals(assignment.groupId)) {
                combo.setSelectedIndex(i);
                return;
            }
        }
    }

    private void goHome() {
        WindowNavigation.open(this, new Welcome());
    }

    private void showControllerError(String fallback) {
        String error = CampusController.persistenceError();
        UITheme.showError(this, error == null ? fallback : error);
    }

    @FunctionalInterface
    private interface ChangeAction { void changed(); }
    private static final class FilterListener implements javax.swing.event.DocumentListener {
        private final ChangeAction action;
        private FilterListener(ChangeAction action) { this.action = action; }
        @Override public void insertUpdate(javax.swing.event.DocumentEvent event) { action.changed(); }
        @Override public void removeUpdate(javax.swing.event.DocumentEvent event) { action.changed(); }
        @Override public void changedUpdate(javax.swing.event.DocumentEvent event) { action.changed(); }
    }

    public static void main(String[] args) {
        CampusController.initialize();
        SwingUtilities.invokeLater(() -> new ViewBookingsFrame().setVisible(true));
    }
}
