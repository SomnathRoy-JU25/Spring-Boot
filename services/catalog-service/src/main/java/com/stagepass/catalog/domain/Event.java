package com.stagepass.catalog.domain;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "events")
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organizer_id", nullable = false)
    private Long organizerId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "venue_id", nullable = false)
    private Venue venue;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(nullable = false, length = 64)
    private String category;

    @Column(nullable = false, length = 80)
    private String city;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "start_time", nullable = false)
    private Instant startTime;

    @Column(name = "sale_opens_at", nullable = false)
    private Instant saleOpensAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private EventStatus status = EventStatus.PUBLISHED;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Event() {
    }

    public Event(Long organizerId, Venue venue, String title, String category,
                 String description, Instant startTime, Instant saleOpensAt) {
        this.organizerId = organizerId;
        this.venue = venue;
        this.title = title;
        this.category = category;
        this.city = venue.getCity();
        this.description = description;
        this.startTime = startTime;
        this.saleOpensAt = saleOpensAt;
        this.status = EventStatus.PUBLISHED;
    }

    public Long getId() { return id; }
    public Long getOrganizerId() { return organizerId; }
    public Venue getVenue() { return venue; }
    public String getTitle() { return title; }
    public String getCategory() { return category; }
    public String getCity() { return city; }
    public String getDescription() { return description; }
    public Instant getStartTime() { return startTime; }
    public Instant getSaleOpensAt() { return saleOpensAt; }
    public EventStatus getStatus() { return status; }
}
