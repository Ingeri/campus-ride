package controllers;

import models.CampusDataStore;
import models.CampusRepository;
import models.Database;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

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
                    + "has been imported. For an existing database, run the required migration scripts. "
                    + "Then restart the app.";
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
        return addTrips(List.of(trip));
    }

    public static synchronized boolean addTrips(List<CampusDataStore.TripItem> newTrips) {
        if (!ensureDatabase()) return false;
        if (!completeDueTrips()) return false;
        if (newTrips.isEmpty()) return false;
        LocalDateTime now = LocalDateTime.now();
        CampusDataStore.TripItem schedule = newTrips.get(0);
        if (!schedule.departureTime.isAfter(now) || !schedule.endTime.isAfter(schedule.departureTime)
                || !schedule.returnTime.isAfter(schedule.endTime)
                || !(CampusDataStore.TripItem.ONE_WAY.equals(schedule.tripType)
                || CampusDataStore.TripItem.RETURN.equals(schedule.tripType))) return false;
        List<String> assignedPlates = new ArrayList<>();
        List<String> assignedDrivers = new ArrayList<>();
        CampusDataStore.TripItem matchingGroup = CampusDataStore.tripGroups().stream()
                .filter(existing -> existing.routeSummary.equals(schedule.routeSummary)
                        && existing.departureTime.equals(schedule.departureTime)
                        && existing.endTime.equals(schedule.endTime)
                        && existing.returnTime.equals(schedule.returnTime)
                        && existing.tripType.equals(schedule.tripType)
                        && !"CANCELLED".equals(existing.status))
                .findFirst().orElse(null);
        String groupId = matchingGroup == null ? UUID.randomUUID().toString() : matchingGroup.groupId;
        String groupStatus = matchingGroup == null ? "SCHEDULED" : matchingGroup.status;
        for (CampusDataStore.TripItem trip : newTrips) {
            if (!trip.routeSummary.equals(schedule.routeSummary)
                    || !trip.departureTime.equals(schedule.departureTime)
                    || !trip.endTime.equals(schedule.endTime)
                    || !trip.returnTime.equals(schedule.returnTime)
                    || !trip.tripType.equals(schedule.tripType)) return false;
            CampusDataStore.BusItem bus = CampusDataStore.findBus(trip.busPlate);
            if (CampusDataStore.findRoute(trip.routeSummary) == null || bus == null
                    || !trip.routeSummary.equals(bus.assignedRoute) || !"ACTIVE".equals(bus.status)
                    || !trip.driverName.equals(bus.driverName)
                    || assignedPlates.contains(trip.busPlate) || assignedDrivers.contains(trip.driverName)
                    || !isTripSlotAvailable(trip.busPlate, trip.driverName, trip.departureTime, trip.returnTime)) {
                return false;
            }
            CampusDataStore.DriverItem driver = CampusDataStore.drivers.stream()
                    .filter(item -> item.fullName.equals(trip.driverName)).findFirst().orElse(null);
            if (driver == null || !"ACTIVE".equals(driver.status)) return false;
            trip.groupId = groupId;
            trip.status = groupStatus;
            assignedPlates.add(trip.busPlate);
            assignedDrivers.add(trip.driverName);
        }
        for (int i = 0; i < newTrips.size(); i++) {
            for (int j = i + 1; j < newTrips.size(); j++) {
                CampusDataStore.TripItem first = newTrips.get(i);
                CampusDataStore.TripItem second = newTrips.get(j);
                if ((first.busPlate.equals(second.busPlate) || first.driverName.equals(second.driverName))
                        && tripsOverlap(first, second.departureTime, second.returnTime)) return false;
            }
        }
        CampusDataStore.trips.addAll(newTrips);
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
        List<CampusDataStore.TripItem> assignments = CampusDataStore.assignedBuses(trip);
        if ("CANCELLED".equals(status) && CampusDataStore.seatsBooked(trip) > 0) return false;
        if ("CANCELLED".equals(status) && ("COMPLETED".equals(trip.status) || "CANCELLED".equals(trip.status))) return false;
        assignments.forEach(item -> item.status = status);
        if ("COMPLETED".equals(status)) {
            assignments.stream().map(item -> CampusDataStore.findBus(item.busPlate))
                    .filter(java.util.Objects::nonNull)
                    .forEach(bus -> bus.recordedTrips = CampusDataStore.completedTripCount(bus.plateNumber));
        }
        return saveChanges();
    }

    public static synchronized boolean updateTripTimes(CampusDataStore.TripItem trip, LocalDateTime departureTime,
                                                        LocalDateTime endTime, LocalDateTime returnTime) {
        if (!ensureDatabase() || !completeDueTrips() || trip == null
                || !("SCHEDULED".equals(trip.status) || "BOARDING".equals(trip.status))
                || departureTime == null || endTime == null || returnTime == null
                || !departureTime.isAfter(LocalDateTime.now())
                || !endTime.isAfter(departureTime) || !returnTime.isAfter(endTime)) return false;

        List<CampusDataStore.TripItem> assignments = CampusDataStore.assignedBuses(trip);
        if (assignments.isEmpty()) return false;
        for (CampusDataStore.TripItem assignment : assignments) {
            boolean conflict = CampusDataStore.trips.stream()
                    .filter(existing -> !existing.groupId.equals(trip.groupId))
                    .anyMatch(existing -> (existing.busPlate.equals(assignment.busPlate)
                            || existing.driverName.equals(assignment.driverName))
                            && tripsOverlap(existing, departureTime, returnTime));
            if (conflict) return false;
        }
        assignments.forEach(assignment -> {
            assignment.departureTime = departureTime;
            assignment.endTime = endTime;
            assignment.returnTime = returnTime;
        });
        return saveChanges();
    }

    public static synchronized boolean addBooking(CampusDataStore.BookingItem booking) {
        if (!ensureDatabase()) return false;
        if (!completeDueTrips()) return false;
        CampusDataStore.TripItem outboundGroup = booking.trip;
        CampusDataStore.TripItem returnGroup = booking.returnTrip;
        if (!canBookOnGroup(outboundGroup) || booking.seats <= 0
                || !validReturnSelection(outboundGroup, returnGroup, booking.roundTrip)) return false;
        CampusDataStore.TripItem outboundAssignment = findAvailableAssignment(outboundGroup, booking.seats, null);
        CampusDataStore.TripItem returnAssignment = returnGroup == null ? null
                : findAvailableAssignment(returnGroup, booking.seats, null);
        if (outboundAssignment == null || returnGroup != null && returnAssignment == null) return false;
        booking.trip = outboundAssignment;
        booking.returnTrip = returnAssignment;
        booking.busPlate = outboundAssignment.busPlate;
        booking.totalFare = CampusDataStore.bookingFare(outboundAssignment, returnAssignment,
                booking.seats, booking.passengerRole, booking.roundTrip);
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
                        booking.seats, booking.passengerRole, booking.roundTrip);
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
        if (seats <= 0 || !canBookOnGroup(trip) || !validReturnSelection(trip, returnTrip, roundTrip)) return false;
        CampusDataStore.TripItem newOutbound = findAvailableAssignment(trip, seats, booking);
        CampusDataStore.TripItem newReturn = returnTrip == null ? null
                : findAvailableAssignment(returnTrip, seats, booking);
        if (newOutbound == null || returnTrip != null && newReturn == null) return false;
        booking.passengerName = name;
        booking.passengerRole = role;
        booking.trip = newOutbound;
        booking.returnTrip = newReturn;
        booking.routeSummary = newOutbound.routeSummary;
        booking.busPlate = newOutbound.busPlate;
        booking.seats = seats;
        booking.roundTrip = roundTrip;
        booking.totalFare = CampusDataStore.bookingFare(newOutbound, newReturn, seats, role, roundTrip);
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

    private static boolean canBookOnGroup(CampusDataStore.TripItem trip) {
        return trip != null && ("SCHEDULED".equals(trip.status) || "BOARDING".equals(trip.status))
                && trip.departureTime.isAfter(LocalDateTime.now());
    }

    private static boolean validReturnSelection(CampusDataStore.TripItem outbound,
                                                CampusDataStore.TripItem returnTrip,
                                                boolean roundTrip) {
        if (!roundTrip) return returnTrip == null;
        if (returnTrip == null) return CampusDataStore.TripItem.RETURN.equals(outbound.tripType);
        return canBookOnGroup(returnTrip) && !returnTrip.groupId.equals(outbound.groupId)
                && CampusDataStore.possibleReturnTrips(outbound).stream()
                .anyMatch(item -> item.groupId.equals(returnTrip.groupId));
    }

    private static CampusDataStore.TripItem findAvailableAssignment(CampusDataStore.TripItem group,
                                                                     int seats,
                                                                     CampusDataStore.BookingItem ignoredBooking) {
        if (group == null) return null;
        return CampusDataStore.assignedBuses(group).stream()
                .filter(item -> CampusDataStore.findBus(item.busPlate) != null
                        && "ACTIVE".equals(CampusDataStore.findBus(item.busPlate).status))
                .filter(item -> availableSeats(item, ignoredBooking) >= seats)
                .sorted((first, second) -> Integer.compare(
                        availableSeats(second, ignoredBooking), availableSeats(first, ignoredBooking)))
                .findFirst().orElse(null);
    }

    private static int availableSeats(CampusDataStore.TripItem assignment,
                                      CampusDataStore.BookingItem ignoredBooking) {
        CampusDataStore.BusItem bus = CampusDataStore.findBus(assignment.busPlate);
        if (bus == null) return 0;
        int booked = CampusDataStore.bookings.stream()
                .filter(item -> item != ignoredBooking
                        && (item.trip == assignment || item.returnTrip == assignment))
                .mapToInt(item -> item.seats).sum();
        return Math.max(0, bus.capacity - booked);
    }
}
