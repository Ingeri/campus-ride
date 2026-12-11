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
            "Trip ID", "Start", "Estimated arrival", "Bus available", "Type", "Route", "Buses", "Drivers",
            "Capacity", "Sold", "Remaining", "Status"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(model);
    private final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(model);
    private final JComboBox<String> typeFilter = new JComboBox<>(new String[]{"All types", "One-way", "Return"});
    private final JComboBox<String> statusFilter = new JComboBox<>(new String[]{
            "All statuses", "Scheduled — waiting to start", "Boarding — accepting passengers",
            "On the way — departed", "Completed — arrived", "Cancelled — will not run"});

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
        JLabel guidance = new JLabel("Schedule one trip and select every bus that will serve it.");
        guidance.setFont(UITheme.BODY_FONT);
        guidance.setForeground(UITheme.MUTED);
        header.add(guidance, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);
        table.setRowHeight(32);
        table.setRowSorter(sorter);
        UITheme.styleTable(table);
        table.removeColumn(table.getColumnModel().getColumn(0));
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
        schedule.setText("Schedule Trip");
        var editTimes = UITheme.secondaryButton("Edit Trip Times");
        var advance = UITheme.secondaryButton("Advance");
        schedule.setToolTipText("Schedule trip");
        advance.setToolTipText("Advance trip status");
        var cancel = UITheme.dangerButton("Cancel Trip");
        var home = UITheme.secondaryButton("Home");
        schedule.addActionListener(event -> scheduleTrip());
        editTimes.addActionListener(event -> editTripTimes());
        advance.addActionListener(event -> advanceStatus());
        cancel.addActionListener(event -> cancelTrip());
        home.addActionListener(event -> goHome());
        typeFilter.addActionListener(event -> applyFilters());
        statusFilter.addActionListener(event -> applyFilters());
        actions.add(schedule); actions.add(editTimes); actions.add(advance); actions.add(cancel); actions.add(home);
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
        if (!CampusController.completeDueTrips()) {
            showControllerError("Overdue trips could not be completed.");
        }
        model.setRowCount(0);
        CampusDataStore.tripGroups().stream().sorted((a, b) -> a.departureTime.compareTo(b.departureTime)).forEach(trip -> {
            List<CampusDataStore.TripItem> assignments = CampusDataStore.assignedBuses(trip);
            int capacity = assignments.stream().map(item -> item.busPlate)
                    .map(CampusDataStore::findBus).filter(java.util.Objects::nonNull)
                    .mapToInt(bus -> bus.capacity).sum();
            int sold = CampusDataStore.seatsBooked(trip);
            String plates = assignments.stream().map(item -> item.busPlate).distinct()
                    .reduce((first, second) -> first + ", " + second).orElse("No buses");
            String drivers = assignments.stream().map(item -> item.driverName).distinct()
                    .reduce((first, second) -> first + ", " + second).orElse("No drivers");
            model.addRow(new Object[]{trip.groupId, trip.departureTime.format(INPUT_TIME),
                    trip.endTime.format(INPUT_TIME), trip.returnTime.format(INPUT_TIME), typeLabel(trip.tripType),
                    trip.routeSummary, plates, drivers, capacity, sold, CampusDataStore.remainingSeats(trip),
                    statusLabel(trip.status)});
        });
        applyFilters();
    }

    private CampusDataStore.TripItem selectedTrip() {
        int selected = table.getSelectedRow();
        if (selected < 0) return null;
        int row = table.convertRowIndexToModel(selected);
        String groupId = String.valueOf(model.getValueAt(row, 0));
        return CampusDataStore.trips.stream().filter(trip -> trip.groupId.equals(groupId)).findFirst().orElse(null);
    }

    private void scheduleTrip() {
        if (!CampusController.completeDueTrips()) {
            showControllerError("Overdue trips could not be completed.");
            return;
        }
        if (CampusDataStore.buses.isEmpty()) {
            UITheme.showError(this, "Add a bus and register its driver before scheduling trips.");
            return;
        }
        JComboBox<Object> route = new JComboBox<>();
        CampusDataStore.routes.forEach(route::addItem);
        route.addItem("Add a new route...");
        UITheme.styleCombo(route);
        route.setFont(new java.awt.Font("SansSerif", java.awt.Font.PLAIN, 22));
        route.setPreferredSize(new Dimension(420, 42));
        route.setMaximumRowCount(6);
        JList<CampusDataStore.BusItem> buses = new JList<>();
        buses.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        buses.setFont(new java.awt.Font("SansSerif", java.awt.Font.PLAIN, 22));
        buses.setFixedCellHeight(34);
        buses.setVisibleRowCount(5);
        buses.setCellRenderer((list, value, index, selected, focused) -> {
            JLabel label = new JLabel(value.plateNumber + " · " + value.driverName + " · " + value.capacity + " seats");
            label.setFont(new java.awt.Font("SansSerif", java.awt.Font.PLAIN, 22));
            label.setOpaque(true);
            label.setBackground(selected ? UITheme.ACCENT : UITheme.BACKGROUND);
            label.setForeground(UITheme.TEXT);
            return label;
        });
        JScrollPane busScroll = new JScrollPane(buses);
        busScroll.setPreferredSize(new Dimension(420, 190));
        JLabel busHint = UITheme.label("Choose a route to see its available buses.");
        busHint.setFont(new java.awt.Font("SansSerif", java.awt.Font.PLAIN, 18));
        JPanel busSelector = new JPanel(new BorderLayout(6, 6));
        busSelector.setOpaque(false);
        busSelector.add(busHint, BorderLayout.NORTH);
        busSelector.add(busScroll, BorderLayout.CENTER);
        LocalDateTime suggested = LocalDateTime.now().plusDays(1).withHour(8).withMinute(0).withSecond(0).withNano(0);
        JTextField departure = UITheme.textField();
        JTextField arrival = UITheme.textField();
        JTextField busAvailable = UITheme.textField();
        for (JTextField field : List.of(departure, arrival, busAvailable)) {
            field.setFont(new java.awt.Font("SansSerif", java.awt.Font.PLAIN, 22));
            field.setPreferredSize(new Dimension(420, 42));
        }
        departure.setText(suggested.format(INPUT_TIME));
        arrival.setText(suggested.plusHours(1).format(INPUT_TIME));
        busAvailable.setText(suggested.plusMinutes(90).format(INPUT_TIME));
        addDefaultTimeListeners(departure, arrival, busAvailable);
        JComboBox<String> tripType = new JComboBox<>(new String[]{"One-way", "Return"});
        UITheme.styleCombo(tripType);
        tripType.setFont(new java.awt.Font("SansSerif", java.awt.Font.PLAIN, 22));
        tripType.setPreferredSize(new Dimension(420, 42));
        tripType.setMaximumRowCount(2);
        Runnable refreshBuses = () -> {
            Object selectedItem = route.getSelectedItem();
            CampusDataStore.RouteItem selectedRoute = selectedItem instanceof CampusDataStore.RouteItem item
                    ? item : null;
            LocalDateTime requestedStart = parseTimeOrNull(departure.getText());
            LocalDateTime requestedReturn = parseTimeOrNull(busAvailable.getText());
            List<CampusDataStore.BusItem> prior = buses.getSelectedValuesList();
            List<CampusDataStore.BusItem> available = new ArrayList<>();
            for (var candidate : CampusDataStore.buses) {
                boolean driverActive = CampusDataStore.drivers.stream().anyMatch(driver ->
                        driver.fullName.equals(candidate.driverName) && "ACTIVE".equals(driver.status));
                boolean timeAvailable = requestedStart == null || requestedReturn == null
                        || CampusController.isTripSlotAvailable(candidate.plateNumber, candidate.driverName,
                        requestedStart, requestedReturn);
                if (selectedRoute != null && selectedRoute.summary().equals(candidate.assignedRoute)
                        && "ACTIVE".equals(candidate.status) && driverActive && timeAvailable) available.add(candidate);
            }
            buses.setListData(available.toArray(CampusDataStore.BusItem[]::new));
            busHint.setText(selectedRoute == null
                    ? "Choose a route to see its available buses."
                    : available.isEmpty()
                    ? "No active buses assigned to this route are available at these times."
                    : "Select one or more active buses assigned to this route.");
            List<Integer> selectedIndices = new ArrayList<>();
            for (int i = 0; i < available.size(); i++) {
                for (CampusDataStore.BusItem old : prior) {
                    if (available.get(i) == old) selectedIndices.add(i);
                }
            }
            buses.setSelectedIndices(selectedIndices.stream().mapToInt(Integer::intValue).toArray());
        };
        route.addActionListener(event -> {
            if ("Add a new route...".equals(route.getSelectedItem())) {
                addRouteDuringScheduling(route);
            }
            refreshBuses.run();
        });
        addRefreshListener(departure, refreshBuses);
        addRefreshListener(busAvailable, refreshBuses);
        refreshBuses.run();
        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.insets = new Insets(6, 8, 6, 8);
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.anchor = GridBagConstraints.NORTHWEST;
        addScheduleRow(form, constraints, 0, "Route", route);
        addScheduleRow(form, constraints, 1, "Buses on this route", busSelector);
        addScheduleRow(form, constraints, 2, "Start (yyyy-MM-dd HH:mm)", departure);
        addScheduleRow(form, constraints, 3, "Estimated arrival (yyyy-MM-dd HH:mm)", arrival);
        addScheduleRow(form, constraints, 4, "Bus return / available (yyyy-MM-dd HH:mm)", busAvailable);
        addScheduleRow(form, constraints, 5, "Trip type", tripType);

        JTextArea feedback = new JTextArea(2, 48);
        feedback.setEditable(false);
        feedback.setFocusable(false);
        feedback.setLineWrap(true);
        feedback.setWrapStyleWord(true);
        feedback.setOpaque(false);
        feedback.setFont(new java.awt.Font("SansSerif", java.awt.Font.PLAIN, 18));
        feedback.setForeground(new java.awt.Color(0xB00020));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 8));
        actions.setOpaque(false);
        var save = UITheme.button("Schedule");
        var cancel = UITheme.secondaryButton("Cancel");
        actions.add(save);
        actions.add(cancel);
        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.add(form, BorderLayout.CENTER);
        content.add(feedback, BorderLayout.NORTH);
        content.add(actions, BorderLayout.SOUTH);
        JDialog dialog = new JDialog(this, "Schedule a trip", true);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.setContentPane(content);
        save.addActionListener(event -> attemptScheduleTrip(dialog, feedback, route, buses, departure,
                arrival, busAvailable, tripType));
        cancel.addActionListener(event -> dialog.dispose());
        dialog.getRootPane().setDefaultButton(save);
        dialog.pack();
        dialog.setMinimumSize(new Dimension(Math.max(720, dialog.getWidth()), Math.max(600, dialog.getHeight())));
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private void attemptScheduleTrip(JDialog dialog, JTextArea feedback, JComboBox<Object> route,
                                     JList<CampusDataStore.BusItem> buses, JTextField departure,
                                     JTextField arrival, JTextField busAvailable, JComboBox<String> tripType) {
        Object selectedRouteOption = route.getSelectedItem();
        var selectedRoute = selectedRouteOption instanceof CampusDataStore.RouteItem item ? item : null;
        List<CampusDataStore.BusItem> selectedBuses = buses.getSelectedValuesList();
        if (selectedRoute == null || selectedBuses.isEmpty()
                || selectedBuses.stream().anyMatch(bus -> "Unassigned".equals(bus.driverName)
                || !selectedRoute.summary().equals(bus.assignedRoute))) {
            feedback.setText("Choose a route and at least one active bus assigned to that route with an active driver.");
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
            feedback.setText("Enter a future start, an arrival after the start, and a bus-available time after arrival. Use yyyy-MM-dd HH:mm.");
            return;
        }
        String type = "Return".equals(tripType.getSelectedItem())
                ? CampusDataStore.TripItem.RETURN : CampusDataStore.TripItem.ONE_WAY;
        List<CampusDataStore.TripItem> assignments = selectedBuses.stream()
                .map(bus -> new CampusDataStore.TripItem(0, selectedRoute.summary(), bus.plateNumber,
                        bus.driverName, startTime, endTime, returnTime, type, "SCHEDULED"))
                .toList();
        if (!CampusController.addTrips(assignments)) {
            String error = CampusController.persistenceError();
            feedback.setText(error == null
                    ? "A selected bus or driver is unavailable during this trip, or the bus is no longer assigned to this route."
                    : error);
            return;
        }
        dialog.dispose();
        refresh();
    }

    private static void addScheduleRow(JPanel form, GridBagConstraints constraints, int row,
                                       String caption, java.awt.Component field) {
        constraints.gridy = row;
        constraints.gridx = 0;
        constraints.weightx = 0.35;
        JLabel label = UITheme.label(caption);
        label.setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 20));
        form.add(label, constraints);
        constraints.gridx = 1;
        constraints.weightx = 1;
        form.add(field, constraints);
    }

    private void editTripTimes() {
        CampusDataStore.TripItem trip = selectedTrip();
        if (trip == null) {
            UITheme.showError(this, "Select a trip first.");
            return;
        }
        JTextField departure = UITheme.textField();
        departure.setText(trip.departureTime.format(INPUT_TIME));
        JTextField arrival = UITheme.textField();
        arrival.setText(trip.endTime.format(INPUT_TIME));
        JTextField busAvailable = UITheme.textField();
        busAvailable.setText(trip.returnTime.format(INPUT_TIME));
        JPanel form = new JPanel(new GridLayout(0, 2, 10, 10));
        form.add(UITheme.label("Start (yyyy-MM-dd HH:mm)")); form.add(departure);
        form.add(UITheme.label("Estimated arrival (yyyy-MM-dd HH:mm)")); form.add(arrival);
        form.add(UITheme.label("Bus return / available (yyyy-MM-dd HH:mm)")); form.add(busAvailable);
        int result = JOptionPane.showConfirmDialog(this, form, "Edit trip times",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) return;

        LocalDateTime startTime;
        LocalDateTime endTime;
        LocalDateTime returnTime;
        try {
            startTime = LocalDateTime.parse(departure.getText().trim(), INPUT_TIME);
            endTime = LocalDateTime.parse(arrival.getText().trim(), INPUT_TIME);
            returnTime = LocalDateTime.parse(busAvailable.getText().trim(), INPUT_TIME);
        } catch (DateTimeParseException exception) {
            UITheme.showError(this, "Enter all trip times using yyyy-MM-dd HH:mm.");
            return;
        }
        if (!CampusController.updateTripTimes(trip, startTime, endTime, returnTime)) {
            showControllerError("Only scheduled or boarding trips can be edited. Use a future start, arrival after start, "
                    + "and bus return after arrival; the buses and drivers must remain available.");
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

    private void addRouteDuringScheduling(JComboBox<Object> routeCombo) {
        JTextField origin = UITheme.textField();
        JTextField destination = UITheme.textField();
        JTextField fare = UITheme.textField();
        fare.setText("300");
        JPanel form = new JPanel(new GridLayout(0, 2, 10, 10));
        form.add(UITheme.label("Starting point")); form.add(origin);
        form.add(UITheme.label("Destination")); form.add(destination);
        form.add(UITheme.label("Base fare (RWF)")); form.add(fare);
        int result = JOptionPane.showConfirmDialog(this, form, "Add a route",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) {
            routeCombo.setSelectedIndex(routeCombo.getItemCount() > 1 ? 0 : -1);
            return;
        }
        String from = origin.getText().trim();
        String to = destination.getText().trim();
        double baseFare;
        try {
            baseFare = Double.parseDouble(fare.getText().trim());
            if (from.isEmpty() || to.isEmpty() || !Double.isFinite(baseFare) || baseFare <= 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException exception) {
            UITheme.showError(this, "Enter both route locations and a positive numeric fare.");
            routeCombo.setSelectedIndex(routeCombo.getItemCount() > 1 ? 0 : -1);
            return;
        }
        CampusDataStore.RouteItem newRoute = new CampusDataStore.RouteItem(from, to, baseFare);
        if (CampusDataStore.findRoute(newRoute.summary()) != null) {
            UITheme.showError(this, "That route already exists. Select it from the route list.");
            routeCombo.setSelectedItem(CampusDataStore.findRoute(newRoute.summary()));
            return;
        }
        if (!CampusController.addRoute(newRoute, null)) {
            showControllerError("The route could not be saved.");
            routeCombo.setSelectedIndex(routeCombo.getItemCount() > 1 ? 0 : -1);
            return;
        }
        routeCombo.insertItemAt(newRoute, Math.max(0, routeCombo.getItemCount() - 1));
        routeCombo.setSelectedItem(newRoute);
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
            filters.add(RowFilter.regexFilter("^" + Pattern.quote(type) + "$", 4));
        }
        String status = (String) statusFilter.getSelectedItem();
        if (status != null && !"All statuses".equals(status)) {
            filters.add(RowFilter.regexFilter("^" + Pattern.quote(status) + "$", 11));
        }
        sorter.setRowFilter(filters.isEmpty() ? null : RowFilter.andFilter(filters));
    }

    private static String typeLabel(String tripType) {
        return CampusDataStore.TripItem.RETURN.equals(tripType) ? "Return" : "One-way";
    }

    private static String statusLabel(String status) {
        return switch (status) {
            case "SCHEDULED" -> "Scheduled — waiting to start";
            case "BOARDING" -> "Boarding — accepting passengers";
            case "DEPARTED" -> "On the way — departed";
            case "COMPLETED" -> "Completed — arrived";
            case "CANCELLED" -> "Cancelled — will not run";
            default -> status;
        };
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
