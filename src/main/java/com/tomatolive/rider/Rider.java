
package com.tomatolive.rider;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "riders")
public class Rider {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Column(nullable = false)
    private Integer capacity;

    @Column(name = "active_load", nullable = false)
    private Integer activeLoad;

    @Column(name = "reserved_load", nullable = false)
    private Integer reservedLoad;

    @Column(nullable = false)
    private Boolean online;

    private Double latitude;

    private Double longitude;

    @Column(name = "last_location_at")
    private Instant lastLocationAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    public void prePersist() {
        if (id == null) id = UUID.randomUUID();
        if (createdAt == null) createdAt = Instant.now();
        if (updatedAt == null) updatedAt = Instant.now();
        if (activeLoad == null) activeLoad = 0;
        if (reservedLoad == null) reservedLoad = 0;
        if (online == null) online = false;
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public Integer getCapacity() { return capacity; }
    public Integer getActiveLoad() { return activeLoad; }
    public Integer getReservedLoad() { return reservedLoad; }
    public Boolean getOnline() { return online; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public Instant getLastLocationAt() { return lastLocationAt; }

    public void setUserId(UUID userId) { this.userId = userId; }
    public void setCapacity(Integer capacity) { this.capacity = capacity; }
    public void setActiveLoad(Integer activeLoad) { this.activeLoad = activeLoad; }
    public void setReservedLoad(Integer reservedLoad) { this.reservedLoad = reservedLoad; }
    public void setOnline(Boolean online) { this.online = online; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }
    public void setLastLocationAt(Instant lastLocationAt) { this.lastLocationAt = lastLocationAt; }
}
