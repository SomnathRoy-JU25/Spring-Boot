INSERT INTO venues (id, name, city, address, total_capacity)
VALUES
    (1, 'Jawaharlal Nehru Indoor Arena', 'Bengaluru', 'Indiranagar 100ft Road, Bengaluru', 5000),
    (2, 'NSCI Dome', 'Mumbai', 'Worli Sea Face, Mumbai', 4500);

INSERT INTO events (id, organizer_id, venue_id, title, category, city, description, start_time, sale_opens_at, status)
VALUES
    (1, 100, 1, 'Coldplay Tribute Night - Live Symphony', 'CONCERT', 'Bengaluru',
     'Orchestral rock tribute show with laser choreography.', '2027-03-15 19:30:00', '2026-01-01 00:00:00', 'PUBLISHED'),
    (2, 100, 2, 'Java & Distributed Systems Summit 2027', 'CONFERENCE', 'Mumbai',
     'Deep-dive conference on JVM internals, Kafka, and Cloud-Native Java.', '2027-04-20 09:00:00', '2026-01-01 00:00:00', 'PUBLISHED');

INSERT INTO show_seats (event_id, row_label, seat_number, tier, price, status, version)
VALUES
    (1, 'A', 1, 'VIP', 4999.00, 'AVAILABLE', 0),
    (1, 'A', 2, 'VIP', 4999.00, 'AVAILABLE', 0),
    (1, 'A', 3, 'VIP', 4999.00, 'AVAILABLE', 0),
    (1, 'A', 4, 'VIP', 4999.00, 'AVAILABLE', 0),
    (1, 'B', 1, 'GOLD', 2499.00, 'AVAILABLE', 0),
    (1, 'B', 2, 'GOLD', 2499.00, 'AVAILABLE', 0),
    (1, 'B', 3, 'GOLD', 2499.00, 'AVAILABLE', 0),
    (1, 'B', 4, 'GOLD', 2499.00, 'AVAILABLE', 0),
    (1, 'C', 1, 'SILVER', 1299.00, 'AVAILABLE', 0),
    (1, 'C', 2, 'SILVER', 1299.00, 'AVAILABLE', 0),
    (2, 'A', 1, 'VIP', 3500.00, 'AVAILABLE', 0),
    (2, 'A', 2, 'VIP', 3500.00, 'AVAILABLE', 0),
    (2, 'B', 1, 'GOLD', 1800.00, 'AVAILABLE', 0),
    (2, 'B', 2, 'GOLD', 1800.00, 'AVAILABLE', 0);
