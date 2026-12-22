CREATE TABLE paint_room (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    house_id BIGINT NOT NULL,
    name VARCHAR(120) NOT NULL,
    floor_label VARCHAR(120) NOT NULL,
    area_sq_ft DECIMAL(12,2),
    ceiling_ft DECIMAL(8,2),
    FOREIGN KEY (house_id) REFERENCES house(id)
);
CREATE INDEX paint_room_home ON paint_room(house_id);

CREATE TABLE paint (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    house_id BIGINT NOT NULL,
    nickname VARCHAR(120) NOT NULL,
    brand VARCHAR(120) NOT NULL,
    color_name VARCHAR(120) NOT NULL,
    color_code VARCHAR(120) NOT NULL,
    finish VARCHAR(40) NOT NULL,
    notes VARCHAR(1500) NOT NULL,
    FOREIGN KEY (house_id) REFERENCES house(id)
);
CREATE INDEX paint_home ON paint(house_id);

CREATE TABLE room_color (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    room_id BIGINT NOT NULL,
    paint_id BIGINT NOT NULL,
    surface VARCHAR(120) NOT NULL,
    surface_label VARCHAR(120) NOT NULL,
    sort_order INTEGER NOT NULL,
    FOREIGN KEY (room_id) REFERENCES paint_room(id) ON DELETE CASCADE,
    FOREIGN KEY (paint_id) REFERENCES paint(id)
);
CREATE INDEX room_color_room ON room_color(room_id);
CREATE INDEX room_color_paint ON room_color(paint_id);

CREATE TABLE paint_photo (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    paint_id BIGINT NOT NULL,
    file_name VARCHAR(150) NOT NULL,
    media_type VARCHAR(40) NOT NULL,
    file_bytes ${largeBinary} NOT NULL,
    FOREIGN KEY (paint_id) REFERENCES paint(id) ON DELETE CASCADE
);
CREATE INDEX paint_photo_paint ON paint_photo(paint_id);
