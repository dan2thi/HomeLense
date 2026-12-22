CREATE TABLE service_attachment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    entry_id BIGINT NOT NULL,
    file_name VARCHAR(150) NOT NULL,
    file_bytes ${largeBinary} NOT NULL,
    FOREIGN KEY (entry_id) REFERENCES service_entry(id) ON DELETE CASCADE
);
CREATE INDEX service_attachment_entry ON service_attachment(entry_id);
