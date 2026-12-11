package controllers;

import models.CampusDataStore;
import models.CampusRepository;
import models.Database;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.time.LocalDateTime;

/** Coordinates application startup and persistence for the Swing views. */
public final class CampusController {
    private static final CampusRepository repository = new Database();
    private static boolean initialized;
    private static boolean databaseAvailable;
    private static String persistenceError;
    private static Timer completionMonitor;

    private CampusController() { }

    public static synchronized void initialize() {
        if (initialized) return;
        databaseAvailable = repository.load();
        initialized = true;
        if (!databaseAvailable) {
            persistenceError = "Cannot connect to the Campus Ride database. Check that MySQL is running and "
                    + "CAMPUS_DB_URL, CAMPUS_DB_USER, and CAMPUS_DB_PASSWORD are configured, and that schema.sql "
                    + "has been imported. For an existing database, run migration_v3.sql. Then restart the app.";
            System.err.println(persistenceError);
        } else if (completeDueTrips()) {
            SwingUtilities.invokeLater(CampusController::startCompletionMonitor);
        }
    }

    public static synchronized String persistenceError() {
        initialize();
        return persistenceError;
    }

    private static boolean ensureDatabase() {
        initialize();
        if (!databaseAvailable) {
            return false;
        }
        persistenceError = null;
        return true;
    }

    private static synchronized void startCompletionMonitor() {
        if (completionMonitor != null || !databaseAvailable) return;
        completionMonitor = new Timer(30_000, event -> {
            if (!completeDueTrips()) {
                completionMonitor.stop();
                completionMonitor = null;
                JOptionPane.showMessageDialog(null, persistenceError,
                        "Trip completion could not be saved", JOptionPane.ERROR_MESSAGE);
            }
        });
        completionMonitor.start();
    }

    public static synchronized boolean completeDueTrips() {
        if (!ensureDatabase()) return false;
        LocalDateTime now = LocalDateTime.now();
        boolean changed = false;
        for (CampusDataStore.TripItem trip : CampusDataStore.trips) {
            if (!"COMPLETED".equals(trip.status) && !"CANCELLED".equals(trip.status)
                    && !trip.endTime.isAfter(now)) {
                trip.status = "COMPLETED";
                changed = true;
            }
        }
        if (!changed) return true;
        for (CampusDataStore.BusItem bus : CampusDataStore.buses) {
            bus.recordedTrips = CampusDataStore.completedTripCount(bus.plateNumber);
        }
        return saveChanges();
    }

    public static synchronized boolean isTripSlotAvailable(String busPlate, String driverName,
                                                            LocalDateTime startTime, LocalDateTime returnTime) {
        return startTime != null && returnTime != null && returnTime.isAfter(startTime)
                && CampusDataStore.trips.stream().noneMatch(existing ->
                (existing.busPlate.equals(busPlate) || existing.driverName.equals(driverName))
                        && tripsOverlap(existing, startTime, returnTime));
    }

    public static synchronized boolean addBus(CampusDataStore.BusItem bus) {
        if (!ensureDatabase()) return false;
        if (CampusDataStore.findBus(bus.plateNumber) != null) return false;
        if (!"Unassigned".equals(bus.driverName)) {
            boolean duplicateDriver = CampusDataStore.buses.stream().anyMatch(existing -> existing.driverName.equals(bus.driverName));
            if (duplicateDriver || CampusDataStore.drivers.stream().noneMatch(driver -> driver.fullName.equals(bus.driverName)
                    && "ACTIVE".equals(driver.status))) return false;
        }
        CampusDataStore.buses.add(bus);
        return saveChanges();
    }

    public static synchronized boolean addDriver(CampusDataStore.DriverItem driver) {
        if (!ensureDatabase()) return false;
        if (CampusDataStore.drivers.stream().anyMatch(existing -> existing.licenseNumber.equalsIgnoreCase(driver.licenseNumber)
                || existing.fullName.equalsIgnoreCase(driver.fullName))) return false;
        CampusDataStore.drivers.add(driver);
        return saveChanges();
    }

