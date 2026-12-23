package com.ecommerce.platform.checkout;

import com.ecommerce.platform.modules.checkout.payment.core.PaymentVerifyRequest;
import com.ecommerce.platform.modules.checkout.payment.stripe.StripeCheckoutSession;
import com.ecommerce.platform.modules.checkout.payment.stripe.StripePaymentService;
import com.ecommerce.platform.modules.checkout.payment.stripe.StripeProperties;
import com.ecommerce.platform.modules.checkout.payment.stripe.StripeWebhookVerifier;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StripePaymentServiceTest {

    private static final String SECRET = "whsec_test_secret";

    @Test
    void webhook_exposes_client_reference_as_merchant_order_id() {
        StripeProperties properties = new StripeProperties(
                "", "", SECRET, "https://api.stripe.com/v1",
                "http://localhost/success", "http://localhost/cancel", "usd", 3000, 10000, 1
        );
        StripePaymentService service = new StripePaymentService(
                (orderId, currency, items, key) -> new StripeCheckoutSession(
                        "unused", "http://localhost", null, null
                ),
                new StripeWebhookVerifier(properties, new ObjectMapper())
        );
        String payload = """
                {"id":"evt_42","type":"checkout.session.completed","data":{"object":{
                  "id":"cs_42","payment_intent":"pi_42","client_reference_id":"42"
                }}}
                """;

        var event = service.verifyPayment(new PaymentVerifyRequest(payload, signature(payload)));

        assertEquals(42L, event.merchantOrderId());
    }

    private String signature(String payload) {
        long timestamp = Instant.now().getEpochSecond();
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal((timestamp + "." + payload).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte value : digest) {
                hex.append(String.format("%02x", value));
            }
            return "t=" + timestamp + ",v1=" + hex;
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
