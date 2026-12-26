package com.tomatolive.dispatch;

import com.tomatolive.order.Order;
import com.tomatolive.order.OrderRepository;
import com.tomatolive.rider.Rider;
import com.tomatolive.rider.RiderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class OfferExpiryService {

    private final DispatchOfferRepository offerRepository;
    private final OrderRepository orderRepository;
    private final RiderRepository riderRepository;
    private final DispatchService dispatchService;

    public OfferExpiryService(
            DispatchOfferRepository offerRepository,
            OrderRepository orderRepository,
            RiderRepository riderRepository,
            DispatchService dispatchService
    ) {
        this.offerRepository = offerRepository;
        this.orderRepository = orderRepository;
        this.riderRepository = riderRepository;
        this.dispatchService = dispatchService;
    }

    @Transactional(readOnly = true)
    public List<UUID> getExpiredOfferIds() {
        return offerRepository.findExpiredOffers(Instant.now())
                .stream()
                .map(DispatchOffer::getId)
                .toList();
    }

    @Transactional
    public void expireOffer(UUID offerId) {

        DispatchOffer initial = offerRepository.findById(offerId)
                .orElse(null);

        if (initial == null) {
            return;
        }

        Order order = orderRepository.findByIdForUpdate(
                initial.getOrderId()
        ).orElse(null);

        if (order == null) {
            return;
        }

        DispatchOffer offer = offerRepository.findByIdForUpdate(offerId)
                .orElse(null);

        Instant now = Instant.now();

        if (offer == null
                || !"PENDING".equals(offer.getStatus())
                || offer.getExpiresAt().isAfter(now)) {
            return;
        }

        Rider rider = riderRepository.findByIdForUpdate(
                offer.getRiderId()
        ).orElse(null);

        offer.setStatus("EXPIRED");
        offer.setRespondedAt(now);
        offerRepository.save(offer);

        if (rider != null && rider.getReservedLoad() > 0) {
            rider.setReservedLoad(rider.getReservedLoad() - 1);
            riderRepository.save(rider);
        }

        if ("READY".equals(order.getStatus())
                && "SUCCEEDED".equals(order.getPaymentStatus())
                && order.getAssignedRiderId() == null) {
            dispatchService.dispatchOrder(order.getId());
        }
    }
}
