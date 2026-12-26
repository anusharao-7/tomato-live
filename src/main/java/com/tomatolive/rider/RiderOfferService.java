
package com.tomatolive.rider;

import com.tomatolive.dispatch.DispatchOffer;
import com.tomatolive.dispatch.DispatchOfferRepository;
import com.tomatolive.order.Order;
import com.tomatolive.order.OrderRepository;
import com.tomatolive.tracking.TrackingService;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class RiderOfferService {

    private final RiderRepository riderRepository;
    private final DispatchOfferRepository offerRepository;
    private final OrderRepository orderRepository;
    private final TrackingService trackingService;

    public RiderOfferService(
            RiderRepository riderRepository,
            DispatchOfferRepository offerRepository,
            OrderRepository orderRepository,
            TrackingService trackingService
    ) {
        this.riderRepository = riderRepository;
        this.offerRepository = offerRepository;
        this.orderRepository = orderRepository;
        this.trackingService = trackingService;
    }

    @Transactional(readOnly = true)
    public List<RiderOfferResponse> getOffers(
            UUID riderId,
            UUID authenticatedUserId
    ) {
        Rider rider = getOwnedRider(riderId, authenticatedUserId);

        return offerRepository.findByRiderIdAndStatus(
                        rider.getId(), "PENDING"
                )
                .stream()
                .filter(offer -> offer.getExpiresAt().isAfter(Instant.now()))
                .map(offer -> new RiderOfferResponse(
                        offer.getId(),
                        offer.getOrderId(),
                        offer.getExpiresAt()
                ))
                .toList();
    }

    @Transactional
    public void acceptOffer(
            UUID riderId,
            UUID offerId,
            UUID authenticatedUserId
    ) {
        Rider rider = getOwnedRider(riderId, authenticatedUserId);

        DispatchOffer initialOffer = offerRepository.findById(offerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Offer not found"
                ));

        if (!initialOffer.getRiderId().equals(rider.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "This offer does not belong to you"
            );
        }

        // Lock order first to serialize competing acceptances.
        Order order = orderRepository.findByIdForUpdate(
                        initialOffer.getOrderId()
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found"
                ));

        DispatchOffer offer = offerRepository.findByIdForUpdate(offerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Offer not found"
                ));

        if (!offer.getRiderId().equals(riderId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Offer ownership mismatch"
            );
        }

        if (!"PENDING".equals(offer.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Offer is no longer pending"
            );
        }

        Instant now = Instant.now();

        if (!offer.getExpiresAt().isAfter(now)) {
            throw new ResponseStatusException(
                    HttpStatus.GONE,
                    "Offer has expired"
            );
        }

        if (!"READY".equals(order.getStatus())
                || !"SUCCEEDED".equals(order.getPaymentStatus())
                || order.getAssignedRiderId() != null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Order is no longer available for assignment"
            );
        }

        Rider lockedRider = riderRepository
                .findByIdForUpdate(riderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Rider not found"
                ));

        if (lockedRider.getReservedLoad() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "No reserved capacity available"
            );
        }

        if (lockedRider.getActiveLoad() + lockedRider.getReservedLoad()
                > lockedRider.getCapacity()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Rider capacity exceeded"
            );
        }

        lockedRider.setReservedLoad(
                lockedRider.getReservedLoad() - 1
        );

        lockedRider.setActiveLoad(
                lockedRider.getActiveLoad() + 1
        );

        order.setAssignedRiderId(riderId);

        offer.setStatus("ACCEPTED");
        offer.setRespondedAt(now);

        riderRepository.save(lockedRider);
        orderRepository.save(order);
        offerRepository.save(offer);

        // Attach the newly assigned rider to existing SSE subscribers.
        trackingService.attachRider(order.getId(), riderId);

        // Notify connected customers that a rider has been assigned.
        trackingService.publishOrderStatus(
                order.getId(),
                "RIDER_ASSIGNED"
        );
    }

    private Rider getOwnedRider(
            UUID riderId,
            UUID authenticatedUserId
    ) {
        Rider rider = riderRepository.findById(riderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Rider not found"
                ));

        if (!rider.getUserId().equals(authenticatedUserId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You do not own this rider account"
            );
        }

        return rider;
    }
}
