ALTER TABLE home_area_names RENAME TO home_group_names;
ALTER TABLE appliance RENAME COLUMN area TO group_name;
ALTER TABLE chore RENAME COLUMN area TO group_name;
ALTER TABLE service_entry RENAME COLUMN area TO group_name;

-- Keep the number exactly as entered. The owner will adjust it in Manage.
UPDATE house_attributes SET setting_name = 'sizeSqFt' WHERE setting_name = 'sizeM2';

CREATE TABLE group_icon (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    house_id BIGINT NOT NULL,
    group_name VARCHAR(120) NOT NULL,
    file_bytes ${largeBinary} NOT NULL,
    UNIQUE (house_id, group_name),
    FOREIGN KEY (house_id) REFERENCES house(id) ON DELETE CASCADE
);
