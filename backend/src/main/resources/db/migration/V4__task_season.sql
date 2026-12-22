-- Bits 0 through 11 represent January through December. Zero means all year.
ALTER TABLE chore ADD COLUMN season_mask INTEGER NOT NULL DEFAULT 0;
