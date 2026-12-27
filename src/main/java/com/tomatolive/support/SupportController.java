package com.tomatolive.support;

import com.tomatolive.common.ApiResponse;
import com.tomatolive.order.Order;
import com.tomatolive.order.OrderRepository;
import com.tomatolive.order.OrderStatusHistory;
import com.tomatolive.order.OrderStatusHistoryRepository;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/support")
public class SupportController {

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;

    public SupportController(
            OrderRepository orderRepository,
            OrderStatusHistoryRepository historyRepository
    ) {
        this.orderRepository = orderRepository;
        this.historyRepository = historyRepository;
    }

    @PostMapping("/ask")
    public ResponseEntity<ApiResponse<SupportAskResponse>> ask(
            @Valid @RequestBody SupportAskRequest request,
            Authentication authentication
    ) {
        UUID customerId;

        try {
            customerId = UUID.fromString(authentication.getName());
        } catch (Exception exception) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        Order order = orderRepository
                .findByIdAndCustomerId(request.orderId(), customerId)
                .orElse(null);

        if (order == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }

        List<OrderStatusHistory> history =
                historyRepository.findByOrderIdOrderByCreatedAtAsc(order.getId());

        String status = order.getStatus();
        String payment = order.getPaymentStatus();

        String answer = buildAnswer(status, payment, order);
        String delayReason = classifyDelay(order, history);

        SupportAskResponse response = new SupportAskResponse(
                order.getId(),
                status,
                payment,
                answer,
                delayReason,
                order.getEstimatedDeliveryAt()
        );

        return ResponseEntity.ok(
                ApiResponse.success("Support answer generated", response)
        );
    }

    private String buildAnswer(
            String status,
            String payment,
            Order order
    ) {
        if (!"SUCCEEDED".equalsIgnoreCase(payment)) {
            return "Your payment is not yet confirmed. Your order will proceed after successful payment confirmation.";
        }

        return switch (status.toUpperCase()) {
            case "PLACED" ->
                    "Your order has been placed and is waiting for restaurant confirmation.";

            case "ACCEPTED" ->
                    "The restaurant has accepted your order and is preparing it.";

            case "READY" ->
                    "Your order is ready and waiting for a delivery rider.";

            case "PICKED_UP" ->
                    "Your order has been picked up by the rider and is on its way.";

            case "DELIVERED" ->
                    "Your order has been delivered.";

            case "CANCELLED" ->
                    "Your order has been cancelled.";

            default ->
                    "Your current order status is " + status + ".";
        };
    }

    private String classifyDelay(
            Order order,
            List<OrderStatusHistory> history
    ) {
        if ("DELIVERED".equalsIgnoreCase(order.getStatus())) {
            return "NO_ACTIVE_DELAY";
        }

        if (order.getEstimatedDeliveryAt() != null
                && Instant.now().isAfter(order.getEstimatedDeliveryAt())) {

            return switch (order.getStatus().toUpperCase()) {
                case "PLACED", "ACCEPTED" -> "RESTAURANT_PREPARATION_DELAY";
                case "READY" -> "RIDER_ASSIGNMENT_DELAY";
                case "PICKED_UP" -> "DELIVERY_IN_PROGRESS_DELAY";
                default -> "ESTIMATED_DELIVERY_TIME_EXCEEDED";
            };
        }

        if ("READY".equalsIgnoreCase(order.getStatus())
                && order.getAssignedRiderId() == null) {
            return "WAITING_FOR_RIDER";
        }

        if (history.isEmpty()) {
            return "INSUFFICIENT_HISTORY";
        }

        return "NO_CONFIRMED_DELAY";
    }
}