
package com.tomatolive.payment;

import tools.jackson.databind.ObjectMapper;
import com.tomatolive.order.Order;
import com.tomatolive.order.OrderRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;

@Service
public class PaymentWebhookService {

    private final PaymentSignatureService signatureService;
    private final WebhookEventRepository webhookEventRepository;
    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final ObjectMapper objectMapper;

    public PaymentWebhookService(
            PaymentSignatureService signatureService,
            WebhookEventRepository webhookEventRepository,
            PaymentRepository paymentRepository,
            OrderRepository orderRepository,
            ObjectMapper objectMapper
    ) {
        this.signatureService = signatureService;
        this.webhookEventRepository = webhookEventRepository;
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public boolean processWebhook(String signature, String rawBody) {

        if (!signatureService.isValid(signature, rawBody)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid payment webhook signature"
            );
        }

        PaymentWebhookRequest request;

        try {
            request = objectMapper.readValue(
                    rawBody,
                    PaymentWebhookRequest.class
            );
        } catch (Exception exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid webhook payload"
            );
        }

        if (request.data() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Webhook data is required"
            );
        }

        if (!"payment.succeeded".equals(request.type())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported payment event"
            );
        }

        // Lock the order to serialize concurrent payment events.
        Order order = orderRepository.findByIdForUpdate(
                        request.data().order_id()
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"
                ));

        // Check duplicate only after acquiring the order lock.
        if (webhookEventRepository.existsById(request.id())) {
            return false;
        }

        BigDecimal receivedAmount = request.data().amount();

        if (receivedAmount == null ||
                receivedAmount.compareTo(order.getTotal()) != 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Payment amount does not match order total"
            );
        }

        if (!"PENDING".equals(order.getPaymentStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Order payment is not pending"
            );
        }

        Payment payment = paymentRepository.findByOrderId(order.getId())
                .orElseGet(Payment::new);

        payment.setOrderId(order.getId());
        payment.setProviderPaymentId(request.id());
        payment.setAmount(receivedAmount);
        payment.setCurrency("INR");
        payment.setStatus("SUCCEEDED");

        paymentRepository.save(payment);

        order.setPaymentStatus("SUCCEEDED");
        orderRepository.save(order);

        WebhookEvent event = new WebhookEvent();
        event.setEventId(request.id());
        event.setEventType(request.type());
        event.setPayload(rawBody);
        event.setProcessed(true);
        event.setProcessedAt(Instant.now());

        webhookEventRepository.save(event);

        return true;
    }
}
