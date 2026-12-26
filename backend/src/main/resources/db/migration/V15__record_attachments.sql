CREATE TABLE record_attachment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    record_id BIGINT NOT NULL,
    file_name VARCHAR(150) NOT NULL,
    file_bytes ${largeBinary} NOT NULL,
    FOREIGN KEY (record_id) REFERENCES home_record(id) ON DELETE CASCADE
);
CREATE INDEX record_attachment_record ON record_attachment(record_id);
