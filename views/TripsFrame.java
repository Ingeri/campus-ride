package views;

import controllers.CampusController;
import models.CampusDataStore;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/** Dispatch board for upcoming and completed vehicle runs. */
public class TripsFrame extends JFrame {
    private static final DateTimeFormatter INPUT_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final DefaultTableModel model = new DefaultTableModel(new Object[]{
            "Departure", "Route", "Bus", "Driver", "Capacity", "Sold", "Remaining", "Status"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(model);

    public TripsFrame() {
        setTitle("Trip dispatch board");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(1200, 900));
        setSize(1280, 960);
        getContentPane().setBackground(UITheme.BACKGROUND);
        setLayout(new BorderLayout(16, 16));
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(24, 30, 0, 30));
        header.add(UITheme.title("Trips & dispatch"), BorderLayout.WEST);
        add(header, BorderLayout.NORTH);
        table.setRowHeight(32);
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
        var schedule = UITheme.button("Schedule");
        var advance = UITheme.secondaryButton("Advance");
        schedule.setToolTipText("Schedule trip");
        advance.setToolTipText("Advance trip status");
        var cancel = UITheme.dangerButton("Cancel Trip");
        var home = UITheme.secondaryButton("Home");
        schedule.addActionListener(event -> scheduleTrip());
        advance.addActionListener(event -> advanceStatus());
        cancel.addActionListener(event -> cancelTrip());
        home.addActionListener(event -> goHome());
        actions.add(schedule); actions.add(advance); actions.add(cancel); actions.add(home);
        add(actions, BorderLayout.SOUTH);
        refresh();
        setLocationRelativeTo(null);
    }

    private void refresh() {
        model.setRowCount(0);
        CampusDataStore.trips.stream().sorted((a, b) -> a.departureTime.compareTo(b.departureTime)).forEach(trip -> {
            var bus = CampusDataStore.findBus(trip.busPlate);
            int capacity = bus == null ? 0 : bus.capacity;
            int sold = CampusDataStore.seatsBooked(trip);
            model.addRow(new Object[]{trip.departureTime.format(INPUT_TIME), trip.routeSummary, trip.busPlate,
                    trip.driverName, capacity, sold, Math.max(0, capacity - sold), trip.status});
        });
    }

    private CampusDataStore.TripItem selectedTrip() {
        int row = table.getSelectedRow();
        if (row < 0) return null;
        String departure = String.valueOf(model.getValueAt(row, 0));
        String route = String.valueOf(model.getValueAt(row, 1));
        String plate = String.valueOf(model.getValueAt(row, 2));
        return CampusDataStore.trips.stream().filter(trip -> trip.departureTime.format(INPUT_TIME).equals(departure)
                && trip.routeSummary.equals(route) && trip.busPlate.equals(plate)).findFirst().orElse(null);
    }

