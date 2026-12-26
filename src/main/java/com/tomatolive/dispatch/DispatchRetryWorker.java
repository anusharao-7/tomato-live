
package com.tomatolive.dispatch;

import com.tomatolive.order.Order;
import com.tomatolive.order.OrderRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class DispatchRetryWorker {

    private final OrderRepository orderRepository;
    private final DispatchService dispatchService;

    public DispatchRetryWorker(
            OrderRepository orderRepository,
            DispatchService dispatchService
    ) {
        this.orderRepository = orderRepository;
        this.dispatchService = dispatchService;
    }

    @Scheduled(fixedDelay = 10000)
    public void retryUnassignedOrders() {

        var orders =
                orderRepository
                        .findTop50ByStatusAndPaymentStatusAndAssignedRiderIdIsNullOrderByCreatedAtAsc(
                                "READY",
                                "SUCCEEDED"
                        );

        for (Order order : orders) {
            try {
                dispatchService.dispatchOrder(order.getId());
            } catch (Exception exception) {
                System.err.println(
                        "Dispatch retry failed for order "
                                + order.getId()
                );
            }
        }
    }
}
