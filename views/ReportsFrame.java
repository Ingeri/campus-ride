package views;

import models.CampusDataStore;
import controllers.CampusController;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.text.NumberFormat;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

public class ReportsFrame extends JFrame {
    private final JPanel kpis = new JPanel(new GridLayout(1, 5, 12, 12));
    private final DefaultTableModel busModel = model(
            "Plate Number", "Driver", "Assigned Route", "Seat Capacity", "Seats Sold", "Estimated Trips", "Revenue (RWF)");
    private final DefaultTableModel breakdownModel = model("Category", "Name", "Bookings", "Seats Sold", "Income (RWF)");
    private final DefaultTableModel tripModel = model("Route", "Type", "Start", "Estimated arrival",
            "Bus ready", "Status", "Buses and drivers", "Passengers (seats / bus)", "Seats sold", "Seats left");

    public ReportsFrame() {
        setTitle("Reports & Analytics");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(1200, 900));
        setSize(1280, 960);
        getContentPane().setBackground(UITheme.BACKGROUND);
        setLayout(new BorderLayout(18, 18));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(24, 30, 0, 30));
        header.add(UITheme.title("Reports & analytics"), BorderLayout.WEST);
        add(header, BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(18, 18));
        content.setOpaque(false);
        content.setBorder(BorderFactory.createEmptyBorder(8, 30, 0, 30));
        kpis.setOpaque(false);
        content.add(kpis, BorderLayout.NORTH);

        JTable buses = new JTable(busModel);
        UITheme.styleTable(buses);
        JTable breakdown = new JTable(breakdownModel);
        UITheme.styleTable(breakdown);
        JTable trips = new JTable(tripModel);
        UITheme.styleTable(trips);
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(UITheme.BODY_FONT);
        tabs.addTab("Bus performance", new JScrollPane(buses));
        tabs.addTab("Income by route / role", new JScrollPane(breakdown));
        tabs.addTab("Trip details", new JScrollPane(trips));
        JPanel tableCard = UITheme.card();
        tableCard.add(tabs, BorderLayout.CENTER);
        content.add(tableCard, BorderLayout.CENTER);
        add(content, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 14, 14));
        actions.setOpaque(false);
        var refresh = UITheme.button("Refresh");
        refresh.setToolTipText("Reset and refresh report");
        var home = UITheme.secondaryButton("Home");
        refresh.addActionListener(event -> refreshReport());
        home.addActionListener(event -> WindowNavigation.open(this, new Welcome()));
        actions.add(refresh);
        actions.add(home);
        add(actions, BorderLayout.SOUTH);
        refreshReport();
        setLocationRelativeTo(null);
    }

    private void refreshReport() {
        NumberFormat number = NumberFormat.getIntegerInstance(Locale.US);
        double revenue = CampusDataStore.totalRevenue();
        int seatsSold = CampusDataStore.totalSeatsSold();
        String popular = CampusDataStore.routes.stream()
                .max((left, right) -> Long.compare(bookingsForRoute(left.summary()), bookingsForRoute(right.summary())))
                .map(route -> route.to + " (" + bookingsForRoute(route.summary()) + ")").orElse("—");
        kpis.removeAll();
        addKpi("Total revenue collected", number.format(Math.round(revenue)) + " RWF");
        addKpi("Tickets / seats sold", number.format(seatsSold));
        addKpi("Total bookings", number.format(CampusDataStore.bookings.size()));
        addKpi("Most popular route", popular);
        addKpi("Discount savings given", number.format(Math.round(CampusDataStore.discountSavings())) + " RWF");

        busModel.setRowCount(0);
        for (CampusDataStore.BusItem bus : CampusDataStore.buses) {
            int sold = CampusDataStore.bookings.stream().filter(item -> item.busPlate.equals(bus.plateNumber))
                    .mapToInt(item -> item.seats).sum();
            int turns = bus.recordedTrips > 0 ? bus.recordedTrips
                    : bus.capacity == 0 ? 0 : (int) Math.ceil((double) sold / bus.capacity);
            double busRevenue = CampusDataStore.bookings.stream().filter(item -> item.busPlate.equals(bus.plateNumber))
                    .mapToDouble(item -> item.totalFare).sum();
            busModel.addRow(new Object[]{bus.plateNumber, bus.driverName, bus.assignedRoute, bus.capacity, sold,
                    turns, number.format(Math.round(busRevenue))});
        }

        breakdownModel.setRowCount(0);
        for (CampusDataStore.RouteItem route : CampusDataStore.routes) {
            int count = 0;
            int sold = 0;
            double income = 0;
            for (CampusDataStore.BookingItem booking : CampusDataStore.bookings) {
                if (booking.routeSummary.equals(route.summary())) {
                    count++;
                    sold += booking.seats * (booking.roundTrip ? 2 : 1);
                    income += booking.totalFare;
                }
            }
            breakdownModel.addRow(new Object[]{"Route", route.summary(), count, sold, number.format(Math.round(income))});
        }
        String[] roles = {"Student", "Lecturer", "Staff", "Visitor / Standard"};
        for (String role : roles) {
            int count = 0;
            int sold = 0;
            double income = 0;
            for (CampusDataStore.BookingItem booking : CampusDataStore.bookings) {
                if (booking.passengerRole.equals(role)) {
                    count++;
                    sold += booking.seats * (booking.roundTrip ? 2 : 1);
                    income += booking.totalFare;
                }
            }
            breakdownModel.addRow(new Object[]{"Role", role, count, sold, number.format(Math.round(income))});
        }
        refreshTripDetails();
        kpis.revalidate();
        kpis.repaint();
    }

    private void refreshTripDetails() {
        tripModel.setRowCount(0);
        DateTimeFormatter time = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        for (CampusDataStore.TripItem trip : CampusDataStore.tripGroups()) {
            List<CampusDataStore.TripItem> assignments = CampusDataStore.assignedBuses(trip);
            List<String> buses = new ArrayList<>();
            for (CampusDataStore.TripItem assignment : assignments) {
                CampusDataStore.BusItem bus = CampusDataStore.findBus(assignment.busPlate);
                buses.add(assignment.busPlate + " / " + assignment.driverName
                        + (bus == null ? "" : " / " + bus.capacity + " seats"));
            }
            List<String> passengers = new ArrayList<>();
            for (CampusDataStore.BookingItem booking : CampusDataStore.bookings) {
                boolean outbound = booking.trip != null && booking.trip.groupId.equals(trip.groupId);
                boolean returning = booking.returnTrip != null && booking.returnTrip.groupId.equals(trip.groupId);
                if (outbound || returning) {
                    String direction = returning ? "return"
                            : booking.roundTrip && CampusDataStore.TripItem.RETURN.equals(trip.tripType)
                            ? "round trip; same bus returns at " + trip.returnTime.format(time) : "outbound";
                    passengers.add(booking.passengerName + " (" + booking.passengerRole + "), "
                            + booking.seats + " seat(s), bus " + booking.busPlate + ", " + direction);
                }
            }
            tripModel.addRow(new Object[]{trip.routeSummary,
                    CampusDataStore.TripItem.RETURN.equals(trip.tripType) ? "Return" : "One-way",
                    trip.departureTime.format(time), trip.endTime.format(time), trip.returnTime.format(time),
                    trip.status, String.join("; ", buses),
                    passengers.isEmpty() ? "No passengers booked" : String.join("; ", passengers),
                    CampusDataStore.seatsBooked(trip), CampusDataStore.remainingSeats(trip)});
        }
    }

    private long bookingsForRoute(String summary) {
        return CampusDataStore.bookings.stream().filter(booking -> booking.routeSummary.equals(summary)).count();
    }

    private void addKpi(String title, String value) {
        JPanel card = UITheme.card();
        card.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        JLabel heading = new JLabel(title);
        heading.setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 28));
        heading.setForeground(UITheme.MUTED);
        JLabel metric = new JLabel("<html><div style='width:170px'>" + value + "</div></html>");
        metric.setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 32));
        metric.setForeground(UITheme.PRIMARY);
        JPanel labels = new JPanel(new BorderLayout(4, 8));
        labels.setOpaque(false);
        labels.add(heading, BorderLayout.NORTH);
        labels.add(metric, BorderLayout.CENTER);
        card.add(labels, BorderLayout.CENTER);
        kpis.add(card);
    }

    private static DefaultTableModel model(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
    }

    public static void main(String[] args) {
        CampusController.initialize();
        SwingUtilities.invokeLater(() -> new ReportsFrame().setVisible(true));
    }
}
