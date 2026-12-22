CREATE TABLE utility_bill (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    house_id BIGINT NOT NULL,
    kind VARCHAR(16) NOT NULL,
    period_start DATE NOT NULL,
    period_end DATE NOT NULL,
    usage_value DECIMAL(16,4) NOT NULL,
    unit VARCHAR(8) NOT NULL,
    electricity_cost DECIMAL(12,2),
    water_cost DECIMAL(12,2),
    sewer_cost DECIMAL(12,2),
    infrastructure_cost DECIMAL(12,2),
    file_name VARCHAR(150),
    UNIQUE (house_id, kind, period_start, period_end),
    FOREIGN KEY (house_id) REFERENCES house(id)
);
CREATE INDEX utility_bill_period ON utility_bill(house_id, kind, period_end);

CREATE TABLE utility_bill_file (
    id BIGINT PRIMARY KEY,
    file_hash VARCHAR(64) NOT NULL,
    content ${largeBinary} NOT NULL,
    FOREIGN KEY (id) REFERENCES utility_bill(id) ON DELETE CASCADE
);
