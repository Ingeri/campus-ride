-- Group bus-specific assignments into shared scheduled trips.
-- Run once after migration_v3.sql against an existing normalized database.
USE campus_ride;

ALTER TABLE trips
  ADD COLUMN trip_group_id CHAR(64) NULL;

UPDATE trips
SET trip_group_id = SHA2(CONCAT_WS('|', route_id, departure_at, end_at, return_at, trip_type, status), 256);

ALTER TABLE trips
  MODIFY COLUMN trip_group_id CHAR(64) NOT NULL,
  ADD INDEX idx_trip_group (trip_group_id);
