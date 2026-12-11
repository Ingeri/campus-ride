-- Add trip timing and type fields to a normalized database created with the prior schema version.
-- Run this once after backing up the database. Do not run it after the updated schema.sql or migration_v2.sql.
USE campus_ride;

ALTER TABLE trips
  ADD COLUMN trip_type ENUM('ONE_WAY','RETURN') NOT NULL DEFAULT 'ONE_WAY',
  ADD COLUMN end_at DATETIME NULL,
  ADD COLUMN return_at DATETIME NULL;

UPDATE trips
SET end_at = DATE_ADD(departure_at, INTERVAL 1 HOUR),
    return_at = DATE_ADD(departure_at, INTERVAL 90 MINUTE)
WHERE end_at IS NULL OR return_at IS NULL;

ALTER TABLE trips
  MODIFY COLUMN end_at DATETIME NOT NULL,
  MODIFY COLUMN return_at DATETIME NOT NULL;
