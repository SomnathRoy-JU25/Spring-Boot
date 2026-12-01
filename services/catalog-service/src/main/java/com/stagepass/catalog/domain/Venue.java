package com.stagepass.catalog.domain;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "venues")
public class Venue {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, length = 80)
    private String city;

    @Column(nullable = false, length = 255)
    private String address;

    @Column(name = "total_capacity", nullable = false)
    private int totalCapacity;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Venue() {
    }

    public Venue(String name, String city, String address, int totalCapacity) {
        this.name = name;
        this.city = city;
        this.address = address;
        this.totalCapacity = totalCapacity;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getCity() { return city; }
    public String getAddress() { return address; }
    public int getTotalCapacity() { return totalCapacity; }
}