    private void scheduleTrip() {
        if (CampusDataStore.routes.isEmpty() || CampusDataStore.buses.isEmpty()) {
            UITheme.showError(this, "Add a route and a bus before scheduling trips.");
            return;
        }
        JComboBox<CampusDataStore.RouteItem> route = new JComboBox<>();
        CampusDataStore.routes.forEach(route::addItem);
        UITheme.styleCombo(route);
        JComboBox<CampusDataStore.BusItem> bus = new JComboBox<>();
        UITheme.styleCombo(bus);
        JLabel driver = UITheme.label("Choose a bus");
        LocalDateTime suggested = LocalDateTime.now().plusDays(1).withHour(8).withMinute(0).withSecond(0).withNano(0);
        JTextField departure = UITheme.textField();
        departure.setText(suggested.format(INPUT_TIME));
        Runnable refreshBuses = () -> {
            var selectedRoute = (CampusDataStore.RouteItem) route.getSelectedItem();
            Object prior = bus.getSelectedItem();
            bus.removeAllItems();
            for (var candidate : CampusDataStore.buses) {
                if ("ACTIVE".equals(candidate.status) && "Unassigned".equals(candidate.assignedRoute)
                        || selectedRoute != null && selectedRoute.summary().equals(candidate.assignedRoute)
                        && "ACTIVE".equals(candidate.status)) bus.addItem(candidate);
            }
            if (prior instanceof CampusDataStore.BusItem old) {
                for (int i = 0; i < bus.getItemCount(); i++) {
                    if (bus.getItemAt(i).plateNumber.equals(old.plateNumber)) bus.setSelectedIndex(i);
                }
            }
            var selectedBus = (CampusDataStore.BusItem) bus.getSelectedItem();
            driver.setText(selectedBus == null ? "No driver assigned" : "Driver: " + selectedBus.driverName);
        };
        route.addActionListener(event -> refreshBuses.run());
        bus.addActionListener(event -> {
            var selectedBus = (CampusDataStore.BusItem) bus.getSelectedItem();
            driver.setText(selectedBus == null ? "No driver assigned" : "Driver: " + selectedBus.driverName);
        });
        refreshBuses.run();
        JPanel form = new JPanel(new GridLayout(0, 2, 10, 10));
        form.add(UITheme.label("Route")); form.add(route);
        form.add(UITheme.label("Bus")); form.add(bus);
        form.add(UITheme.label("Assigned driver")); form.add(driver);
        form.add(UITheme.label("Departure (yyyy-MM-dd HH:mm)")); form.add(departure);
        int result = JOptionPane.showConfirmDialog(this, form, "Schedule a trip",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) return;
        var selectedRoute = (CampusDataStore.RouteItem) route.getSelectedItem();
        var selectedBus = (CampusDataStore.BusItem) bus.getSelectedItem();
        if (selectedRoute == null || selectedBus == null || "Unassigned".equals(selectedBus.driverName)) {
            UITheme.showError(this, "Choose a route and an active bus with an assigned driver.");
            return;
        }
        LocalDateTime time;
        try {
            time = LocalDateTime.parse(departure.getText().trim(), INPUT_TIME);
            if (!time.isAfter(LocalDateTime.now())) throw new DateTimeParseException("past", departure.getText(), 0);
        } catch (DateTimeParseException ex) {
            UITheme.showError(this, "Enter a future departure as yyyy-MM-dd HH:mm.");
            return;
        }
        var trip = new CampusDataStore.TripItem(0, selectedRoute.summary(), selectedBus.plateNumber,
                selectedBus.driverName, time, "SCHEDULED");
        if (!CampusController.addTrip(trip)) {
            showControllerError("This bus or driver already has a trip at that departure time, or the assignment is inactive.");
            return;
        }
        refresh();
    }

    private void advanceStatus() {
        var trip = selectedTrip();
        if (trip == null) { UITheme.showError(this, "Select a trip first."); return; }
        String next = switch (trip.status) {
            case "SCHEDULED" -> "BOARDING";
            case "BOARDING" -> "DEPARTED";
            case "DEPARTED" -> "COMPLETED";
            default -> null;
        };
        if (next == null) { UITheme.showError(this, "This trip has no later dispatch status."); return; }
        if (!CampusController.updateTripStatus(trip, next)) {
            showControllerError("A trip cannot depart or complete before its scheduled departure time.");
            return;
        }
        refresh();
    }

    private void cancelTrip() {
        var trip = selectedTrip();
        if (trip == null) { UITheme.showError(this, "Select a trip first."); return; }
        if (!CampusController.updateTripStatus(trip, "CANCELLED")) {
            showControllerError("A trip with sold seats cannot be cancelled. Contact passengers and rebook them first.");
            return;
        }
        refresh();
    }

    private void showControllerError(String fallback) {
        String error = CampusController.persistenceError();
        UITheme.showError(this, error == null ? fallback : error);
    }

    private void goHome() { WindowNavigation.open(this, new Welcome()); }
}
