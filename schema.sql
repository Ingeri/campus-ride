CREATE DATABASE IF NOT EXISTS campus_ride
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE campus_ride;

CREATE TABLE IF NOT EXISTS routes (
  id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  origin VARCHAR(120) NOT NULL,
  destination VARCHAR(120) NOT NULL,
  base_fare DECIMAL(10,2) NOT NULL,
  UNIQUE KEY uq_route (origin, destination)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS drivers (
  id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  full_name VARCHAR(120) NOT NULL,
  license_number VARCHAR(40) NOT NULL UNIQUE,
  phone VARCHAR(30) NULL,
  status ENUM('ACTIVE','INACTIVE') NOT NULL DEFAULT 'ACTIVE',
  UNIQUE KEY uq_driver_name (full_name)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS buses (
  id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  plate_number VARCHAR(20) NOT NULL UNIQUE,
  driver_id INT UNSIGNED NULL UNIQUE,
  assigned_route_id INT UNSIGNED NULL,
  capacity INT UNSIGNED NOT NULL,
  status ENUM('ACTIVE','MAINTENANCE','INACTIVE') NOT NULL DEFAULT 'ACTIVE',
  CONSTRAINT fk_bus_driver FOREIGN KEY (driver_id) REFERENCES drivers(id)
    ON UPDATE CASCADE ON DELETE SET NULL,
  CONSTRAINT fk_bus_route FOREIGN KEY (assigned_route_id) REFERENCES routes(id)
    ON UPDATE CASCADE ON DELETE SET NULL,
  INDEX idx_bus_route (assigned_route_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS trips (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  trip_group_id CHAR(64) NOT NULL,
  route_id INT UNSIGNED NOT NULL,
  bus_id INT UNSIGNED NOT NULL,
  driver_id INT UNSIGNED NOT NULL,
  trip_type ENUM('ONE_WAY','RETURN') NOT NULL DEFAULT 'ONE_WAY',
  departure_at DATETIME NOT NULL,
  end_at DATETIME NOT NULL,
  return_at DATETIME NOT NULL,
  status ENUM('SCHEDULED','BOARDING','DEPARTED','COMPLETED','CANCELLED') NOT NULL DEFAULT 'SCHEDULED',
  CONSTRAINT fk_trip_route FOREIGN KEY (route_id) REFERENCES routes(id)
    ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_trip_bus FOREIGN KEY (bus_id) REFERENCES buses(id)
    ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_trip_driver FOREIGN KEY (driver_id) REFERENCES drivers(id)
    ON UPDATE CASCADE ON DELETE RESTRICT,
  UNIQUE KEY uq_bus_departure (bus_id, departure_at),
  UNIQUE KEY uq_driver_departure (driver_id, departure_at),
  INDEX idx_trip_group (trip_group_id),
  INDEX idx_trip_route_departure (route_id, departure_at),
  INDEX idx_trip_bus (bus_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS bookings (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  trip_id BIGINT UNSIGNED NOT NULL,
  return_trip_id BIGINT UNSIGNED NULL,
  passenger_name VARCHAR(120) NOT NULL,
  passenger_role VARCHAR(40) NOT NULL,
  seats INT UNSIGNED NOT NULL,
  round_trip BOOLEAN NOT NULL DEFAULT FALSE,
  total_fare DECIMAL(10,2) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_booking_trip FOREIGN KEY (trip_id) REFERENCES trips(id)
    ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_booking_return_trip FOREIGN KEY (return_trip_id) REFERENCES trips(id)
    ON UPDATE CASCADE ON DELETE RESTRICT,
  INDEX idx_booking_trip (trip_id)
) ENGINE=InnoDB;

CREATE OR REPLACE VIEW trip_seat_availability AS
SELECT t.id AS trip_id, t.departure_at, t.status AS trip_status,
       r.origin, r.destination, b.plate_number, d.full_name AS driver_name,
       b.capacity, COALESCE(SUM(CASE WHEN t.status <> 'CANCELLED' THEN bk.seats ELSE 0 END), 0) AS seats_sold,
       b.capacity - COALESCE(SUM(CASE WHEN t.status <> 'CANCELLED' THEN bk.seats ELSE 0 END), 0) AS seats_remaining
FROM trips t
JOIN routes r ON r.id = t.route_id
JOIN buses b ON b.id = t.bus_id
JOIN drivers d ON d.id = t.driver_id
LEFT JOIN bookings bk ON bk.trip_id = t.id OR bk.return_trip_id = t.id
GROUP BY t.id, t.departure_at, t.status, r.origin, r.destination,
         b.plate_number, d.full_name, b.capacity;

CREATE OR REPLACE VIEW route_fleet_summary AS
SELECT r.id AS route_id, r.origin, r.destination, r.base_fare,
       COUNT(DISTINCT b.id) AS assigned_bus_count,
       GROUP_CONCAT(DISTINCT b.plate_number ORDER BY b.plate_number SEPARATOR ', ') AS assigned_buses
FROM routes r
LEFT JOIN buses b ON b.assigned_route_id = r.id
GROUP BY r.id, r.origin, r.destination, r.base_fare;
