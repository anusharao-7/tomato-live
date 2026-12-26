
package com.tomatolive.payment;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;

@Service
public class PaymentSignatureService {

    private final String webhookSecret;

    public PaymentSignatureService(
            @Value("${app.payment.webhook-secret}") String webhookSecret
    ) {
        this.webhookSecret = webhookSecret;
    }

    public boolean isValid(String signatureHeader, String rawBody) {
        if (signatureHeader == null || rawBody == null) {
            return false;
        }

        try {
            String timestamp = null;
            String receivedSignature = null;

            for (String part : signatureHeader.split(",")) {
                String[] pair = part.trim().split("=", 2);

                if (pair.length != 2) {
                    return false;
                }

                if ("t".equals(pair[0])) {
                    timestamp = pair[1];
                } else if ("v1".equals(pair[0])) {
                    receivedSignature = pair[1];
                }
            }

            if (timestamp == null || receivedSignature == null) {
                return false;
            }

            long timestampSeconds = Long.parseLong(timestamp);

            if (Math.abs(Instant.now().getEpochSecond() - timestampSeconds) > 300) {
                return false;
            }

            String signedPayload = timestamp + "." + rawBody;

            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec key = new SecretKeySpec(
                    webhookSecret.getBytes(StandardCharsets.UTF_8),
                    "HmacSHA256"
            );

            mac.init(key);

            byte[] expected = mac.doFinal(
                    signedPayload.getBytes(StandardCharsets.UTF_8)
            );

            byte[] received = HexFormat.of().parseHex(receivedSignature);

            return MessageDigest.isEqual(expected, received);

        } catch (Exception exception) {
            return false;
        }
    }
}
