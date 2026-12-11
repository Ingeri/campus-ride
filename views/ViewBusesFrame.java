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
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

public class ViewBusesFrame extends JFrame {
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"Plate", "Driver", "Capacity", "Assigned Route", "Trips completed", "Seats sold", "Fleet status"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(model);
    private final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(model);
    private final JTextField search = UITheme.textField();
    private final JComboBox<String> category = new JComboBox<>(new String[]{"All fields", "Plate", "Driver", "Route"});

    public ViewBusesFrame() {
        setTitle("View Buses");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(1200, 900));
        setSize(1280, 960);
        getContentPane().setBackground(UITheme.BACKGROUND);
        setLayout(new BorderLayout(18, 18));
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(javax.swing.BorderFactory.createEmptyBorder(24, 30, 0, 30));
        header.add(UITheme.title("Campus bus fleet"), BorderLayout.WEST);
        add(header, BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(12, 12));
        content.setOpaque(false);
        content.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 30, 0, 30));
        JPanel filters = new JPanel(new BorderLayout(12, 8));
        filters.setOpaque(false);
        category.setPreferredSize(new Dimension(180, 46));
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
        var edit = UITheme.button("Edit Bus");
        var assign = UITheme.button("Assign Route");
        edit.setToolTipText("Update bus details");
        assign.setToolTipText("Assign or change route");
        var delete = UITheme.dangerButton("Delete");
        var home = UITheme.secondaryButton("Home");
        edit.addActionListener(event -> editBus(false));
        assign.addActionListener(event -> editBus(true));
        delete.addActionListener(event -> deleteBus());
        home.addActionListener(event -> goHome());
        actions.add(edit);
        actions.add(assign);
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
        for (CampusDataStore.BusItem bus : CampusDataStore.buses) {
            int sold = CampusDataStore.bookings.stream().filter(booking -> booking.busPlate.equals(bus.plateNumber))
                    .mapToInt(booking -> booking.seats).sum();
            model.addRow(new Object[]{bus.plateNumber, bus.driverName, bus.capacity, bus.assignedRoute,
                    CampusDataStore.completedTripCount(bus.plateNumber), sold, bus.status});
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
                selected == 0 ? new int[]{0, 1, 2, 3, 4, 5, 6} : new int[]{selected == 1 ? 0 : selected == 2 ? 1 : 3}));
    }

    private CampusDataStore.BusItem selectedBus() {
        int row = table.getSelectedRow();
        return row < 0 ? null : CampusDataStore.buses.get(table.convertRowIndexToModel(row));
    }

    private void editBus(boolean routeOnly) {
        CampusDataStore.BusItem bus = selectedBus();
        if (bus == null) {
            UITheme.showError(this, routeOnly ? "Select a bus to assign a route." : "Select a bus to update.");
            return;
        }
        JTextField plate = UITheme.textField();
        JTextField capacity = UITheme.textField();
        JComboBox<Object> driver = new JComboBox<>();
        driver.addItem("Unassigned");
        for (CampusDataStore.DriverItem item : CampusDataStore.drivers) {
            boolean inUseByAnother = CampusDataStore.buses.stream()
                    .anyMatch(other -> other != bus && other.driverName.equals(item.fullName));
            if (!inUseByAnother && "ACTIVE".equals(item.status) || item.fullName.equals(bus.driverName)) driver.addItem(item);
        }
        UITheme.styleCombo(driver);
        plate.setText(bus.plateNumber);
        for (int i = 0; i < driver.getItemCount(); i++) {
            Object item = driver.getItemAt(i);
            if (item instanceof CampusDataStore.DriverItem driverItem && driverItem.fullName.equals(bus.driverName)) driver.setSelectedIndex(i);
            if ("Unassigned".equals(bus.driverName) && "Unassigned".equals(item)) driver.setSelectedIndex(i);
        }
        capacity.setText(String.valueOf(bus.capacity));
        JComboBox<Object> route = new JComboBox<>();
        route.addItem("Unassigned");
        for (CampusDataStore.RouteItem item : CampusDataStore.routes) route.addItem(item);
        UITheme.styleCombo(route);
        JComboBox<String> status = new JComboBox<>(new String[]{"ACTIVE", "MAINTENANCE", "INACTIVE"});
        status.setSelectedItem(bus.status);
        UITheme.styleCombo(status);
        if (!"Unassigned".equals(bus.assignedRoute)) {
            for (CampusDataStore.RouteItem item : CampusDataStore.routes) {
                if (item.summary().equals(bus.assignedRoute)) route.setSelectedItem(item);
            }
        }
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(8, 8, 8, 8);
        gc.fill = GridBagConstraints.HORIZONTAL;
        int row = 0;
        if (!routeOnly) {
            addDialogRow(form, gc, row++, "Plate number", plate);
            addDialogRow(form, gc, row++, "Assigned driver", driver);
            addDialogRow(form, gc, row++, "Capacity", capacity);
        }
        addDialogRow(form, gc, row, "Assigned route", route);
        if (!routeOnly) addDialogRow(form, gc, row + 1, "Fleet status", status);
        int choice = javax.swing.JOptionPane.showConfirmDialog(this, form,
                routeOnly ? "Assign / change route" : "Edit bus",
                javax.swing.JOptionPane.OK_CANCEL_OPTION, javax.swing.JOptionPane.PLAIN_MESSAGE);
        if (choice != javax.swing.JOptionPane.OK_OPTION) return;
        int newCapacity = bus.capacity;
        String newPlate = bus.plateNumber;
        Object selectedDriver = driver.getSelectedItem();
        String newDriver = selectedDriver instanceof CampusDataStore.DriverItem driverItem
                ? driverItem.fullName : "Unassigned";
        if (!routeOnly) {
            newPlate = plate.getText().trim().toUpperCase();
            try {
                newCapacity = Integer.parseInt(capacity.getText().trim());
                if (newPlate.isEmpty() || newCapacity <= 0) throw new NumberFormatException();
            } catch (NumberFormatException exception) {
                UITheme.showError(this, "Enter a plate, driver, and positive whole-number capacity.");
                return;
            }
            CampusDataStore.BusItem duplicate = CampusDataStore.findBus(newPlate);
            if (duplicate != null && duplicate != bus) {
                UITheme.showError(this, "A bus with that plate number already exists.");
                return;
            }
            int maxSoldOnRoute = CampusDataStore.trips.stream().filter(trip -> trip.busPlate.equals(bus.plateNumber))
                    .mapToInt(CampusDataStore::seatsBooked).max().orElse(0);
            if (newCapacity < maxSoldOnRoute) {
                UITheme.showError(this, "Capacity cannot be lower than the " + maxSoldOnRoute
                        + " seats already booked on a route.");
                return;
            }
        }
        Object selectedRoute = route.getSelectedItem();
        String newRoute = selectedRoute instanceof CampusDataStore.RouteItem item ? item.summary() : "Unassigned";
        String newStatus = routeOnly ? bus.status : (String) status.getSelectedItem();
        if (!CampusController.updateBus(bus, newPlate, newDriver, newCapacity, newRoute, newStatus)) {
            showControllerError("Driver is already assigned, or an upcoming trip prevents this change.");
            return;
        }
        refreshTable();
    }

    private void deleteBus() {
        CampusDataStore.BusItem bus = selectedBus();
        if (bus == null) {
            UITheme.showError(this, "Select a bus to delete.");
            return;
        }
        long relatedBookings = CampusDataStore.bookings.stream()
                .filter(booking -> booking.busPlate.equals(bus.plateNumber)).count();
        if (!UITheme.showConfirm(this, "Delete bus " + bus.plateNumber + "?" +
                (relatedBookings == 0 ? "" : " Its " + relatedBookings + " related booking(s) will also be removed."))) return;
        if (!CampusController.deleteBus(bus)) {
            showControllerError("This bus has trip history. Change its status to INACTIVE instead so historical records are preserved.");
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
}
