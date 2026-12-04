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
            new Object[]{"Passenger", "Role", "Route", "Bus", "Seats", "Trip Type", "Total Fare (RWF)"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(model);
    private final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(model);
    private final JTextField search = UITheme.textField();
    private final JComboBox<String> category = new JComboBox<>(new String[]{
            "All fields", "Passenger", "Role", "Route", "Bus", "Trip type"});

    public ViewBookingsFrame() {
        setTitle("View Bookings");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(820, 560));
        setSize(1200, 760);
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
        var edit = UITheme.button("Update / Edit");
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
                    booking.busPlate, booking.seats, booking.roundTrip ? "Round Trip" : "One-Way",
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
        sorter.setRowFilter(RowFilter.regexFilter("(?i)" + Pattern.quote(text),
                selected == 0 ? new int[]{0, 1, 2, 3, 4, 5, 6} :
                        new int[]{selected == 5 ? 5 : selected - 1}));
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
        JComboBox<CampusDataStore.RouteItem> route = new JComboBox<>();
        for (CampusDataStore.RouteItem item : CampusDataStore.routes) route.addItem(item);
        route.setSelectedItem(CampusDataStore.findRoute(booking.routeSummary));
        UITheme.styleCombo(route);
        JComboBox<CampusDataStore.BusItem> bus = new JComboBox<>();
        for (CampusDataStore.BusItem item : CampusDataStore.buses) bus.addItem(item);
        bus.setSelectedItem(CampusDataStore.findBus(booking.busPlate));
        UITheme.styleCombo(bus);
        JTextField seats = UITheme.textField();
        seats.setText(String.valueOf(booking.seats));
        javax.swing.JCheckBox roundTrip = UITheme.checkBox("Round trip");
        roundTrip.setSelected(booking.roundTrip);
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(7, 7, 7, 7);
        gc.fill = GridBagConstraints.HORIZONTAL;
        addDialogRow(form, gc, 0, "Passenger", passenger);
        addDialogRow(form, gc, 1, "Role", role);
        addDialogRow(form, gc, 2, "Route", route);
        addDialogRow(form, gc, 3, "Bus", bus);
        addDialogRow(form, gc, 4, "Seats", seats);
        gc.gridy = 5;
        gc.gridx = 1;
        form.add(roundTrip, gc);
        int choice = javax.swing.JOptionPane.showConfirmDialog(this, form, "Edit booking",
                javax.swing.JOptionPane.OK_CANCEL_OPTION, javax.swing.JOptionPane.PLAIN_MESSAGE);
        if (choice != javax.swing.JOptionPane.OK_OPTION) return;
        CampusDataStore.RouteItem selectedRoute = (CampusDataStore.RouteItem) route.getSelectedItem();
        CampusDataStore.BusItem selectedBus = (CampusDataStore.BusItem) bus.getSelectedItem();
        int seatCount;
        try {
            seatCount = Integer.parseInt(seats.getText().trim());
            if (passenger.getText().trim().isEmpty() || selectedRoute == null || selectedBus == null || seatCount <= 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException exception) {
            UITheme.showError(this, "Enter a passenger, route, bus, and positive whole-number seat count.");
            return;
        }
        if (!"Unassigned".equals(selectedBus.assignedRoute)
                && !selectedRoute.summary().equals(selectedBus.assignedRoute)) {
            UITheme.showError(this, "The selected bus is assigned to a different route.");
            return;
        }
        int available = selectedBus.capacity
                - CampusDataStore.seatsBooked(selectedBus.plateNumber, selectedRoute.summary())
                + (booking.busPlate.equals(selectedBus.plateNumber)
                && booking.routeSummary.equals(selectedRoute.summary()) ? booking.seats : 0);
        if (seatCount > available) {
            UITheme.showError(this, "Only " + available + " seat(s) remain on the selected bus for this route.");
            return;
        }
        booking.passengerName = passenger.getText().trim();
        booking.passengerRole = (String) role.getSelectedItem();
        booking.routeSummary = selectedRoute.summary();
        booking.busPlate = selectedBus.plateNumber;
        booking.seats = seatCount;
        booking.roundTrip = roundTrip.isSelected();
        booking.totalFare = selectedRoute.baseFare * seatCount
                * CampusDataStore.discountMultiplier(booking.passengerRole) * (booking.roundTrip ? 2 : 1);
        CampusController.saveChanges();
        refreshTable();
    }

    private void deleteBooking() {
        CampusDataStore.BookingItem booking = selectedBooking();
        if (booking == null) {
            UITheme.showError(this, "Select a booking to delete.");
            return;
        }
        if (!UITheme.showConfirm(this, "Delete the booking for " + booking.passengerName + "?")) return;
        CampusDataStore.bookings.remove(booking);
        CampusController.saveChanges();
        refreshTable();
    }

    private void addDialogRow(JPanel panel, GridBagConstraints gc, int row, String label, java.awt.Component field) {
        gc.gridy = row;
        gc.gridx = 0;
        panel.add(UITheme.label(label), gc);
        gc.gridx = 1;
        panel.add(field, gc);
    }

    private void goHome() {
        new Welcome().setVisible(true);
        dispose();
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
