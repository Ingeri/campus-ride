package models;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.HashMap;
import java.util.Map;

/** MySQL repository for normalized fleet, driver, route, trip, and booking records. */
public final class Database implements CampusRepository {
    private Connection connect() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("MySQL Connector/J is missing from the runtime classpath", e);
        }
        String url = EnvironmentConfig.get("CAMPUS_DB_URL", "jdbc:mysql://localhost:3306/campus_ride?useSSL=false&serverTimezone=UTC");
        return DriverManager.getConnection(url, EnvironmentConfig.get("CAMPUS_DB_USER", "root"),
                EnvironmentConfig.get("CAMPUS_DB_PASSWORD", ""));
    }

    @Override
    public boolean load() {
        clearModel();
        try (Connection c = connect()) {
            Map<Integer, String> routeNames = new HashMap<>();
            Map<Integer, String> driverNames = new HashMap<>();
            Map<Integer, String> busPlates = new HashMap<>();
            Map<Long, CampusDataStore.TripItem> tripItems = new HashMap<>();

            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(
                    "SELECT id, origin, destination, base_fare FROM routes ORDER BY id")) {
                while (rs.next()) {
                    var route = new CampusDataStore.RouteItem(rs.getString("origin"), rs.getString("destination"), rs.getDouble("base_fare"));
                    CampusDataStore.routes.add(route);
                    routeNames.put(rs.getInt("id"), route.summary());
                }
            }
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(
                    "SELECT id, full_name, license_number, phone, status FROM drivers ORDER BY full_name")) {
                while (rs.next()) {
                    var driver = new CampusDataStore.DriverItem(rs.getString("full_name"), rs.getString("license_number"),
                            rs.getString("phone"), rs.getString("status"));
                    CampusDataStore.drivers.add(driver);
                    driverNames.put(rs.getInt("id"), driver.fullName);
                }
            }
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(
                    "SELECT b.id, b.plate_number, b.capacity, b.assigned_route_id, b.status, d.full_name "
                            + "FROM buses b LEFT JOIN drivers d ON d.id=b.driver_id ORDER BY b.plate_number")) {
                while (rs.next()) {
                    String route = routeNames.getOrDefault(rs.getInt("assigned_route_id"), "Unassigned");
                    String driver = rs.getString("full_name");
                    if (driver == null) driver = "Unassigned";
                    var bus = new CampusDataStore.BusItem(rs.getString("plate_number"), driver,
                            rs.getInt("capacity"), route, 0, rs.getString("status"));
                    CampusDataStore.buses.add(bus);
                    busPlates.put(rs.getInt("id"), bus.plateNumber);
                }
            }
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(
                    "SELECT t.id, t.trip_group_id, t.route_id, t.bus_id, t.driver_id, t.trip_type, "
                            + "t.departure_at, t.end_at, t.return_at, t.status "
                            + "FROM trips t ORDER BY t.departure_at")) {
                while (rs.next()) {
                    String route = routeNames.get(rs.getInt("route_id"));
                    String plate = busPlates.get(rs.getInt("bus_id"));
                    String driver = driverNames.get(rs.getInt("driver_id"));
                    if (route == null || plate == null || driver == null) continue;
                    var trip = new CampusDataStore.TripItem(rs.getInt("id"), rs.getString("trip_group_id"),
                            route, plate, driver,
                            rs.getTimestamp("departure_at").toLocalDateTime(),
                            rs.getTimestamp("end_at").toLocalDateTime(),
                            rs.getTimestamp("return_at").toLocalDateTime(),
                            rs.getString("trip_type"), rs.getString("status"));
                    CampusDataStore.trips.add(trip);
                    tripItems.put(rs.getLong("id"), trip);
                    if ("COMPLETED".equals(trip.status)) {
                        CampusDataStore.BusItem bus = CampusDataStore.findBus(plate);
                        if (bus != null) bus.recordedTrips++;
                    }
                }
            }
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(
                    "SELECT passenger_name, passenger_role, trip_id, return_trip_id, seats, round_trip, total_fare FROM bookings ORDER BY id")) {
                while (rs.next()) {
                    var trip = tripItems.get(rs.getLong("trip_id"));
                    if (trip == null) continue;
                    var booking = new CampusDataStore.BookingItem(rs.getString("passenger_name"), rs.getString("passenger_role"),
                            trip.routeSummary, trip.busPlate, rs.getInt("seats"), false, rs.getDouble("total_fare"));
                    booking.trip = trip;
                    long returnId = rs.getLong("return_trip_id");
                    if (!rs.wasNull()) booking.returnTrip = tripItems.get(returnId);
                    booking.roundTrip = booking.returnTrip != null;
                    CampusDataStore.bookings.add(booking);
                }
            }
            if (CampusDataStore.routes.isEmpty() && CampusDataStore.drivers.isEmpty()
                    && CampusDataStore.buses.isEmpty() && CampusDataStore.trips.isEmpty()
                    && CampusDataStore.bookings.isEmpty()) {
                CampusDataStore.seedDefaults();
                if (save()) return true;
                clearModel();
                return false;
            }
            return true;
        } catch (SQLException e) {
            clearModel();
            System.err.println("MySQL connection failed: " + e.getMessage());
            e.printStackTrace(System.err);
            return false;
        }
    }

    @Override
    public boolean save() {
        try (Connection c = connect()) {
            c.setAutoCommit(false);
            try (Statement s = c.createStatement()) {
                s.executeUpdate("DELETE FROM bookings");
                s.executeUpdate("DELETE FROM trips");
                s.executeUpdate("DELETE FROM buses");
                s.executeUpdate("DELETE FROM routes");
                s.executeUpdate("DELETE FROM drivers");
            }
            Map<String, Integer> routeIds = new HashMap<>();
            try (PreparedStatement p = c.prepareStatement(
                    "INSERT INTO routes(origin,destination,base_fare) VALUES(?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                for (var route : CampusDataStore.routes) {
                    p.setString(1, route.from); p.setString(2, route.to); p.setDouble(3, route.baseFare); p.executeUpdate();
                    try (ResultSet keys = p.getGeneratedKeys()) { keys.next(); routeIds.put(route.summary(), keys.getInt(1)); }
                }
            }
            Map<String, Integer> driverIds = new HashMap<>();
            try (PreparedStatement p = c.prepareStatement(
                    "INSERT INTO drivers(full_name,license_number,phone,status) VALUES(?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                for (var driver : CampusDataStore.drivers) {
                    p.setString(1, driver.fullName); p.setString(2, driver.licenseNumber); p.setString(3, driver.phone); p.setString(4, driver.status); p.executeUpdate();
                    try (ResultSet keys = p.getGeneratedKeys()) { keys.next(); driverIds.put(driver.fullName, keys.getInt(1)); }
                }
            }
            Map<String, Integer> busIds = new HashMap<>();
            try (PreparedStatement p = c.prepareStatement(
                    "INSERT INTO buses(plate_number,driver_id,assigned_route_id,capacity,status) VALUES(?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                for (var bus : CampusDataStore.buses) {
                    p.setString(1, bus.plateNumber);
                    Integer driverId = driverIds.get(bus.driverName);
                    if (driverId == null) p.setNull(2, java.sql.Types.INTEGER); else p.setInt(2, driverId);
                    Integer routeId = routeIds.get(bus.assignedRoute);
                    if (routeId == null) p.setNull(3, java.sql.Types.INTEGER); else p.setInt(3, routeId);
                    p.setInt(4, bus.capacity); p.setString(5, bus.status); p.executeUpdate();
                    try (ResultSet keys = p.getGeneratedKeys()) { keys.next(); busIds.put(bus.plateNumber, keys.getInt(1)); }
                }
            }
            Map<CampusDataStore.TripItem, Long> tripIds = new HashMap<>();
            try (PreparedStatement p = c.prepareStatement(
                    "INSERT INTO trips(trip_group_id,route_id,bus_id,driver_id,trip_type,departure_at,end_at,return_at,status) "
                            + "VALUES(?,?,?,?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                for (var trip : CampusDataStore.trips) {
                    Integer routeId = routeIds.get(trip.routeSummary);
                    Integer busId = busIds.get(trip.busPlate);
                    Integer driverId = driverIds.get(trip.driverName);
                    if (routeId == null || busId == null || driverId == null) continue;
                    p.setString(1, trip.groupId);
                    p.setInt(2, routeId); p.setInt(3, busId); p.setInt(4, driverId);
                    p.setString(5, trip.tripType);
                    p.setTimestamp(6, Timestamp.valueOf(trip.departureTime));
                    p.setTimestamp(7, Timestamp.valueOf(trip.endTime));
                    p.setTimestamp(8, Timestamp.valueOf(trip.returnTime));
                    p.setString(9, trip.status); p.executeUpdate();
                    try (ResultSet keys = p.getGeneratedKeys()) { keys.next(); tripIds.put(trip, keys.getLong(1)); }
                }
            }
            try (PreparedStatement p = c.prepareStatement(
                    "INSERT INTO bookings(trip_id,return_trip_id,passenger_name,passenger_role,seats,round_trip,total_fare) VALUES(?,?,?,?,?,?,?)")) {
                for (var booking : CampusDataStore.bookings) {
                    Long tripId = tripIds.get(booking.trip);
                    if (tripId == null) continue;
                    p.setLong(1, tripId);
                    Long returnTripId = tripIds.get(booking.returnTrip);
                    if (returnTripId == null) p.setNull(2, java.sql.Types.BIGINT); else p.setLong(2, returnTripId);
                    p.setString(3, booking.passengerName); p.setString(4, booking.passengerRole);
                    p.setInt(5, booking.seats); p.setBoolean(6, returnTripId != null); p.setDouble(7, booking.totalFare); p.addBatch();
                }
                p.executeBatch();
            }
            c.commit();
            return true;
        } catch (SQLException e) {
            System.err.println("Could not save Campus Ride data to MySQL: " + e.getMessage());
            e.printStackTrace(System.err);
            return false;
        }
    }

    private static void clearModel() {
        CampusDataStore.routes.clear();
        CampusDataStore.drivers.clear();
        CampusDataStore.buses.clear();
        CampusDataStore.trips.clear();
        CampusDataStore.bookings.clear();
    }
}
