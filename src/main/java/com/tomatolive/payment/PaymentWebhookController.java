
package com.tomatolive.payment;

import com.tomatolive.common.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
public class PaymentWebhookController {

    private final PaymentWebhookService paymentWebhookService;

    public PaymentWebhookController(
            PaymentWebhookService paymentWebhookService
    ) {
        this.paymentWebhookService = paymentWebhookService;
    }

    @PostMapping(value = "/webhook", consumes = "application/json")
    public ResponseEntity<ApiResponse<Void>> receiveWebhook(
            @RequestHeader("X-Signature") String signature,
            @RequestBody String rawBody
    ) {

        boolean processed = paymentWebhookService.processWebhook(
                signature,
                rawBody
        );

        if (!processed) {
            return ResponseEntity.ok(
                    ApiResponse.success("Duplicate webhook ignored", null)
            );
        }

        return ResponseEntity.ok(
                ApiResponse.success("Payment webhook processed", null)
        );
    }
}