    public static synchronized boolean updateDriver(CampusDataStore.DriverItem driver, String fullName,
                                                     String licenseNumber, String phone) {
        if (!ensureDatabase()) return false;
        if (CampusDataStore.drivers.stream().anyMatch(existing -> existing != driver
                && (existing.licenseNumber.equalsIgnoreCase(licenseNumber)
                || existing.fullName.equalsIgnoreCase(fullName)))) return false;

        String oldName = driver.fullName;
        driver.fullName = fullName;
        driver.licenseNumber = licenseNumber;
        driver.phone = phone;
        for (CampusDataStore.BusItem bus : CampusDataStore.buses) {
            if (bus.driverName.equals(oldName)) bus.driverName = fullName;
        }
        for (CampusDataStore.TripItem trip : CampusDataStore.trips) {
            if (trip.driverName.equals(oldName)) trip.driverName = fullName;
        }
        return saveChanges();
    }

    public static synchronized boolean setDriverStatus(CampusDataStore.DriverItem driver, String status) {
        if (!ensureDatabase()) return false;
        LocalDateTime now = LocalDateTime.now();
        if ("INACTIVE".equals(status) && CampusDataStore.trips.stream().anyMatch(trip ->
                trip.driverName.equals(driver.fullName) && reservesVehicle(trip, now))) return false;
        driver.status = status;
        return saveChanges();
    }

    public static synchronized boolean assignDriver(CampusDataStore.BusItem bus, CampusDataStore.DriverItem driver) {
        if (!ensureDatabase()) return false;
        boolean alreadyAssigned = CampusDataStore.buses.stream()
                .anyMatch(other -> other != bus && other.driverName.equals(driver.fullName));
        if (alreadyAssigned || !"ACTIVE".equals(driver.status)) return false;
        bus.driverName = driver.fullName;
        return saveChanges();
    }

    public static synchronized boolean addTrip(CampusDataStore.TripItem trip) {
        if (!ensureDatabase()) return false;
        if (!completeDueTrips()) return false;
        LocalDateTime now = LocalDateTime.now();
        CampusDataStore.BusItem bus = CampusDataStore.findBus(trip.busPlate);
        if (bus == null || !"ACTIVE".equals(bus.status)) return false;
        CampusDataStore.DriverItem driver = CampusDataStore.drivers.stream()
                .filter(item -> item.fullName.equals(trip.driverName)).findFirst().orElse(null);
        if (driver == null || !"ACTIVE".equals(driver.status)
                || !trip.departureTime.isAfter(now)
                || !trip.endTime.isAfter(trip.departureTime)
                || !trip.returnTime.isAfter(trip.endTime)
                || !(CampusDataStore.TripItem.ONE_WAY.equals(trip.tripType)
                || CampusDataStore.TripItem.RETURN.equals(trip.tripType))) return false;
        if ((!"Unassigned".equals(bus.assignedRoute) && !trip.routeSummary.equals(bus.assignedRoute))
                || !trip.driverName.equals(bus.driverName)) return false;
        if (!isTripSlotAvailable(trip.busPlate, trip.driverName, trip.departureTime, trip.returnTime)) return false;
        if ("Unassigned".equals(bus.assignedRoute)) bus.assignedRoute = trip.routeSummary;
        CampusDataStore.trips.add(trip);
        return saveChanges();
    }

    public static synchronized boolean updateTripStatus(CampusDataStore.TripItem trip, String status) {
        if (!ensureDatabase()) return false;
        boolean wasCompleted = "COMPLETED".equals(trip.status);
        if (!completeDueTrips()) return false;
        if (!wasCompleted && "COMPLETED".equals(trip.status)) return true;
        String expectedNext = switch (trip.status) {
            case "SCHEDULED" -> "BOARDING";
            case "BOARDING" -> "DEPARTED";
            case "DEPARTED" -> "COMPLETED";
            default -> "";
        };
        if (!"CANCELLED".equals(status) && !status.equals(expectedNext)) return false;
        LocalDateTime now = LocalDateTime.now();
        if ("DEPARTED".equals(status) && trip.departureTime.isAfter(now)) return false;
        if ("COMPLETED".equals(status) && trip.endTime.isAfter(now)) return false;
        if ("CANCELLED".equals(status) && CampusDataStore.seatsBooked(trip) > 0) return false;
        if ("CANCELLED".equals(status) && ("COMPLETED".equals(trip.status) || "CANCELLED".equals(trip.status))) return false;
        trip.status = status;
        if ("COMPLETED".equals(status)) {
            CampusDataStore.BusItem bus = CampusDataStore.findBus(trip.busPlate);
            if (bus != null) bus.recordedTrips = CampusDataStore.completedTripCount(bus.plateNumber);
        }
        return saveChanges();
    }

