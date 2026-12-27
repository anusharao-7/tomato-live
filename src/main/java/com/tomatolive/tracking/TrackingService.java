
package com.tomatolive.tracking;

import com.tomatolive.order.Order;
import com.tomatolive.rider.Rider;
import com.tomatolive.rider.RiderRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class TrackingService {

    private static final long LOCATION_MAX_AGE_SECONDS = 60;

    private final RiderRepository riderRepository;

    private final ConcurrentHashMap<UUID, CopyOnWriteArrayList<SseEmitter>>
            orderSubscribers = new ConcurrentHashMap<>();

    private final ConcurrentHashMap<UUID, CopyOnWriteArrayList<SseEmitter>>
            riderSubscribers = new ConcurrentHashMap<>();

    public TrackingService(RiderRepository riderRepository) {
        this.riderRepository = riderRepository;
    }

    public SseEmitter subscribe(Order order) {

        SseEmitter emitter = new SseEmitter(30 * 60 * 1000L);

        UUID orderId = order.getId();
        UUID riderId = order.getAssignedRiderId();

        orderSubscribers.computeIfAbsent(
                orderId,
                key -> new CopyOnWriteArrayList<>()
        ).add(emitter);

        if (riderId != null) {
            addRiderSubscriber(riderId, emitter);

            riderRepository.findById(riderId).ifPresent(rider -> {
                Instant lastLocationAt = rider.getLastLocationAt();

                if (rider.getLatitude() != null
                        && rider.getLongitude() != null
                        && lastLocationAt != null
                        && lastLocationAt.isAfter(
                            Instant.now().minusSeconds(
                                LOCATION_MAX_AGE_SECONDS
                            )
                        )) {

                    send(emitter, "rider-location", new LocationUpdate(
                            riderId,
                            rider.getLatitude(),
                            rider.getLongitude(),
                            lastLocationAt
                    ));
                }
            });
        }

        emitter.onCompletion(() -> remove(orderId, emitter));
        emitter.onTimeout(() -> remove(orderId, emitter));
        emitter.onError(error -> remove(orderId, emitter));

        send(emitter, "order-snapshot", new OrderSnapshot(
                orderId,
                order.getStatus(),
                riderId,
                Instant.now()
        ));

        return emitter;
    }

    public void attachRider(UUID orderId, UUID riderId) {

        var subscribers = orderSubscribers.get(orderId);

        if (subscribers == null) {
            return;
        }

        for (SseEmitter emitter : subscribers) {
            addRiderSubscriber(riderId, emitter);
        }
    }

    private void addRiderSubscriber(
            UUID riderId,
            SseEmitter emitter
    ) {
        riderSubscribers.computeIfAbsent(
                riderId,
                key -> new CopyOnWriteArrayList<>()
        ).addIfAbsent(emitter);
    }

    public void publishOrderStatus(
            UUID orderId,
            String status
    ) {
        var subscribers = orderSubscribers.get(orderId);

        if (subscribers == null) {
            return;
        }

        StatusUpdate update = new StatusUpdate(
                orderId,
                status,
                Instant.now()
        );

        for (SseEmitter emitter : subscribers) {
            send(emitter, "order-status", update);
        }
    }

    public void publishRiderLocation(
            UUID riderId,
            Double latitude,
            Double longitude
    ) {
        var subscribers = riderSubscribers.get(riderId);

        if (subscribers == null) {
            return;
        }

        LocationUpdate update = new LocationUpdate(
                riderId,
                latitude,
                longitude,
                Instant.now()
        );

        for (SseEmitter emitter : subscribers) {
            send(emitter, "rider-location", update);
        }
    }

    private void send(
            SseEmitter emitter,
            String eventName,
            Object data
    ) {
        try {
            emitter.send(
                    SseEmitter.event()
                            .name(eventName)
                            .data(data)
            );
        } catch (IOException | IllegalStateException exception) {
            emitter.completeWithError(exception);
        }
    }

    private void remove(
            UUID orderId,
            SseEmitter emitter
    ) {
        var orderList = orderSubscribers.get(orderId);

        if (orderList != null) {
            orderList.remove(emitter);

            if (orderList.isEmpty()) {
                orderSubscribers.remove(orderId, orderList);
            }
        }

        riderSubscribers.forEach((riderId, subscribers) -> {
            subscribers.remove(emitter);

            if (subscribers.isEmpty()) {
                riderSubscribers.remove(riderId, subscribers);
            }
        });
    }

    public record OrderSnapshot(
            UUID orderId,
            String status,
            UUID riderId,
            Instant timestamp
    ) {}

    public record StatusUpdate(
            UUID orderId,
            String status,
            Instant timestamp
    ) {}

    public record LocationUpdate(
            UUID riderId,
            Double latitude,
            Double longitude,
            Instant timestamp
    ) {}
}
