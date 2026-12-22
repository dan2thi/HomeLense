CREATE TABLE home_area_names (
    house_id BIGINT NOT NULL,
    original_name VARCHAR(120) NOT NULL,
    display_name VARCHAR(120) NOT NULL,
    PRIMARY KEY (house_id, original_name),
    FOREIGN KEY (house_id) REFERENCES house(id) ON DELETE CASCADE
);
