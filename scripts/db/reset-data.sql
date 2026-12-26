-- Reset HomeLense application data, including uploaded files, on H2 or MariaDB.
-- Stop HomeLense, back up the database, and verify the selected database/schema.
-- Run the whole script on one connection with execution set to stop on error.
-- If any statement fails before COMMIT, run ROLLBACK on that connection.
-- Keep Flyway history, schema objects, and generated ID counters.

BEGIN;

-- Files and mappings depend on their parents.
DELETE FROM service_attachment;
DELETE FROM receipt;
DELETE FROM record_file;
DELETE FROM record_attachment;
DELETE FROM utility_bill_file;
DELETE FROM paint_photo;
DELETE FROM room_color;

-- Service history can point to both chores and appliances.
DELETE FROM service_entry;
DELETE FROM chore;
DELETE FROM sample_task;
DELETE FROM appliance;
DELETE FROM home_record;
DELETE FROM utility_bill;
DELETE FROM paint_room;
DELETE FROM paint;
DELETE FROM group_icon;
DELETE FROM home_group_names;
DELETE FROM house_attributes;
DELETE FROM house;

COMMIT;
