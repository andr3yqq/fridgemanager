-- Each household decides in which time zone "today" is computed for expiry and purchase dates.
ALTER TABLE fridges ADD COLUMN time_zone varchar(64) NOT NULL DEFAULT 'Europe/Vilnius';
ALTER TABLE fridges ALTER COLUMN time_zone DROP DEFAULT;
