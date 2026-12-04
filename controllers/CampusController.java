package controllers;

import models.CampusDataStore;
import models.CampusRepository;
import models.Database;

/** Coordinates application startup and persistence for the Swing views. */
public final class CampusController {
    private static final CampusRepository repository = new Database();
    private static boolean initialized;
    private static boolean databaseAvailable;
    private static boolean saveWarningShown;

    private CampusController() { }

    public static synchronized void initialize() {
        if (initialized) return;
        databaseAvailable = repository.load();
        initialized = true;
        if (!databaseAvailable) {
            System.err.println("MySQL storage is disabled. Start the app with ./run.sh to include Connector/J, then check MySQL and CAMPUS_DB_URL, CAMPUS_DB_USER, and CAMPUS_DB_PASSWORD.");
        }
    }

    public static synchronized void addBus(CampusDataStore.BusItem bus) {
        initialize();
        CampusDataStore.buses.add(bus);
        saveChanges();
    }

    public static synchronized void addRoute(CampusDataStore.RouteItem route, CampusDataStore.BusItem assignedBus) {
        initialize();
        CampusDataStore.routes.add(route);
        if (assignedBus != null) assignedBus.assignedRoute = route.summary();
        saveChanges();
    }

    public static synchronized void assignBus(CampusDataStore.RouteItem route, CampusDataStore.BusItem assignedBus) {
        initialize();
        for (CampusDataStore.BusItem bus : CampusDataStore.buses) {
            if (route.summary().equals(bus.assignedRoute)) bus.assignedRoute = "Unassigned";
        }
        if (assignedBus != null) assignedBus.assignedRoute = route.summary();
        saveChanges();
    }

    public static synchronized void addBooking(CampusDataStore.BookingItem booking) {
        initialize();
        CampusDataStore.bookings.add(booking);
        saveChanges();
    }

    public static synchronized void updateRoute(CampusDataStore.RouteItem route, String from, String to,
                                                 double fare, CampusDataStore.BusItem assignedBus) {
        initialize();
        String oldSummary = route.summary();
        route.from = from;
        route.to = to;
        route.baseFare = fare;
        for (CampusDataStore.BusItem bus : CampusDataStore.buses) {
            if (oldSummary.equals(bus.assignedRoute)) bus.assignedRoute = "Unassigned";
        }
        if (assignedBus != null) assignedBus.assignedRoute = route.summary();
        for (CampusDataStore.BookingItem booking : CampusDataStore.bookings) {
            if (oldSummary.equals(booking.routeSummary)) {
                booking.routeSummary = route.summary();
                booking.totalFare = fare * booking.seats * CampusDataStore.discountMultiplier(booking.passengerRole)
                        * (booking.roundTrip ? 2 : 1);
            }
        }
        saveChanges();
    }

    public static synchronized void deleteRoute(CampusDataStore.RouteItem route) {
        initialize();
        String summary = route.summary();
        CampusDataStore.routes.remove(route);
        CampusDataStore.buses.stream().filter(bus -> summary.equals(bus.assignedRoute))
                .forEach(bus -> bus.assignedRoute = "Unassigned");
        CampusDataStore.bookings.removeIf(booking -> summary.equals(booking.routeSummary));
        saveChanges();
    }

    public static synchronized void updateBus(CampusDataStore.BusItem bus, String plate, String driver,
                                               int capacity, String assignedRoute) {
        initialize();
        String oldPlate = bus.plateNumber;
        bus.plateNumber = plate;
        bus.driverName = driver;
        bus.capacity = capacity;
        bus.assignedRoute = assignedRoute;
        if (!oldPlate.equals(plate)) {
            for (CampusDataStore.BookingItem booking : CampusDataStore.bookings) {
                if (oldPlate.equals(booking.busPlate)) booking.busPlate = plate;
            }
        }
        saveChanges();
    }

    public static synchronized void deleteBus(CampusDataStore.BusItem bus) {
        initialize();
        String plate = bus.plateNumber;
        CampusDataStore.buses.remove(bus);
        CampusDataStore.bookings.removeIf(booking -> plate.equals(booking.busPlate));
        saveChanges();
    }

    public static synchronized void updateBooking(CampusDataStore.BookingItem booking, String name, String role,
                                                   CampusDataStore.RouteItem route, CampusDataStore.BusItem bus,
                                                   int seats, boolean roundTrip) {
        initialize();
        booking.passengerName = name;
        booking.passengerRole = role;
        booking.routeSummary = route.summary();
        booking.busPlate = bus.plateNumber;
        booking.seats = seats;
        booking.roundTrip = roundTrip;
        booking.totalFare = route.baseFare * seats * CampusDataStore.discountMultiplier(role) * (roundTrip ? 2 : 1);
        saveChanges();
    }

    public static synchronized void deleteBooking(CampusDataStore.BookingItem booking) {
        initialize();
        CampusDataStore.bookings.remove(booking);
        saveChanges();
    }

    private static void saveChanges() {
        if (databaseAvailable && !repository.save() && !saveWarningShown) {
            saveWarningShown = true;
            System.err.println("Could not save to MySQL. Check the database connection and credentials.");
        }
    }
}
