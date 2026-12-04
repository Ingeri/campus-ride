import java.util.ArrayList;
import java.util.List;

public final class CampusDataStore {
    private CampusDataStore() { }

    public static final class RouteItem {
        public String from;
        public String to;
        public double baseFare;

        public RouteItem(String from, String to, double baseFare) {
            this.from = from;
            this.to = to;
            this.baseFare = baseFare;
        }

        public String summary() {
            return from + " -> " + to;
        }

        @Override
        public String toString() {
            return summary() + " (" + Math.round(baseFare) + " RWF)";
        }
    }

    public static final class BusItem {
        public String plateNumber;
        public String driverName;
        public int capacity;
        public String assignedRoute;
        public int recordedTrips;

        public BusItem(String plateNumber, String driverName, int capacity) {
            this(plateNumber, driverName, capacity, "Unassigned", 0);
        }

        public BusItem(String plateNumber, String driverName, int capacity, String assignedRoute) {
            this(plateNumber, driverName, capacity, assignedRoute, 0);
        }

        public BusItem(String plateNumber, String driverName, int capacity, String assignedRoute, int recordedTrips) {
            this.plateNumber = plateNumber;
            this.driverName = driverName;
            this.capacity = capacity;
            this.assignedRoute = assignedRoute;
            this.recordedTrips = recordedTrips;
        }

        @Override
        public String toString() {
            return plateNumber + " (" + capacity + " seats - " + assignedRoute + ")";
        }
    }

    public static final class BookingItem {
        public String passengerName;
        public String passengerRole;
        public String routeSummary;
        public String busPlate;
        public int seats;
        public boolean roundTrip;
        public double totalFare;

        public BookingItem(String passengerName, String routeSummary, String busPlate,
                           int seats, boolean roundTrip, double totalFare) {
            this(passengerName, "Visitor / Standard", routeSummary, busPlate, seats, roundTrip, totalFare);
        }

        public BookingItem(String passengerName, String passengerRole, String routeSummary, String busPlate,
                           int seats, boolean roundTrip, double totalFare) {
            this.passengerName = passengerName;
            this.passengerRole = passengerRole;
            this.routeSummary = routeSummary;
            this.busPlate = busPlate;
            this.seats = seats;
            this.roundTrip = roundTrip;
            this.totalFare = totalFare;
        }
    }

    public static final List<RouteItem> routes = new ArrayList<>();
    public static final List<BusItem> buses = new ArrayList<>();
    public static final List<BookingItem> bookings = new ArrayList<>();

    static {
        seedDefaults();
        Database.load();
    }

    static void seedDefaults() {
        RouteItem downtown = new RouteItem("Campus Gate", "Downtown", 300);
        RouteItem nyabugogo = new RouteItem("Campus Gate", "Nyabugogo", 400);
        RouteItem kimironko = new RouteItem("Campus Gate", "Kimironko", 500);
        RouteItem remera = new RouteItem("Campus Gate", "Remera", 350);
        RouteItem heights = new RouteItem("Campus Gate", "Kigali Heights", 450);
        RouteItem kacyiru = new RouteItem("Campus Gate", "Kacyiru", 350);
        RouteItem busogo = new RouteItem("Campus Gate", "Gisozi", 400);
        routes.add(downtown);
        routes.add(nyabugogo);
        routes.add(kimironko);
        routes.add(remera);
        routes.add(heights);
        routes.add(kacyiru);
        routes.add(busogo);

        buses.add(new BusItem("RAD 324 C", "Jean Claude", 40, downtown.summary(), 6));
        buses.add(new BusItem("RAD 412 B", "Aline Mukamana", 35, nyabugogo.summary(), 5));
        buses.add(new BusItem("RAD 789 C", "Eric Niyonzima", 30, kimironko.summary(), 4));
        buses.add(new BusItem("RAE 105 A", "Diane Uwase", 50, remera.summary(), 3));
        buses.add(new BusItem("RAF 618 D", "Patrick Habimana", 45, heights.summary(), 5));
        buses.add(new BusItem("RAC 203 F", "Alice Ingabire", 32, kacyiru.summary(), 2));

        bookings.add(new BookingItem("Samuel Nkurunziza", "Student", downtown.summary(), "RAD 324 C", 2, false, 480));
        bookings.add(new BookingItem("Grace Uwamahoro", "Lecturer", downtown.summary(), "RAD 324 C", 1, true, 510));
        bookings.add(new BookingItem("Emmanuel Hakizimana", "Staff", nyabugogo.summary(), "RAD 412 B", 1, false, 360));
        bookings.add(new BookingItem("Chantal Mukamana", "Visitor / Standard", nyabugogo.summary(), "RAD 412 B", 2, true, 1600));
        bookings.add(new BookingItem("David Mugenzi", "Student", kimironko.summary(), "RAD 789 C", 3, false, 1200));
        bookings.add(new BookingItem("Beata Nyirahabimana", "Lecturer", remera.summary(), "RAE 105 A", 1, true, 595));
        bookings.add(new BookingItem("Claude Niyitegeka", "Staff", heights.summary(), "RAF 618 D", 2, false, 810));
        bookings.add(new BookingItem("Olive Mukamana", "Visitor / Standard", kacyiru.summary(), "RAC 203 F", 1, false, 350));
    }

    public static RouteItem findRoute(String summary) {
        for (RouteItem route : routes) {
            if (route.summary().equals(summary)) {
                return route;
            }
        }
        return null;
    }

    public static BusItem findBus(String plateNumber) {
        for (BusItem bus : buses) {
            if (bus.plateNumber.equals(plateNumber)) {
                return bus;
            }
        }
        return null;
    }

    public static int seatsBooked(String busPlate, String routeSummary) {
        int booked = 0;
        for (BookingItem booking : bookings) {
            if (booking.busPlate.equals(busPlate) && booking.routeSummary.equals(routeSummary)) {
                booked += booking.seats;
            }
        }
        return booked;
    }

    public static double discountMultiplier(String role) {
        if ("Student".equals(role)) return 0.80;
        if ("Lecturer".equals(role)) return 0.85;
        if ("Staff".equals(role)) return 0.90;
        return 1.0;
    }

    public static double totalRevenue() {
        return bookings.stream().mapToDouble(booking -> booking.totalFare).sum();
    }

    public static int totalSeatsSold() {
        return bookings.stream().mapToInt(booking -> booking.seats * (booking.roundTrip ? 2 : 1)).sum();
    }

    public static double discountSavings() {
        double savings = 0;
        for (BookingItem booking : bookings) {
            double multiplier = discountMultiplier(booking.passengerRole);
            if (multiplier < 1.0) {
                savings += booking.totalFare * (1.0 / multiplier - 1.0);
            }
        }
        return savings;
    }

    public static double routeFare(String routeSummary) {
        RouteItem route = findRoute(routeSummary);
        return route == null ? 0 : route.baseFare;
    }
}
