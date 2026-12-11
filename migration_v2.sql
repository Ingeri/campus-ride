-- Upgrade the earlier campus_ride schema while keeping its records.
-- Back up the database first. Run this once against the old schema only.
USE campus_ride;

RENAME TABLE buses TO buses_legacy, bookings TO bookings_legacy;

CREATE TABLE drivers (
  id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  full_name VARCHAR(120) NOT NULL UNIQUE,
  license_number VARCHAR(40) NOT NULL UNIQUE,
  phone VARCHAR(30) NULL,
  status ENUM('ACTIVE','INACTIVE') NOT NULL DEFAULT 'ACTIVE'
) ENGINE=InnoDB;

INSERT INTO drivers(full_name, license_number, status)
SELECT DISTINCT driver_name, CONCAT('MIG-', UPPER(LEFT(MD5(driver_name), 32))), 'ACTIVE'
FROM buses_legacy
WHERE driver_name IS NOT NULL AND TRIM(driver_name) <> '';

CREATE TABLE buses (
  id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  plate_number VARCHAR(20) NOT NULL UNIQUE,
  driver_id INT UNSIGNED NULL UNIQUE,
  assigned_route_id INT UNSIGNED NULL,
  capacity INT UNSIGNED NOT NULL,
  status ENUM('ACTIVE','MAINTENANCE','INACTIVE') NOT NULL DEFAULT 'ACTIVE',
  CONSTRAINT fk_bus_driver_v2 FOREIGN KEY (driver_id) REFERENCES drivers(id)
    ON UPDATE CASCADE ON DELETE SET NULL,
  CONSTRAINT fk_bus_route_v2 FOREIGN KEY (assigned_route_id) REFERENCES routes(id)
    ON UPDATE CASCADE ON DELETE SET NULL,
  INDEX idx_bus_route (assigned_route_id)
) ENGINE=InnoDB;

INSERT INTO buses(plate_number, driver_id, assigned_route_id, capacity, status)
SELECT ranked.plate_number,
       CASE WHEN ranked.driver_rank = 1 THEN ranked.driver_id ELSE NULL END,
       ranked.assigned_route_id, ranked.capacity, 'ACTIVE'
FROM (
  SELECT old.plate_number, old.assigned_route_id, old.capacity, driver.id AS driver_id,
         ROW_NUMBER() OVER (PARTITION BY driver.id ORDER BY old.plate_number) AS driver_rank
  FROM buses_legacy old
  LEFT JOIN drivers driver ON driver.full_name = old.driver_name
) ranked;

