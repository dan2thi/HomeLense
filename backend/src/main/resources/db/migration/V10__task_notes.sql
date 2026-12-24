ALTER TABLE chore MODIFY COLUMN notes ${largeText};
ALTER TABLE chore ADD COLUMN notes_format ${largeText};
ALTER TABLE chore DROP COLUMN budget;
ALTER TABLE chore DROP COLUMN estimate;
