
package com.tomatolive.dispatch;

import com.tomatolive.order.Order;
import com.tomatolive.order.OrderRepository;
import com.tomatolive.rider.Rider;
import com.tomatolive.rider.RiderRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Service
public class DispatchService {

    private static final double SEARCH_RADIUS_KM = 5.0;
    private static final int OFFER_TIMEOUT_SECONDS = 30;

    private final OrderRepository orderRepository;
    private final RiderRepository riderRepository;
    private final DispatchOfferRepository offerRepository;

    public DispatchService(
            OrderRepository orderRepository,
            RiderRepository riderRepository,
            DispatchOfferRepository offerRepository
    ) {
        this.orderRepository = orderRepository;
        this.riderRepository = riderRepository;
        this.offerRepository = offerRepository;
    }

    @Transactional
    public boolean dispatchOrder(UUID orderId) {

        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Order not found"));

        if (!"READY".equals(order.getStatus())
                || !"SUCCEEDED".equals(order.getPaymentStatus())
                || order.getAssignedRiderId() != null) {
            return true;
        }

        if (offerRepository.findByOrderIdAndStatus(
                orderId, "PENDING").isPresent()) {
            return true;
        }

        Set<UUID> previouslyOffered = new HashSet<>();

        for (DispatchOffer offer :
                offerRepository.findByOrderId(orderId)) {
            previouslyOffered.add(offer.getRiderId());
        }

        Instant cutoff = Instant.now().minusSeconds(60);

        var candidates = riderRepository.findAvailableRiders(cutoff);

        candidates.sort(
                Comparator.comparingDouble(rider ->
                        distanceKm(
                                order.getDeliveryLatitude(),
                                order.getDeliveryLongitude(),
                                rider.getLatitude(),
                                rider.getLongitude()
                        )
                )
        );

        for (Rider candidate : candidates) {

            if (previouslyOffered.contains(candidate.getId())) {
                continue;
            }

            double distance = distanceKm(
                    order.getDeliveryLatitude(),
                    order.getDeliveryLongitude(),
                    candidate.getLatitude(),
                    candidate.getLongitude()
            );

            if (distance > SEARCH_RADIUS_KM) {
                continue;
            }

            Rider rider = riderRepository
                    .findByIdForUpdate(candidate.getId())
                    .orElse(null);

            if (rider == null
                    || !Boolean.TRUE.equals(rider.getOnline())
                    || rider.getLastLocationAt() == null
                    || rider.getLastLocationAt().isBefore(cutoff)
                    || rider.getActiveLoad() + rider.getReservedLoad()
                        >= rider.getCapacity()) {
                continue;
            }

            rider.setReservedLoad(rider.getReservedLoad() + 1);
            riderRepository.save(rider);

            DispatchOffer offer = new DispatchOffer();
            offer.setOrderId(orderId);
            offer.setRiderId(rider.getId());
            offer.setStatus("PENDING");
            offer.setExpiresAt(
                    Instant.now().plusSeconds(OFFER_TIMEOUT_SECONDS)
            );

            offerRepository.save(offer);

            return true;
        }

        // No eligible rider. Keep the outbox event retryable.
        return false;
    }

    private double distanceKm(
            double lat1,
            double lon1,
            double lat2,
            double lon2
    ) {
        double earthRadius = 6371.0;

        double latDistance = Math.toRadians(lat2 - lat1);
        double lonDistance = Math.toRadians(lon2 - lon1);

        double a =
                Math.sin(latDistance / 2) * Math.sin(latDistance / 2)
                + Math.cos(Math.toRadians(lat1))
                * Math.cos(Math.toRadians(lat2))
                * Math.sin(lonDistance / 2)
                * Math.sin(lonDistance / 2);

        return earthRadius * 2 * Math.atan2(
                Math.sqrt(a),
                Math.sqrt(1 - a)
        );
    }
}
