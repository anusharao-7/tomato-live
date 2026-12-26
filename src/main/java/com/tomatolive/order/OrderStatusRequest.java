
package com.tomatolive.order;

import jakarta.validation.constraints.NotBlank;

public record OrderStatusRequest(
        @NotBlank String status
) {}