    public static synchronized boolean addBooking(CampusDataStore.BookingItem booking) {
        if (!ensureDatabase()) return false;
        if (!completeDueTrips()) return false;
        if (booking.trip == null || !("SCHEDULED".equals(booking.trip.status) || "BOARDING".equals(booking.trip.status))) return false;
        CampusDataStore.BusItem bus = CampusDataStore.findBus(booking.trip.busPlate);
        if (bus == null || !"ACTIVE".equals(bus.status)
                || booking.trip.departureTime.isBefore(java.time.LocalDateTime.now())) return false;
        if (booking.seats <= 0 || booking.seats > CampusDataStore.remainingSeats(booking.trip)) return false;
        if (booking.roundTrip != (booking.returnTrip != null) || booking.returnTrip == booking.trip) return false;
        if (booking.returnTrip != null) {
            CampusDataStore.BusItem returnBus = CampusDataStore.findBus(booking.returnTrip.busPlate);
            if (!CampusDataStore.possibleReturnTrips(booking.trip).contains(booking.returnTrip)
                    || returnBus == null || !"ACTIVE".equals(returnBus.status)
                    || booking.seats > CampusDataStore.remainingSeats(booking.returnTrip)) return false;
        }
        booking.totalFare = CampusDataStore.bookingFare(booking.trip, booking.returnTrip,
                booking.seats, booking.passengerRole);
        CampusDataStore.bookings.add(booking);
        return saveChanges();
    }

    public static synchronized boolean addRoute(CampusDataStore.RouteItem route, CampusDataStore.BusItem assignedBus) {
        if (!ensureDatabase()) return false;
        CampusDataStore.routes.add(route);
        if (assignedBus != null) assignedBus.assignedRoute = route.summary();
        return saveChanges();
    }

    public static synchronized boolean assignBus(CampusDataStore.RouteItem route, CampusDataStore.BusItem assignedBus) {
        if (!ensureDatabase()) return false;
        if (assignedBus != null) assignedBus.assignedRoute = route.summary();
        return saveChanges();
    }

    public static synchronized boolean updateRoute(CampusDataStore.RouteItem route, String from, String to,
                                                    double fare, CampusDataStore.BusItem assignedBus) {
        if (!ensureDatabase()) return false;
        String oldSummary = route.summary();
        route.from = from;
        route.to = to;
        route.baseFare = fare;
        for (CampusDataStore.BusItem bus : CampusDataStore.buses) {
            if (oldSummary.equals(bus.assignedRoute)) bus.assignedRoute = route.summary();
        }
        if (assignedBus != null) assignedBus.assignedRoute = route.summary();
        for (CampusDataStore.TripItem trip : CampusDataStore.trips) {
            if (oldSummary.equals(trip.routeSummary)) trip.routeSummary = route.summary();
        }
        for (CampusDataStore.BookingItem booking : CampusDataStore.bookings) {
            if (booking.trip != null) {
                booking.routeSummary = booking.trip.routeSummary;
                booking.busPlate = booking.trip.busPlate;
                booking.totalFare = CampusDataStore.bookingFare(booking.trip, booking.returnTrip,
                        booking.seats, booking.passengerRole);
            }
        }
        return saveChanges();
    }

    public static synchronized boolean deleteRoute(CampusDataStore.RouteItem route) {
        if (!ensureDatabase()) return false;
        String summary = route.summary();
        if (CampusDataStore.trips.stream().anyMatch(trip -> summary.equals(trip.routeSummary))) return false;
        CampusDataStore.routes.remove(route);
        CampusDataStore.buses.stream().filter(bus -> summary.equals(bus.assignedRoute))
                .forEach(bus -> bus.assignedRoute = "Unassigned");
        var tripsToDelete = CampusDataStore.trips.stream().filter(trip -> summary.equals(trip.routeSummary)).toList();
        CampusDataStore.bookings.removeIf(booking -> tripsToDelete.contains(booking.trip));
        CampusDataStore.trips.removeAll(tripsToDelete);
        CampusDataStore.bookings.removeIf(booking -> summary.equals(booking.routeSummary));
        return saveChanges();
    }

