CREATE TABLE venues (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    city VARCHAR(80) NOT NULL,
    address VARCHAR(255) NOT NULL,
    total_capacity INT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    organizer_id BIGINT NOT NULL,
    venue_id BIGINT NOT NULL,
    title VARCHAR(180) NOT NULL,
    category VARCHAR(64) NOT NULL,
    city VARCHAR(80) NOT NULL,
    description TEXT,
    start_time TIMESTAMP NOT NULL,
    sale_opens_at TIMESTAMP NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_event_venue FOREIGN KEY (venue_id) REFERENCES venues (id)
);

CREATE INDEX idx_event_search ON events (status, city, start_time, id);

CREATE TABLE show_seats (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_id BIGINT NOT NULL,
    row_label VARCHAR(8) NOT NULL,
    seat_number INT NOT NULL,
    tier VARCHAR(32) NOT NULL,
    price DECIMAL(10, 2) NOT NULL,
    status VARCHAR(32) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_event_seat UNIQUE (event_id, row_label, seat_number),
    CONSTRAINT fk_seat_event FOREIGN KEY (event_id) REFERENCES events (id) ON DELETE CASCADE
);

CREATE INDEX idx_show_seats_event_status ON show_seats (event_id, status);
