package com.tomatolive.support;

import java.time.Instant;
import java.util.UUID;

public record SupportAskResponse(
        UUID orderId,
        String orderStatus,
        String paymentStatus,
        String answer,
        String delayReason,
        Instant estimatedDeliveryAt
) {}