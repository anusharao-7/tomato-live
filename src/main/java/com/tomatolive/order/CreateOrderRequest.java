
package com.tomatolive.order;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.UUID;

public record CreateOrderRequest(

        @NotNull
        UUID restaurantId,

        @NotNull
        @DecimalMin("0.01")
        @Digits(integer = 10, fraction = 2)
        BigDecimal total,

        @NotBlank
        @Size(max = 500)
        String deliveryAddress,

        @NotNull
        @DecimalMin("-90.0")
        @DecimalMax("90.0")
        Double deliveryLatitude,

        @NotNull
        @DecimalMin("-180.0")
        @DecimalMax("180.0")
        Double deliveryLongitude

) {}
