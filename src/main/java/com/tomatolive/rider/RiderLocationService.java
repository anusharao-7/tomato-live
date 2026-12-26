
package com.tomatolive.rider;

import com.tomatolive.tracking.TrackingService;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class RiderLocationService {

    private static final String RIDER_GEO_KEY = "riders:geo";

    private final RiderRepository riderRepository;
    private final StringRedisTemplate redisTemplate;
    private final TrackingService trackingService;

    public RiderLocationService(
            RiderRepository riderRepository,
            StringRedisTemplate redisTemplate,
            TrackingService trackingService
    ) {
        this.riderRepository = riderRepository;
        this.redisTemplate = redisTemplate;
        this.trackingService = trackingService;
    }

    @Transactional
    public void updateLocation(
            UUID riderId,
            UUID authenticatedUserId,
            RiderLocationRequest request
    ) {
        Rider rider = riderRepository.findById(riderId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Rider not found"
                ));

        if (!rider.getUserId().equals(authenticatedUserId)) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN,
                    "You can only update your own location"
            );
        }

        Instant now = Instant.now();

        rider.setLatitude(request.latitude());
        rider.setLongitude(request.longitude());
        rider.setLastLocationAt(now);
        rider.setOnline(true);

        riderRepository.save(rider);

        redisTemplate.opsForGeo().add(
                RIDER_GEO_KEY,
                new Point(request.longitude(), request.latitude()),
                riderId.toString()
        );

        trackingService.publishRiderLocation(
                riderId,
                request.latitude(),
                request.longitude()
        );
    }
}
