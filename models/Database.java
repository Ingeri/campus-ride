package models;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;

/** MySQL repository implementation used by CampusController. */
public final class Database implements CampusRepository {
    public Database() { }

    private Connection connect() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("MySQL Connector/J is missing from the runtime classpath", e);
        }
        String url = System.getenv().getOrDefault("CAMPUS_DB_URL", "jdbc:mysql://localhost:3306/campus_ride?useSSL=false&serverTimezone=UTC");
        String user = System.getenv().getOrDefault("CAMPUS_DB_USER", "root");
        String password = System.getenv().getOrDefault("CAMPUS_DB_PASSWORD", "Ingeri@49276");
        return DriverManager.getConnection(url, user, password);
    }

    @Override
    public boolean load() {
        try (Connection c = connect()) {
            CampusDataStore.routes.clear(); CampusDataStore.buses.clear(); CampusDataStore.bookings.clear();
            Map<Integer, String> routeNames = new HashMap<>();
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT id, origin, destination, base_fare FROM routes ORDER BY id")) {
                while (rs.next()) {
                    var route = new CampusDataStore.RouteItem(rs.getString("origin"), rs.getString("destination"), rs.getDouble("base_fare"));
                    CampusDataStore.routes.add(route); routeNames.put(rs.getInt("id"), route.summary());
                }
            }
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT plate_number, driver_name, capacity, assigned_route_id, recorded_trips FROM buses ORDER BY plate_number")) {
                while (rs.next()) CampusDataStore.buses.add(new CampusDataStore.BusItem(rs.getString("plate_number"), rs.getString("driver_name"), rs.getInt("capacity"), routeNames.getOrDefault(rs.getInt("assigned_route_id"), "Unassigned"), rs.getInt("recorded_trips")));
            }
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT passenger_name, passenger_role, route_id, bus_plate, seats, round_trip, total_fare FROM bookings ORDER BY id")) {
                while (rs.next()) CampusDataStore.bookings.add(new CampusDataStore.BookingItem(rs.getString("passenger_name"), rs.getString("passenger_role"), routeNames.get(rs.getInt("route_id")), rs.getString("bus_plate"), rs.getInt("seats"), rs.getBoolean("round_trip"), rs.getDouble("total_fare")));
            }
            if (CampusDataStore.routes.isEmpty()) {
                CampusDataStore.seedDefaults();
                return save();
            }
            return true;
        } catch (SQLException e) {
            CampusDataStore.routes.clear(); CampusDataStore.buses.clear(); CampusDataStore.bookings.clear();
            CampusDataStore.seedDefaults();
            System.err.println("MySQL connection failed: " + e.getMessage());
            return false;
        }
    }

    /** Saves a consistent snapshot of all shared records. */
    @Override
    public boolean save() {
        try (Connection c = connect()) {
            c.setAutoCommit(false);
            try (Statement s = c.createStatement()) {
                s.executeUpdate("DELETE FROM bookings"); s.executeUpdate("DELETE FROM buses"); s.executeUpdate("DELETE FROM routes");
            }
            Map<String, Integer> routeIds = new HashMap<>();
            try (PreparedStatement p = c.prepareStatement("INSERT INTO routes(origin,destination,base_fare) VALUES(?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                for (var route : CampusDataStore.routes) {
                    p.setString(1, route.from); p.setString(2, route.to); p.setDouble(3, route.baseFare); p.executeUpdate();
                    try (ResultSet keys = p.getGeneratedKeys()) { keys.next(); routeIds.put(route.summary(), keys.getInt(1)); }
                }
            }
            try (PreparedStatement p = c.prepareStatement("INSERT INTO buses(plate_number,driver_name,capacity,assigned_route_id,recorded_trips) VALUES(?,?,?,?,?)")) {
                for (var bus : CampusDataStore.buses) {
                    p.setString(1,bus.plateNumber); p.setString(2,bus.driverName); p.setInt(3,bus.capacity);
                    Integer id = routeIds.get(bus.assignedRoute); if (id == null) p.setNull(4, java.sql.Types.INTEGER); else p.setInt(4,id);
                    p.setInt(5,bus.recordedTrips); p.addBatch();
                }
                p.executeBatch();
            }
            try (PreparedStatement p = c.prepareStatement("INSERT INTO bookings(passenger_name,passenger_role,route_id,bus_plate,seats,round_trip,total_fare) VALUES(?,?,?,?,?,?,?)")) {
                for (var booking : CampusDataStore.bookings) {
                    Integer id = routeIds.get(booking.routeSummary);
                    if (id == null) continue;
                    p.setString(1,booking.passengerName); p.setString(2,booking.passengerRole); p.setInt(3,id); p.setString(4,booking.busPlate);
                    p.setInt(5,booking.seats); p.setBoolean(6,booking.roundTrip); p.setDouble(7,booking.totalFare); p.addBatch();
                }
                p.executeBatch();
            }
            c.commit();
            return true;
        } catch (SQLException e) {
            return false;
        }
    }
}
