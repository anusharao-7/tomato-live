
package com.tomatolive.outbox;

import com.tomatolive.dispatch.DispatchService;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Component
public class OutboxWorker {

    private final OutboxEventRepository outboxRepository;
    private final DispatchService dispatchService;

    public OutboxWorker(
            OutboxEventRepository outboxRepository,
            DispatchService dispatchService
    ) {
        this.outboxRepository = outboxRepository;
        this.dispatchService = dispatchService;
    }

    @Scheduled(fixedDelay = 2000)
    public void processEvents() {

        List<OutboxEvent> events =
                outboxRepository.findUnpublishedEvents();

        for (OutboxEvent event : events) {
            try {
                processEvent(event);
            } catch (Exception exception) {
                System.err.println(
                        "Outbox event failed: " + event.getId()
                                + " - " + exception.getMessage()
                );
            }
        }
    }

    public void processEvent(OutboxEvent event) {

        boolean completed = true;

        if ("ORDER_READY".equals(event.getEventType())) {

            Object orderIdValue =
                    event.getPayload().get("order_id");

            if (orderIdValue == null) {
                throw new IllegalStateException(
                        "ORDER_READY event has no order_id"
                );
            }

            UUID orderId =
                    UUID.fromString(orderIdValue.toString());

            completed = dispatchService.dispatchOrder(orderId);
        }

        event.setAttempts(event.getAttempts() + 1);

        if (completed) {
            event.setPublished(true);
            event.setPublishedAt(Instant.now());
        }

        outboxRepository.save(event);
    }
}
