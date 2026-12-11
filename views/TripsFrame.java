package views;

import controllers.CampusController;
import models.CampusDataStore;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.TableRowSorter;

/** Dispatch board for upcoming and completed vehicle runs. */
public class TripsFrame extends JFrame {
    private static final DateTimeFormatter INPUT_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final DefaultTableModel model = new DefaultTableModel(new Object[]{
            "Start", "Estimated arrival", "Bus available", "Type", "Route", "Bus", "Driver",
            "Capacity", "Sold", "Remaining", "Status"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(model);
    private final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(model);
    private final JComboBox<String> typeFilter = new JComboBox<>(new String[]{"All types", "One-way", "Return"});
    private final JComboBox<String> statusFilter = new JComboBox<>(
            new String[]{"All statuses", "SCHEDULED", "BOARDING", "DEPARTED", "COMPLETED", "CANCELLED"});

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
        table.setRowSorter(sorter);
        UITheme.styleTable(table);
        JPanel card = UITheme.card();
        card.add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(0, 30, 0, 30));
        JPanel filters = new JPanel(new GridLayout(1, 4, 12, 0));
        filters.setOpaque(false);
        filters.add(UITheme.label("Trip type"));
        UITheme.styleCombo(typeFilter);
        filters.add(typeFilter);
        filters.add(UITheme.label("Status"));
        UITheme.styleCombo(statusFilter);
        filters.add(statusFilter);
        body.add(filters, BorderLayout.NORTH);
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
        typeFilter.addActionListener(event -> applyFilters());
        statusFilter.addActionListener(event -> applyFilters());
        actions.add(schedule); actions.add(advance); actions.add(cancel); actions.add(home);
        add(actions, BorderLayout.SOUTH);
        refresh();
        Timer refreshTimer = new Timer(30_000, event -> refresh());
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowOpened(java.awt.event.WindowEvent event) { refreshTimer.start(); }
            @Override public void windowClosed(java.awt.event.WindowEvent event) { refreshTimer.stop(); }
        });
        setLocationRelativeTo(null);
    }

    private void refresh() {
        CampusController.completeDueTrips();
        model.setRowCount(0);
        CampusDataStore.trips.stream().sorted((a, b) -> a.departureTime.compareTo(b.departureTime)).forEach(trip -> {
            var bus = CampusDataStore.findBus(trip.busPlate);
            int capacity = bus == null ? 0 : bus.capacity;
            int sold = CampusDataStore.seatsBooked(trip);
            model.addRow(new Object[]{trip.departureTime.format(INPUT_TIME), trip.endTime.format(INPUT_TIME),
                    trip.returnTime.format(INPUT_TIME), typeLabel(trip.tripType), trip.routeSummary,
                    trip.busPlate, trip.driverName, capacity, sold, Math.max(0, capacity - sold), trip.status});
        });
        applyFilters();
    }

    private CampusDataStore.TripItem selectedTrip() {
        int selected = table.getSelectedRow();
        if (selected < 0) return null;
        int row = table.convertRowIndexToModel(selected);
        String departure = String.valueOf(model.getValueAt(row, 0));
        String route = String.valueOf(model.getValueAt(row, 4));
        String plate = String.valueOf(model.getValueAt(row, 5));
        return CampusDataStore.trips.stream().filter(trip -> trip.departureTime.format(INPUT_TIME).equals(departure)
                && trip.routeSummary.equals(route) && trip.busPlate.equals(plate)).findFirst().orElse(null);
    }

    private void scheduleTrip() {
        if (!CampusController.completeDueTrips()) {
            showControllerError("Overdue trips could not be completed.");
            return;
        }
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
        JTextField arrival = UITheme.textField();
        JTextField busAvailable = UITheme.textField();
        departure.setText(suggested.format(INPUT_TIME));
        arrival.setText(suggested.plusHours(1).format(INPUT_TIME));
        busAvailable.setText(suggested.plusMinutes(90).format(INPUT_TIME));
        addDefaultTimeListeners(departure, arrival, busAvailable);
        JComboBox<String> tripType = new JComboBox<>(new String[]{"One-way", "Return"});
        UITheme.styleCombo(tripType);
        Runnable refreshBuses = () -> {
            var selectedRoute = (CampusDataStore.RouteItem) route.getSelectedItem();
            LocalDateTime requestedStart = parseTimeOrNull(departure.getText());
            LocalDateTime requestedReturn = parseTimeOrNull(busAvailable.getText());
            Object prior = bus.getSelectedItem();
            bus.removeAllItems();
            for (var candidate : CampusDataStore.buses) {
                boolean routeMatches = "Unassigned".equals(candidate.assignedRoute)
                        || selectedRoute != null && selectedRoute.summary().equals(candidate.assignedRoute);
                boolean timeAvailable = requestedStart == null || requestedReturn == null
                        || CampusController.isTripSlotAvailable(candidate.plateNumber, candidate.driverName,
                        requestedStart, requestedReturn);
                if ("ACTIVE".equals(candidate.status) && routeMatches && timeAvailable) bus.addItem(candidate);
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
        addRefreshListener(departure, refreshBuses);
        addRefreshListener(busAvailable, refreshBuses);
        refreshBuses.run();
        JPanel form = new JPanel(new GridLayout(0, 2, 10, 10));
        form.add(UITheme.label("Route")); form.add(route);
        form.add(UITheme.label("Bus")); form.add(bus);
        form.add(UITheme.label("Assigned driver")); form.add(driver);
        form.add(UITheme.label("Start (yyyy-MM-dd HH:mm)")); form.add(departure);
        form.add(UITheme.label("Estimated arrival (yyyy-MM-dd HH:mm)")); form.add(arrival);
        form.add(UITheme.label("Bus available / return (yyyy-MM-dd HH:mm)")); form.add(busAvailable);
        form.add(UITheme.label("Trip type")); form.add(tripType);
        int result = JOptionPane.showConfirmDialog(this, form, "Schedule a trip",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) return;
        var selectedRoute = (CampusDataStore.RouteItem) route.getSelectedItem();
        var selectedBus = (CampusDataStore.BusItem) bus.getSelectedItem();
        if (selectedRoute == null || selectedBus == null || "Unassigned".equals(selectedBus.driverName)) {
            UITheme.showError(this, "Choose a route and an active bus with an assigned driver.");
            return;
        }
        LocalDateTime startTime;
        LocalDateTime endTime;
        LocalDateTime returnTime;
        try {
            startTime = LocalDateTime.parse(departure.getText().trim(), INPUT_TIME);
            endTime = LocalDateTime.parse(arrival.getText().trim(), INPUT_TIME);
            returnTime = LocalDateTime.parse(busAvailable.getText().trim(), INPUT_TIME);
            if (!startTime.isAfter(LocalDateTime.now()) || !endTime.isAfter(startTime)
                    || !returnTime.isAfter(endTime)) {
                throw new DateTimeParseException("invalid trip schedule", departure.getText(), 0);
            }
        } catch (DateTimeParseException ex) {
            UITheme.showError(this, "Enter a future start, an arrival after the start, and a bus-available time after arrival. Use yyyy-MM-dd HH:mm.");
            return;
        }
        var trip = new CampusDataStore.TripItem(0, selectedRoute.summary(), selectedBus.plateNumber,
                selectedBus.driverName, startTime, endTime, returnTime,
                "Return".equals(tripType.getSelectedItem())
                        ? CampusDataStore.TripItem.RETURN : CampusDataStore.TripItem.ONE_WAY,
                "SCHEDULED");
        if (!CampusController.addTrip(trip)) {
            showControllerError("This bus or driver is unavailable for part of that time, or the assignment is inactive.");
            return;
        }
        refresh();
    }

    private void addDefaultTimeListeners(JTextField start, JTextField end, JTextField available) {
        start.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent event) { updateEnd(); }
            @Override public void removeUpdate(DocumentEvent event) { updateEnd(); }
            @Override public void changedUpdate(DocumentEvent event) { updateEnd(); }

            private void updateEnd() {
                try {
                    LocalDateTime startTime = LocalDateTime.parse(start.getText().trim(), INPUT_TIME);
                    end.setText(startTime.plusHours(1).format(INPUT_TIME));
                } catch (DateTimeParseException ignored) {
                    // Retain the last valid default while the start time is being edited.
                }
            }
        });
        end.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent event) { updateReturn(); }
            @Override public void removeUpdate(DocumentEvent event) { updateReturn(); }
            @Override public void changedUpdate(DocumentEvent event) { updateReturn(); }

            private void updateReturn() {
                try {
                    LocalDateTime endTime = LocalDateTime.parse(end.getText().trim(), INPUT_TIME);
                    available.setText(endTime.plusMinutes(30).format(INPUT_TIME));
                } catch (DateTimeParseException ignored) {
                    // Retain the last valid default while the arrival time is being edited.
                }
            }
        });
    }

    private static void addRefreshListener(JTextField field, Runnable refresh) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent event) { refresh.run(); }
            @Override public void removeUpdate(DocumentEvent event) { refresh.run(); }
            @Override public void changedUpdate(DocumentEvent event) { refresh.run(); }
        });
    }

    private static LocalDateTime parseTimeOrNull(String value) {
        try {
            return LocalDateTime.parse(value.trim(), INPUT_TIME);
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    private void applyFilters() {
        List<RowFilter<DefaultTableModel, Integer>> filters = new ArrayList<>();
        String type = (String) typeFilter.getSelectedItem();
        if (type != null && !"All types".equals(type)) {
            filters.add(RowFilter.regexFilter("^" + Pattern.quote(type) + "$", 3));
        }
        String status = (String) statusFilter.getSelectedItem();
        if (status != null && !"All statuses".equals(status)) {
            filters.add(RowFilter.regexFilter("^" + Pattern.quote(status) + "$", 10));
        }
        sorter.setRowFilter(filters.isEmpty() ? null : RowFilter.andFilter(filters));
    }

    private static String typeLabel(String tripType) {
        return CampusDataStore.TripItem.RETURN.equals(tripType) ? "Return" : "One-way";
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
            showControllerError("A trip cannot depart before its start time or complete before its estimated arrival.");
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
