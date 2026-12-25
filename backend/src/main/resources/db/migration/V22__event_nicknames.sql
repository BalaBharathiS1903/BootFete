-- DataSeeder upgrades only the eight matching events without a nickname.
ALTER TABLE events ADD COLUMN nickname VARCHAR(40);
