ALTER TABLE appliance MODIFY COLUMN notes ${largeText};
ALTER TABLE appliance ADD COLUMN notes_format ${largeText};
ALTER TABLE sample_task MODIFY COLUMN notes ${largeText} NOT NULL;
ALTER TABLE sample_task ADD COLUMN notes_format ${largeText};
