package com.tomatolive.dispatch;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class OfferExpiryWorker {

    private final DispatchOfferRepository offerRepository;
    private final OfferExpiryService expiryService;

    public OfferExpiryWorker(
            DispatchOfferRepository offerRepository,
            OfferExpiryService expiryService
    ) {
        this.offerRepository = offerRepository;
        this.expiryService = expiryService;
    }

    @Scheduled(fixedDelay = 2000)
    public void expireOffers() {

        var expiredOffers =
                offerRepository.findExpiredOffers(Instant.now());

        for (DispatchOffer offer : expiredOffers) {
            try {
                expiryService.expireOffer(offer.getId());
            } catch (Exception exception) {
                System.err.println(
                        "Offer expiry failed: " + offer.getId()
                );
            }
        }
    }
}