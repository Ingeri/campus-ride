package models;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.Map;
import java.util.LinkedHashMap;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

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
        public String status;

        public BusItem(String plateNumber, String driverName, int capacity) {
            this(plateNumber, driverName, capacity, "Unassigned", 0);
        }

        public BusItem(String plateNumber, String driverName, int capacity, String assignedRoute) {
            this(plateNumber, driverName, capacity, assignedRoute, 0);
        }

        public BusItem(String plateNumber, String driverName, int capacity, String assignedRoute, int recordedTrips) {
            this(plateNumber, driverName, capacity, assignedRoute, recordedTrips, "ACTIVE");
        }

        public BusItem(String plateNumber, String driverName, int capacity, String assignedRoute, int recordedTrips, String status) {
            this.plateNumber = plateNumber;
            this.driverName = driverName;
            this.capacity = capacity;
            this.assignedRoute = assignedRoute;
            this.recordedTrips = recordedTrips;
            this.status = status;
        }

        @Override
        public String toString() {
            return plateNumber + " (" + capacity + " seats - " + assignedRoute + ")";
        }
    }

    public static final class DriverItem {
        public String fullName;
        public String licenseNumber;
        public String phone;
        public String status;

        public DriverItem(String fullName, String licenseNumber, String phone, String status) {
            this.fullName = fullName;
            this.licenseNumber = licenseNumber;
            this.phone = phone;
            this.status = status;
        }

        @Override public String toString() { return fullName + " · " + licenseNumber; }
    }

    public static final class TripItem {
        public static final String ONE_WAY = "ONE_WAY";
        public static final String RETURN = "RETURN";

        public int id;
        public String groupId;
        public String routeSummary;
        public String busPlate;
        public String driverName;
        public LocalDateTime departureTime;
        public LocalDateTime endTime;
        public LocalDateTime returnTime;
        public String tripType;
        public String status;

        public TripItem(int id, String routeSummary, String busPlate, String driverName,
                        LocalDateTime departureTime, String status) {
            this(id, routeSummary, busPlate, driverName, departureTime,
                    departureTime.plusHours(1), departureTime.plusMinutes(90), ONE_WAY, status);
        }

        public TripItem(int id, String routeSummary, String busPlate, String driverName,
                        LocalDateTime departureTime, LocalDateTime endTime, LocalDateTime returnTime,
                        String tripType, String status) {
            this(id, UUID.randomUUID().toString(), routeSummary, busPlate, driverName,
                    departureTime, endTime, returnTime, tripType, status);
        }

        public TripItem(int id, String groupId, String routeSummary, String busPlate, String driverName,
                        LocalDateTime departureTime, LocalDateTime endTime, LocalDateTime returnTime,
                        String tripType, String status) {
            this.id = id;
            this.groupId = groupId;
            this.routeSummary = routeSummary;
            this.busPlate = busPlate;
            this.driverName = driverName;
            this.departureTime = departureTime;
            this.endTime = endTime;
            this.returnTime = returnTime;
            this.tripType = tripType;
            this.status = status;
        }

        @Override public String toString() {
            int busCount = assignedBuses(this).size();
            return departureTime.format(DateTimeFormatter.ofPattern("EEE, dd MMM · HH:mm")) + "–"
                    + endTime.format(DateTimeFormatter.ofPattern("HH:mm")) + " | "
                    + routeSummary + " | " + busCount + (busCount == 1 ? " bus" : " buses");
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
        public TripItem trip;
        public TripItem returnTrip;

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
    public static final List<DriverItem> drivers = new ArrayList<>();
    public static final List<TripItem> trips = new ArrayList<>();
    public static final List<BookingItem> bookings = new ArrayList<>();

    static {
        seedDefaults();
    }

    static void seedDefaults() {
        RouteItem downtown = new RouteItem("Campus Gate", "Downtown", 300);
        RouteItem nyabugogo = new RouteItem("Campus Gate", "Nyabugogo", 400);
        RouteItem kimironko = new RouteItem("Campus Gate", "Kimironko", 500);
        RouteItem remera = new RouteItem("Campus Gate", "Remera", 350);
        RouteItem heights = new RouteItem("Campus Gate", "Kigali Heights", 450);
        RouteItem kacyiru = new RouteItem("Campus Gate", "Kacyiru", 350);
        RouteItem busogo = new RouteItem("Campus Gate", "Gisozi", 400);
        RouteItem downtownReturn = new RouteItem("Downtown", "Campus Gate", 300);
        routes.add(downtown);
        routes.add(nyabugogo);
        routes.add(kimironko);
        routes.add(remera);
        routes.add(heights);
        routes.add(kacyiru);
        routes.add(busogo);
        routes.add(downtownReturn);

        drivers.add(new DriverItem("Jean Claude", "DL-1001", "+250 788 100 001", "ACTIVE"));
        drivers.add(new DriverItem("Aline Mukamana", "DL-1002", "+250 788 100 002", "ACTIVE"));
        drivers.add(new DriverItem("Eric Niyonzima", "DL-1003", "+250 788 100 003", "ACTIVE"));
        drivers.add(new DriverItem("Diane Uwase", "DL-1004", "+250 788 100 004", "ACTIVE"));
        drivers.add(new DriverItem("Patrick Habimana", "DL-1005", "+250 788 100 005", "ACTIVE"));
        drivers.add(new DriverItem("Alice Ingabire", "DL-1006", "+250 788 100 006", "ACTIVE"));
        drivers.add(new DriverItem("Emmanuel Mugisha", "DL-1007", "+250 788 100 007", "ACTIVE"));
        drivers.add(new DriverItem("Mutesi Aurore", "DL-1008", "+250 788 100 008", "ACTIVE"));
        drivers.add(new DriverItem("Jeannette Uwera", "DL-1009", "+250 788 100 009", "ACTIVE"));

        buses.add(new BusItem("RAD 324 C", "Jean Claude", 40, downtown.summary(), 0));
        buses.add(new BusItem("RAD 412 B", "Aline Mukamana", 35, nyabugogo.summary(), 0));
        buses.add(new BusItem("RAD 789 C", "Eric Niyonzima", 30, kimironko.summary(), 0));
        buses.add(new BusItem("RAE 105 A", "Diane Uwase", 50, remera.summary(), 0));
        buses.add(new BusItem("RAF 618 D", "Patrick Habimana", 45, heights.summary(), 0));
        buses.add(new BusItem("RAC 203 F", "Alice Ingabire", 32, kacyiru.summary(), 0));
        buses.add(new BusItem("RAE 224 B", "Emmanuel Mugisha", 36, downtown.summary(), 0));
        buses.add(new BusItem("RAD 556 E", "Mutesi Aurore", 42, nyabugogo.summary(), 0));
        buses.add(new BusItem("RAA 101 A", "Jeannette Uwera", 34, downtownReturn.summary(), 0));

        LocalDateTime firstDeparture = LocalDateTime.now().plusDays(1).withHour(8).withMinute(0).withSecond(0).withNano(0);
        int tripId = 1;
        Map<String, String> groupIds = new LinkedHashMap<>();
        for (BusItem bus : buses) {
            String firstKey = bus.assignedRoute + "|" + firstDeparture;
            LocalDateTime secondDeparture = firstDeparture.plusHours(4);
            String secondKey = bus.assignedRoute + "|" + secondDeparture;
            String firstGroup = groupIds.computeIfAbsent(firstKey, ignored -> UUID.randomUUID().toString());
            String secondGroup = groupIds.computeIfAbsent(secondKey, ignored -> UUID.randomUUID().toString());
            TripItem first = new TripItem(tripId++, firstGroup, bus.assignedRoute, bus.plateNumber, bus.driverName, firstDeparture,
                    firstDeparture.plusHours(1), firstDeparture.plusMinutes(90), TripItem.ONE_WAY, "SCHEDULED");
            TripItem second = new TripItem(tripId++, secondGroup, bus.assignedRoute, bus.plateNumber, bus.driverName, secondDeparture,
                    secondDeparture.plusHours(1), secondDeparture.plusMinutes(90), TripItem.ONE_WAY, "SCHEDULED");
            trips.add(first);
            trips.add(second);
        }

        addSampleBooking("Samuel Nkurunziza", "Student", downtown.summary(), "RAD 324 C", 2, false, 480);
        addSampleBooking("Grace Uwamahoro", "Lecturer", downtown.summary(), "RAD 324 C", 1, false, 255);
        addSampleBooking("Emmanuel Hakizimana", "Staff", nyabugogo.summary(), "RAD 412 B", 1, false, 360);
        addSampleBooking("Chantal Mukamana", "Visitor / Standard", nyabugogo.summary(), "RAD 412 B", 2, false, 800);
        addSampleBooking("David Mugenzi", "Student", kimironko.summary(), "RAD 789 C", 3, false, 1200);
        addSampleBooking("Beata Nyirahabimana", "Lecturer", remera.summary(), "RAE 105 A", 1, false, 297.5);
        addSampleBooking("Claude Niyitegeka", "Staff", heights.summary(), "RAF 618 D", 2, false, 810);
        addSampleBooking("Olive Mukamana", "Visitor / Standard", kacyiru.summary(), "RAC 203 F", 1, false, 350);
        BookingItem roundTrip = new BookingItem("Diane Uwamariya", "Student", downtown.summary(),
                "RAD 324 C", 1, true, 480);
        roundTrip.trip = trips.stream().filter(trip -> trip.routeSummary.equals(downtown.summary())
                && trip.busPlate.equals("RAD 324 C")).findFirst().orElse(null);
        roundTrip.returnTrip = trips.stream().filter(trip -> trip.routeSummary.equals(downtownReturn.summary())
                && trip.departureTime.isAfter(roundTrip.trip.departureTime)).findFirst().orElse(null);
        bookings.add(roundTrip);
    }

    private static void addSampleBooking(String name, String role, String route, String plate,
                                         int seats, boolean roundTrip, double fare) {
        BookingItem booking = new BookingItem(name, role, route, plate, seats, roundTrip, fare);
        booking.trip = trips.stream().filter(t -> t.routeSummary.equals(route) && t.busPlate.equals(plate))
                .findFirst().orElse(null);
        bookings.add(booking);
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

    public static int seatsBooked(TripItem trip) {
        return bookings.stream().filter(booking -> booking.trip != null && booking.trip.groupId.equals(trip.groupId)
                        || booking.returnTrip != null && booking.returnTrip.groupId.equals(trip.groupId))
                .mapToInt(booking -> booking.seats).sum();
    }

    public static int remainingSeats(TripItem trip) {
        int capacity = assignedBuses(trip).stream().mapToInt(item -> {
            BusItem bus = findBus(item.busPlate);
            return bus == null || !"ACTIVE".equals(bus.status) ? 0 : bus.capacity;
        }).sum();
        return Math.max(0, capacity - seatsBooked(trip));
    }

    public static List<TripItem> assignedBuses(TripItem trip) {
        return trips.stream().filter(item -> item.groupId.equals(trip.groupId)).toList();
    }

    public static List<TripItem> tripGroups() {
        Map<String, TripItem> groups = new LinkedHashMap<>();
        for (TripItem trip : trips) groups.putIfAbsent(trip.groupId, trip);
        return List.copyOf(groups.values());
    }

    public static int remainingSeatsOnBus(TripItem trip) {
        BusItem bus = findBus(trip.busPlate);
        if (bus == null || !"ACTIVE".equals(bus.status)) return 0;
        int booked = bookings.stream()
                .filter(booking -> booking.trip == trip || booking.returnTrip == trip)
                .mapToInt(booking -> booking.seats).sum();
        return Math.max(0, bus.capacity - booked);
    }

    public static int largestAvailableBusCapacity(TripItem trip) {
        return assignedBuses(trip).stream().mapToInt(CampusDataStore::remainingSeatsOnBus).max().orElse(0);
    }

    public static List<TripItem> possibleReturnTrips(TripItem outbound) {
        RouteItem outboundRoute = findRoute(outbound.routeSummary);
        if (outboundRoute == null) return List.of();
        RouteItem reverse = routes.stream().filter(route -> route.from.equals(outboundRoute.to)
                && route.to.equals(outboundRoute.from)).findFirst().orElse(null);
        if (reverse == null) return List.of();
        return tripGroups().stream().filter(trip -> trip.routeSummary.equals(reverse.summary())
                && trip.departureTime.isAfter(outbound.departureTime)
                && trip.departureTime.isAfter(LocalDateTime.now())
                && ("SCHEDULED".equals(trip.status) || "BOARDING".equals(trip.status))
                && remainingSeats(trip) > 0).toList();
    }

    public static double bookingFare(TripItem outbound, TripItem returnTrip, int seats, String role) {
        double fare = routeFare(outbound.routeSummary);
        if (returnTrip != null) fare += routeFare(returnTrip.routeSummary);
        return fare * seats * discountMultiplier(role);
    }

    public static int tripCount(String busPlate) {
        return (int) trips.stream().filter(trip -> trip.busPlate.equals(busPlate)
                && !"CANCELLED".equals(trip.status)).count();
    }

    public static int completedTripCount(String busPlate) {
        return (int) trips.stream().filter(trip -> trip.busPlate.equals(busPlate)
                && "COMPLETED".equals(trip.status)).count();
    }

    public static String busesOnRoute(String routeSummary) {
        return buses.stream().filter(bus -> routeSummary.equals(bus.assignedRoute))
                .map(bus -> bus.plateNumber).distinct().reduce((a, b) -> a + ", " + b).orElse("No buses assigned");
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
