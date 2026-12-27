
package com.tomatolive.order;

import com.tomatolive.outbox.OutboxEvent;
import com.tomatolive.outbox.OutboxEventRepository;
import com.tomatolive.restaurant.Restaurant;
import com.tomatolive.restaurant.RestaurantRepository;
import com.tomatolive.rider.Rider;
import com.tomatolive.rider.RiderRepository;
import com.tomatolive.tracking.TrackingService;
import com.tomatolive.user.User;
import com.tomatolive.user.UserRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class OrderService {

    private static final Map<String, Set<String>> ALLOWED_TRANSITIONS = Map.of(
            "PLACED", Set.of("ACCEPTED", "CANCELLED"),
            "ACCEPTED", Set.of("READY", "CANCELLED"),
            "READY", Set.of("PICKED_UP", "CANCELLED"),
            "PICKED_UP", Set.of("DELIVERED")
    );

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final IdempotencyKeyRepository idempotencyRepository;
    private final RestaurantRepository restaurantRepository;
    private final RiderRepository riderRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final OutboxEventRepository outboxRepository;
    private final TrackingService trackingService;

    public OrderService(
            OrderRepository orderRepository,
            UserRepository userRepository,
            IdempotencyKeyRepository idempotencyRepository,
            RestaurantRepository restaurantRepository,
            RiderRepository riderRepository,
            OrderStatusHistoryRepository historyRepository,
            OutboxEventRepository outboxRepository,
            TrackingService trackingService
    ) {
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.idempotencyRepository = idempotencyRepository;
        this.restaurantRepository = restaurantRepository;
        this.riderRepository = riderRepository;
        this.historyRepository = historyRepository;
        this.outboxRepository = outboxRepository;
        this.trackingService = trackingService;
    }

    @Transactional
    public OrderResponse createOrder(
            UUID customerId,
            String idempotencyKey,
            CreateOrderRequest request
    ) {
        if (idempotencyKey == null || idempotencyKey.isBlank()
                || idempotencyKey.length() > 200) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Valid Idempotency-Key header required"
            );
        }

        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Customer not found"
                ));

        if (!customer.isActive() || !"CUSTOMER".equals(customer.getRole())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only active customers can create orders"
            );
        }

        Restaurant restaurant = restaurantRepository.findById(request.restaurantId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Restaurant not found"
                ));

        if (!restaurant.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Restaurant is currently inactive"
            );
        }

        String requestHash = hashRequest(request);

        var existing = idempotencyRepository
                .findByUserIdAndIdempotencyKey(customerId, idempotencyKey);

        if (existing.isPresent()) {
            IdempotencyKey saved = existing.get();

            if (!saved.getRequestHash().equals(requestHash)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Idempotency-Key was already used with different order data"
                );
            }

            if (saved.getOrderId() != null) {
                Order previousOrder = orderRepository.findById(saved.getOrderId())
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.INTERNAL_SERVER_ERROR,
                                "Previously created order not found"
                        ));

                return OrderResponse.from(previousOrder);
            }

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Previous request is still being processed"
            );
        }

        Order order = new Order();
        order.setCustomerId(customerId);
        order.setRestaurantId(request.restaurantId());
        order.setTotal(request.total());
        order.setCurrency("INR");
        order.setDeliveryAddress(request.deliveryAddress());
        order.setDeliveryLatitude(request.deliveryLatitude());
        order.setDeliveryLongitude(request.deliveryLongitude());
        order.setStatus("PLACED");
        order.setPaymentStatus("PENDING");

        Order savedOrder = orderRepository.saveAndFlush(order);

        IdempotencyKey key = new IdempotencyKey();
        key.setUserId(customerId);
        key.setIdempotencyKey(idempotencyKey);
        key.setRequestHash(requestHash);
        key.setOrderId(savedOrder.getId());
        key.setExpiresAt(Instant.now().plusSeconds(86400));

        try {
            idempotencyRepository.saveAndFlush(key);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Duplicate order request. Retry using the original key"
            );
        }

        OrderStatusHistory history = new OrderStatusHistory();
        history.setOrderId(savedOrder.getId());
        history.setPreviousStatus(null);
        history.setNewStatus("PLACED");
        history.setChangedBy(customerId);

        historyRepository.save(history);

        return OrderResponse.from(savedOrder);
    }

    @Transactional
    public OrderResponse updateStatus(
            UUID orderId,
            UUID actorId,
            String requestedStatus
    ) {
        if (requestedStatus == null || requestedStatus.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Order status is required"
            );
        }

        String nextStatus = requestedStatus.trim().toUpperCase();

        if (!Set.of(
                "ACCEPTED", "READY", "PICKED_UP",
                "DELIVERED", "CANCELLED"
        ).contains(nextStatus)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid order status"
            );
        }

        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found"
                ));

        User actor = userRepository.findById(actorId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"
                ));

        if (!actor.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Inactive accounts cannot update orders"
            );
        }

        String role = actor.getRole();
        boolean authorized = false;

        if ("ADMIN".equals(role)) {
            authorized = true;
        }

        if ("RESTAURANT".equals(role)
                && Set.of("ACCEPTED", "READY", "CANCELLED").contains(nextStatus)) {
            authorized = restaurantRepository.existsByIdAndOwnerUserId(
                    order.getRestaurantId(), actorId
            );
        }

        if ("RIDER".equals(role)
                && Set.of("PICKED_UP", "DELIVERED").contains(nextStatus)) {

            Rider rider = riderRepository.findByUserId(actorId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.FORBIDDEN,
                            "Rider profile not found"
                    ));

            authorized = rider.getId().equals(order.getAssignedRiderId());
        }

        if ("CUSTOMER".equals(role) && "CANCELLED".equals(nextStatus)) {
            authorized = order.getCustomerId().equals(actorId);
        }

        if (!authorized) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to perform this order status update"
            );
        }

        String previousStatus = order.getStatus();

        if (!ALLOWED_TRANSITIONS
                .getOrDefault(previousStatus, Set.of())
                .contains(nextStatus)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Invalid status transition: "
                            + previousStatus + " -> " + nextStatus
            );
        }

        if ("ACCEPTED".equals(nextStatus)
                && !"SUCCEEDED".equals(order.getPaymentStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Payment must succeed before order acceptance"
            );
        }

        if ("DELIVERED".equals(nextStatus)) {

            if (order.getAssignedRiderId() == null) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Cannot deliver an order without an assigned rider"
                );
            }

            Rider assignedRider = riderRepository
                    .findByIdForUpdate(order.getAssignedRiderId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Assigned rider not found"
                    ));

            int currentLoad = assignedRider.getActiveLoad();

            if (currentLoad <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Rider active load is already zero"
                );
            }

            assignedRider.setActiveLoad(currentLoad - 1);
            riderRepository.save(assignedRider);
        }

        order.setStatus(nextStatus);
        Order savedOrder = orderRepository.save(order);

        OrderStatusHistory history = new OrderStatusHistory();
        history.setOrderId(orderId);
        history.setPreviousStatus(previousStatus);
        history.setNewStatus(nextStatus);
        history.setChangedBy(actorId);

        historyRepository.save(history);

        if ("READY".equals(nextStatus)) {
            OutboxEvent event = new OutboxEvent();
            event.setAggregateType("ORDER");
            event.setAggregateId(orderId);
            event.setEventType("ORDER_READY");
            event.setPayload(Map.of(
                    "order_id", orderId.toString(),
                    "event_type", "ORDER_READY"
            ));

            outboxRepository.save(event);
        }

        trackingService.publishOrderStatus(orderId, nextStatus);

        return OrderResponse.from(savedOrder);
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(UUID orderId, UUID customerId) {
        Order order = orderRepository.findByIdAndCustomerId(orderId, customerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found"
                ));

        return OrderResponse.from(order);
    }

    private String hashRequest(CreateOrderRequest request) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            String[] values = {
                    request.restaurantId().toString(),
                    request.total().toPlainString(),
                    request.deliveryAddress(),
                    request.deliveryLatitude().toString(),
                    request.deliveryLongitude().toString()
            };

            for (String value : values) {
                byte[] bytes = value.getBytes(StandardCharsets.UTF_8);

                digest.update((byte) (bytes.length >>> 24));
                digest.update((byte) (bytes.length >>> 16));
                digest.update((byte) (bytes.length >>> 8));
                digest.update((byte) bytes.length);
                digest.update(bytes);
            }

            return HexFormat.of().formatHex(digest.digest());

        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "Could not hash order request",
                    exception
            );
        }
    }
}
