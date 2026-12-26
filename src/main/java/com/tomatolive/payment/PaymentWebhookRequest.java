
package com.tomatolive.payment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record PaymentWebhookRequest(
        @NotBlank String id,
        @NotBlank String type,
        @NotNull Data data
) {
    public record Data(
            @NotNull UUID order_id,
            @NotNull BigDecimal amount
    ) {}
}
