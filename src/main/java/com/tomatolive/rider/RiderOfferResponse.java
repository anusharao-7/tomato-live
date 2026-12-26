package com.tomatolive.rider;

import java.time.Instant;
import java.util.UUID;

public record RiderOfferResponse(
        UUID offerId,
        UUID orderId,
        Instant expiresAt
) {
}