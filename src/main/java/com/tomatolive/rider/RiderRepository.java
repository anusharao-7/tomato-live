
package com.tomatolive.rider;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RiderRepository extends JpaRepository<Rider, UUID> {

    Optional<Rider> findByUserId(UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Rider r WHERE r.id = :id")
    Optional<Rider> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
        SELECT r FROM Rider r
        WHERE r.online = true
          AND r.latitude IS NOT NULL
          AND r.longitude IS NOT NULL
          AND r.lastLocationAt >= :cutoff
          AND (r.activeLoad + r.reservedLoad) < r.capacity
        """)
    List<Rider> findAvailableRiders(
            @Param("cutoff") java.time.Instant cutoff
    );
}