CREATE TABLE trips (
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

CREATE TEMPORARY TABLE migration_trip_routes (
  bus_id INT UNSIGNED NOT NULL,
  route_id INT UNSIGNED NOT NULL,
  PRIMARY KEY (bus_id, route_id)
) ENGINE=InnoDB;

INSERT IGNORE INTO migration_trip_routes(bus_id, route_id)
SELECT new_bus.id, old_bus.assigned_route_id
FROM buses_legacy old_bus
JOIN buses new_bus ON new_bus.plate_number = old_bus.plate_number
WHERE old_bus.assigned_route_id IS NOT NULL;

INSERT IGNORE INTO migration_trip_routes(bus_id, route_id)
SELECT new_bus.id, old_booking.route_id
FROM bookings_legacy old_booking
JOIN buses new_bus ON new_bus.plate_number = old_booking.bus_plate;

-- Preserve each old bus's trip count as completed historical trip rows.
CREATE TEMPORARY TABLE migration_numbers (n INT UNSIGNED NOT NULL PRIMARY KEY) ENGINE=InnoDB;
INSERT INTO migration_numbers(n)
SELECT hundreds.d * 100 + tens.d * 10 + units.d + 1
FROM (SELECT 0 d UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
      UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) hundreds
CROSS JOIN (SELECT 0 d UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
            UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) tens
CROSS JOIN (SELECT 0 d UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
            UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) units;

INSERT INTO trips(trip_group_id, route_id, bus_id, driver_id, departure_at, end_at, return_at, status)
SELECT SHA2(CONCAT_WS('|', history.route_id, departure.departure_at,
                      DATE_ADD(departure.departure_at, INTERVAL 1 HOUR),
                      DATE_ADD(departure.departure_at, INTERVAL 90 MINUTE), 'ONE_WAY', 'COMPLETED'), 256),
       history.route_id, history.bus_id, history.driver_id,
       departure.departure_at,
       DATE_ADD(departure.departure_at, INTERVAL 1 HOUR),
       DATE_ADD(departure.departure_at, INTERVAL 90 MINUTE),
       'COMPLETED'
FROM (
  SELECT legacy.bus_id, legacy.route_id, legacy.driver_id,
         ROW_NUMBER() OVER (PARTITION BY legacy.driver_id ORDER BY legacy.plate_number, legacy.n) AS history_order
  FROM (
    SELECT new_bus.id AS bus_id,
           COALESCE(old_bus.assigned_route_id,
             (SELECT MIN(old_booking.route_id) FROM bookings_legacy old_booking
              WHERE old_booking.bus_plate = old_bus.plate_number)) AS route_id,
           driver.id AS driver_id, old_bus.plate_number, numbers.n
    FROM buses_legacy old_bus
    JOIN buses new_bus ON new_bus.plate_number = old_bus.plate_number
    JOIN drivers driver ON driver.full_name = old_bus.driver_name
    JOIN migration_numbers numbers ON numbers.n <= old_bus.recorded_trips
  ) legacy
) history
CROSS JOIN LATERAL (
  SELECT DATE_SUB(TIMESTAMP(CURDATE(), '08:00:00'), INTERVAL history.history_order DAY) AS departure_at
) departure
WHERE history.route_id IS NOT NULL;

INSERT INTO trips(trip_group_id, route_id, bus_id, driver_id, departure_at, end_at, return_at, status)
SELECT SHA2(CONCAT_WS('|', numbered.route_id, departure.departure_at,
                      DATE_ADD(departure.departure_at, INTERVAL 1 HOUR),
                      DATE_ADD(departure.departure_at, INTERVAL 90 MINUTE), 'ONE_WAY', 'SCHEDULED'), 256),
       numbered.route_id, numbered.bus_id, numbered.driver_id,
       departure.departure_at,
       DATE_ADD(departure.departure_at, INTERVAL 1 HOUR),
       DATE_ADD(departure.departure_at, INTERVAL 90 MINUTE),
       'SCHEDULED'
FROM (
  SELECT assignments.bus_id, assignments.route_id, assignments.driver_id,
         ROW_NUMBER() OVER (PARTITION BY assignments.driver_id ORDER BY assignments.bus_id, assignments.route_id) AS departure_number
  FROM (
    SELECT m.bus_id, m.route_id, driver.id AS driver_id
    FROM migration_trip_routes m
    JOIN buses bus ON bus.id = m.bus_id
    JOIN buses_legacy old ON old.plate_number = bus.plate_number
    JOIN drivers driver ON driver.full_name = old.driver_name
  ) assignments
) numbered
CROSS JOIN LATERAL (
  SELECT DATE_ADD(TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 1 DAY), '08:00:00'),
                  INTERVAL ((numbered.departure_number - 1) * 3) HOUR) AS departure_at
) departure;

CREATE TABLE bookings (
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

INSERT INTO bookings(trip_id, return_trip_id, passenger_name, passenger_role, seats, round_trip, total_fare)
SELECT trip.id, NULL, old.passenger_name, old.passenger_role, old.seats, FALSE, old.total_fare
FROM bookings_legacy old
JOIN buses bus ON bus.plate_number = old.bus_plate
JOIN trips trip ON trip.bus_id = bus.id AND trip.route_id = old.route_id;

DROP TEMPORARY TABLE migration_trip_routes;
DROP TEMPORARY TABLE migration_numbers;

CREATE OR REPLACE VIEW trip_seat_availability AS
SELECT t.id AS trip_id, t.departure_at, t.status AS trip_status,
       r.origin, r.destination, b.plate_number, d.full_name AS driver_name,
       b.capacity, COALESCE(SUM(bk.seats), 0) AS seats_sold,
       b.capacity - COALESCE(SUM(bk.seats), 0) AS seats_remaining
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
