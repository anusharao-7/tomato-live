
package com.tomatolive.order;

import com.tomatolive.common.ApiResponse;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<OrderResponse>> createOrder(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest request,
            Authentication authentication
    ) {
        UUID customerId = UUID.fromString(authentication.getName());

        OrderResponse response = orderService.createOrder(
                customerId,
                idempotencyKey,
                request
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(
                        "Order created successfully", response
                ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<OrderResponse>> getOrder(
            @PathVariable UUID id,
            Authentication authentication
    ) {
        UUID customerId = UUID.fromString(authentication.getName());

        OrderResponse response = orderService.getOrder(id, customerId);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Order retrieved successfully", response
                )
        );
    }

    @PostMapping("/{id}/status")
    public ResponseEntity<ApiResponse<OrderResponse>> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody OrderStatusRequest request,
            Authentication authentication
    ) {
        UUID restaurantOwnerId = UUID.fromString(authentication.getName());

        OrderResponse response = orderService.updateStatus(
                id,
                restaurantOwnerId,
                request.status()
        );

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Order status updated successfully", response
                )
        );
    }
}
