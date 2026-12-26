-- The language of the site when the booking was made, for the messages about it. Nobody knows it for earlier bookings.
ALTER TABLE booking ADD COLUMN language VARCHAR(2) CHECK (language IN ('fr', 'ar', 'en'));
