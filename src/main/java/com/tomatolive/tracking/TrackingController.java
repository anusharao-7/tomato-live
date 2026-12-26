
package com.tomatolive.tracking;

import com.tomatolive.order.Order;
import com.tomatolive.order.OrderRepository;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
public class TrackingController {

    private final OrderRepository orderRepository;
    private final TrackingService trackingService;

    public TrackingController(
            OrderRepository orderRepository,
            TrackingService trackingService
    ) {
        this.orderRepository = orderRepository;
        this.trackingService = trackingService;
    }

    @GetMapping(
            value = "/{id}/track",
            produces = MediaType.TEXT_EVENT_STREAM_VALUE
    )
    public SseEmitter trackOrder(
            @PathVariable UUID id,
            Authentication authentication
    ) {
        UUID customerId = UUID.fromString(authentication.getName());

        Order order = orderRepository.findByIdAndCustomerId(
                id, customerId
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Order not found"
        ));

        return trackingService.subscribe(order);
    }
}
