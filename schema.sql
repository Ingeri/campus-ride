CREATE DATABASE IF NOT EXISTS campus_ride
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE campus_ride;

CREATE TABLE IF NOT EXISTS routes (
  id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  origin VARCHAR(120) NOT NULL,
  destination VARCHAR(120) NOT NULL,
  base_fare DECIMAL(10,2) NOT NULL,
  UNIQUE KEY uq_route (origin, destination),
  CHECK (base_fare > 0)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS buses (
  plate_number VARCHAR(20) NOT NULL PRIMARY KEY,
  driver_name VARCHAR(120) NOT NULL,
  capacity INT UNSIGNED NOT NULL,
  assigned_route_id INT UNSIGNED NULL,
  recorded_trips INT UNSIGNED NOT NULL DEFAULT 0,
  CONSTRAINT fk_bus_route FOREIGN KEY (assigned_route_id) REFERENCES routes(id)
    ON UPDATE CASCADE ON DELETE SET NULL,
  CHECK (capacity > 0)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS bookings (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  passenger_name VARCHAR(120) NOT NULL,
  passenger_role VARCHAR(40) NOT NULL,
  route_id INT UNSIGNED NOT NULL,
  bus_plate VARCHAR(20) NOT NULL,
  seats INT UNSIGNED NOT NULL,
  round_trip BOOLEAN NOT NULL DEFAULT FALSE,
  total_fare DECIMAL(10,2) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_booking_route FOREIGN KEY (route_id) REFERENCES routes(id)
    ON UPDATE CASCADE ON DELETE CASCADE,
  CONSTRAINT fk_booking_bus FOREIGN KEY (bus_plate) REFERENCES buses(plate_number)
    ON UPDATE CASCADE ON DELETE CASCADE,
  CHECK (seats > 0),
  CHECK (total_fare >= 0),
  INDEX idx_booking_route (route_id),
  INDEX idx_booking_bus (bus_plate)
) ENGINE=InnoDB;
