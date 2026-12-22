CREATE TABLE house (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    revision BIGINT NOT NULL DEFAULT 0,
    name VARCHAR(120) NOT NULL,
    zone VARCHAR(100) NOT NULL,
    address VARCHAR(200),
    property_type VARCHAR(70),
    year_built INTEGER,
    details VARCHAR(1500),
    features VARCHAR(1500),
    cover_photo ${largeText},
    configured BOOLEAN NOT NULL DEFAULT FALSE,
    changes BIGINT NOT NULL DEFAULT 0
);

-- Reserve the default home used by the single-home API until first setup.
INSERT INTO house (name, zone) VALUES ('My home', 'America/Regina');

CREATE TABLE house_attributes (
    home_id BIGINT NOT NULL,
    setting_name VARCHAR(48) NOT NULL,
    setting_text VARCHAR(300),
    PRIMARY KEY (home_id, setting_name),
    FOREIGN KEY (home_id) REFERENCES house(id)
);

CREATE TABLE appliance (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    house_id BIGINT NOT NULL,
    name VARCHAR(120) NOT NULL,
    model VARCHAR(120),
    serial VARCHAR(120),
    area VARCHAR(120) NOT NULL,
    purchased DATE,
    warranty DATE,
    notes VARCHAR(1500),
    retired BOOLEAN NOT NULL,
    FOREIGN KEY (house_id) REFERENCES house(id)
);

CREATE TABLE chore (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    house_id BIGINT NOT NULL,
    appliance_id BIGINT,
    title VARCHAR(120) NOT NULL,
    area VARCHAR(120) NOT NULL,
    unit_name VARCHAR(16) NOT NULL,
    timing VARCHAR(16) NOT NULL,
    approach VARCHAR(40),
    budget DECIMAL(12,2),
    estimate INTEGER,
    interval_count INTEGER NOT NULL,
    due DATE NOT NULL,
    last_done DATE,
    notes VARCHAR(1500),
    archived BOOLEAN NOT NULL,
    FOREIGN KEY (house_id) REFERENCES house(id),
    FOREIGN KEY (appliance_id) REFERENCES appliance(id)
);
CREATE INDEX chore_schedule ON chore(house_id, due);

CREATE TABLE service_entry (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    house_id BIGINT NOT NULL,
    task_id BIGINT NOT NULL,
    appliance_id BIGINT,
    title VARCHAR(120) NOT NULL,
    area VARCHAR(120) NOT NULL,
    who VARCHAR(120),
    file_name VARCHAR(100),
    done DATE NOT NULL,
    previous_due DATE NOT NULL,
    previous_done DATE,
    cost DECIMAL(12,2),
    minutes INTEGER,
    notes VARCHAR(1500),
    UNIQUE (task_id, done),
    FOREIGN KEY (house_id) REFERENCES house(id),
    FOREIGN KEY (task_id) REFERENCES chore(id),
    FOREIGN KEY (appliance_id) REFERENCES appliance(id)
);
CREATE INDEX service_history ON service_entry(house_id, done);

CREATE TABLE receipt (
    id BIGINT PRIMARY KEY,
    file_bytes ${largeBinary} NOT NULL,
    FOREIGN KEY (id) REFERENCES service_entry(id) ON DELETE CASCADE
);

CREATE TABLE home_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    house_id BIGINT NOT NULL,
    kind VARCHAR(32) NOT NULL,
    title VARCHAR(120) NOT NULL,
    category VARCHAR(120),
    provider VARCHAR(120),
    unit VARCHAR(32),
    file_name VARCHAR(100),
    recorded DATE NOT NULL,
    amount DECIMAL(12,2),
    usage_value DECIMAL(16,4),
    notes VARCHAR(1500),
    archived BOOLEAN NOT NULL,
    FOREIGN KEY (house_id) REFERENCES house(id)
);
CREATE INDEX record_dates ON home_record(house_id, recorded);

CREATE TABLE record_file (
    id BIGINT PRIMARY KEY,
    content ${largeBinary} NOT NULL,
    FOREIGN KEY (id) REFERENCES home_record(id) ON DELETE CASCADE
);