    public static synchronized boolean updateBus(CampusDataStore.BusItem bus, String plate, String driver,
                                                  int capacity, String assignedRoute, String status) {
        if (!ensureDatabase()) return false;
        LocalDateTime now = LocalDateTime.now();
        boolean hasUpcomingTrips = CampusDataStore.trips.stream().anyMatch(trip ->
                trip.busPlate.equals(bus.plateNumber) && reservesVehicle(trip, now));
        if (hasUpcomingTrips && (!driver.equals(bus.driverName) || !assignedRoute.equals(bus.assignedRoute))) return false;
        if (!"ACTIVE".equals(status) && CampusDataStore.trips.stream().anyMatch(trip ->
                trip.busPlate.equals(bus.plateNumber) && reservesVehicle(trip, now))) return false;
        if (!"Unassigned".equals(driver)) {
            boolean driverInUse = CampusDataStore.buses.stream().anyMatch(other -> other != bus && other.driverName.equals(driver));
            boolean driverActive = driver.equals(bus.driverName) || CampusDataStore.drivers.stream()
                    .anyMatch(item -> item.fullName.equals(driver) && "ACTIVE".equals(item.status));
            if (driverInUse || !driverActive) return false;
        }
        String oldPlate = bus.plateNumber;
        bus.plateNumber = plate;
        bus.driverName = driver;
        bus.capacity = capacity;
        bus.assignedRoute = assignedRoute;
        bus.status = status;
        if (!oldPlate.equals(plate)) {
            for (CampusDataStore.BookingItem booking : CampusDataStore.bookings) {
                if (oldPlate.equals(booking.busPlate)) booking.busPlate = plate;
            }
            for (CampusDataStore.TripItem trip : CampusDataStore.trips) {
                if (oldPlate.equals(trip.busPlate)) trip.busPlate = plate;
            }
        }
        return saveChanges();
    }

    public static synchronized boolean deleteBus(CampusDataStore.BusItem bus) {
        if (!ensureDatabase()) return false;
        String plate = bus.plateNumber;
        if (CampusDataStore.trips.stream().anyMatch(trip -> plate.equals(trip.busPlate))) return false;
        CampusDataStore.buses.remove(bus);
        CampusDataStore.bookings.removeIf(booking -> plate.equals(booking.busPlate));
        return saveChanges();
    }

    public static synchronized boolean updateBooking(CampusDataStore.BookingItem booking, String name, String role,
                                                      CampusDataStore.TripItem trip, CampusDataStore.TripItem returnTrip,
                                                      int seats, boolean roundTrip) {
        if (!ensureDatabase()) return false;
        if (trip == null) return false;
        int available = CampusDataStore.remainingSeats(trip);
        if (booking.trip == trip || booking.returnTrip == trip) available += booking.seats;
        if (seats <= 0 || seats > available
                || !("SCHEDULED".equals(trip.status) || "BOARDING".equals(trip.status))) return false;
        int returnAvailable = returnTrip == null ? Integer.MAX_VALUE : CampusDataStore.remainingSeats(returnTrip);
        if ((booking.returnTrip == returnTrip || booking.trip == returnTrip) && returnTrip != null) returnAvailable += booking.seats;
        if (roundTrip != (returnTrip != null) || returnTrip == trip
                || returnTrip != null && (seats > returnAvailable
                || !CampusDataStore.possibleReturnTrips(trip).contains(returnTrip))) return false;
        booking.passengerName = name;
        booking.passengerRole = role;
        booking.trip = trip;
        booking.returnTrip = returnTrip;
        booking.routeSummary = trip.routeSummary;
        booking.busPlate = trip.busPlate;
        booking.seats = seats;
        booking.roundTrip = roundTrip;
        booking.totalFare = CampusDataStore.bookingFare(trip, returnTrip, seats, role);
        return saveChanges();
    }

    public static synchronized boolean deleteBooking(CampusDataStore.BookingItem booking) {
        if (!ensureDatabase()) return false;
        CampusDataStore.bookings.remove(booking);
        return saveChanges();
    }

    private static boolean saveChanges() {
        if (repository.save()) {
            persistenceError = null;
            return true;
        }
        persistenceError = "The change could not be saved to MySQL. Verify the database connection and try again.";
        databaseAvailable = repository.load();
        System.err.println(persistenceError);
        return false;
    }

    private static boolean reservesVehicle(CampusDataStore.TripItem trip, LocalDateTime now) {
        return !"CANCELLED".equals(trip.status) && trip.returnTime.isAfter(now);
    }

    private static boolean tripsOverlap(CampusDataStore.TripItem existing,
                                        LocalDateTime startTime, LocalDateTime returnTime) {
        if ("CANCELLED".equals(existing.status)) return false;
        return existing.departureTime.isBefore(returnTime) && startTime.isBefore(existing.returnTime);
    }
}
